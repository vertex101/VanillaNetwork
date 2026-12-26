package com.vanillanetwork.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import com.vanillanetwork.VanillaNetwork;
import com.vanillanetwork.block.ConnectorBlock;
import com.vanillanetwork.block.TerminalBlock;
import com.vanillanetwork.menu.TerminalMenu;
import com.vanillanetwork.network.StoredItem;
import com.vanillanetwork.registry.ModBlocks;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** Drives the visualCheck run: builds a sample network, takes screenshots, and quits. Does nothing in other runs. */
@EventBusSubscriber(modid = VanillaNetwork.MOD_ID, value = Dist.CLIENT)
public final class VisualCheck {
    private static final boolean ENABLED = Boolean.getBoolean("vanillanetwork.visualCheck");
    private static boolean worldRequested;
    private static int ticks;
    private static BlockPos origin;

    private VisualCheck() {}

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        if (!ENABLED) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            if (!worldRequested && minecraft.gui.screen() != null && ++ticks > 20) {
                worldRequested = true;
                ticks = 0;
                createWorld(minecraft);
            }
            return;
        }

        minecraft.options.pauseOnLostFocus = false;
        switch (++ticks) {
            case 20 -> onServer(minecraft, VisualCheck::build);
            case 60 -> shoot(minecraft, "1_network");
            case 62 -> onServer(minecraft, VisualCheck::viewFromBehind);
            case 75 -> shoot(minecraft, "1_network_behind");
            case 78 -> onServer(minecraft, player -> open(player, origin));
            case 98 -> shoot(minecraft, "2_terminal");
            // Real clicks through the screen: take the first item, store it again, then store the torches.
            case 99 -> click(minecraft, 8, 18, 0);
            case 100 -> release(minecraft, 8, 18);
            case 108 -> report("take", !minecraft.player.containerMenu.getCarried().isEmpty());
            case 109 -> shoot(minecraft, "2_terminal_holding");
            case 110 -> click(minecraft, 8, 18, 0);
            case 111 -> release(minecraft, 8, 18);
            case 119 -> report("put", minecraft.player.containerMenu.getCarried().isEmpty());
            case 120 -> click(minecraft, 8, 198, InputConstants.MOD_SHIFT);
            case 121 -> release(minecraft, 8, 198);
            case 129 -> report("shift-click", minecraft.player.getInventory().getItem(0).isEmpty()
                    && ((TerminalMenu) minecraft.player.containerMenu).contents().items().contains(new StoredItem(ItemResource.of(Items.TORCH), 12)));
            case 130 -> minecraft.gui.screen().mouseScrolled(0, 0, 0, -1);
            case 134 -> shoot(minecraft, "3_scrolled");
            case 138 -> onServer(minecraft, player -> open(player, origin.west(4)));
            case 158 -> shoot(minecraft, "4_no_containers");
            case 165 -> minecraft.stop();
            default -> {}
        }
    }

    private static void createWorld(Minecraft minecraft) {
        minecraft.createWorldOpenFlows().createFreshLevel(
                "visual_check_" + System.currentTimeMillis(),
                new LevelSettings("Visual check", GameType.CREATIVE,
                        new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT),
                new WorldOptions(0L, false, false),
                registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                minecraft.gui.screen());
    }

    private static void build(ServerPlayer player) {
        ServerLevel level = player.level();
        origin = player.blockPosition().offset(0, 0, 5);
        BlockState terminal = ModBlocks.TERMINAL.get().defaultBlockState().setValue(TerminalBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(origin, terminal);
        level.setBlockAndUpdate(origin.west(4), terminal);

        // Containers level with the terminal, and one line of cables and connectors behind them.
        BlockPos corner = origin.south();
        level.setBlockAndUpdate(origin.east(2), Blocks.CHEST.defaultBlockState());
        level.setBlockAndUpdate(origin.east(4), Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(corner.east(3).above(2), Blocks.BARREL.defaultBlockState());
        BlockState connector = ModBlocks.CONNECTOR.get().defaultBlockState();
        BlockState cable = ModBlocks.CABLE.get().defaultBlockState();
        Map<BlockPos, BlockState> line = Map.of(
                corner, cable,
                corner.east(), cable,
                corner.east(2), connector.setValue(ConnectorBlock.FACING, Direction.SOUTH),
                corner.east(3), cable,
                corner.east(4), connector.setValue(ConnectorBlock.FACING, Direction.SOUTH),
                corner.east(3).above(), connector.setValue(ConnectorBlock.FACING, Direction.DOWN));
        line.forEach(level::setBlockAndUpdate);
        line.keySet().forEach(pos -> level.setBlockAndUpdate(pos, Block.updateFromNeighbourShapes(level.getBlockState(pos), level, pos)));
        // A panel with nothing linked, seen from the front.
        level.setBlockAndUpdate(origin.west(2), Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(origin.west(2).north(), connector.setValue(ConnectorBlock.FACING, Direction.NORTH));

        List<Item> items = BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR).skip(1).limit(52).toList();
        Container chest = (Container) level.getBlockEntity(origin.east(2));
        Container barrel = (Container) level.getBlockEntity(origin.east(4));
        Container top = (Container) level.getBlockEntity(corner.east(3).above(2));
        for (int slot = 0; slot < 27; slot++) {
            chest.setItem(slot, new ItemStack(items.get(slot), slot + 1));
            if (slot < 25) {
                barrel.setItem(slot, new ItemStack(items.get(27 + slot), 3));
            }
            top.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.setDamageValue(800);
        top.setItem(0, sword);
        top.setItem(1, new ItemStack(Items.DIAMOND_SWORD));
        top.setItem(2, new ItemStack(Items.ENDER_PEARL, 16));
        player.getInventory().setItem(0, new ItemStack(Items.TORCH, 12));

        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        player.teleportTo(level, origin.getX() + 1.5, origin.getY() + 2.2, origin.getZ() - 3.5, Set.of(), 0.0F, 30.0F, true);
    }

    private static void viewFromBehind(ServerPlayer player) {
        player.teleportTo(player.level(), origin.getX() + 2.0, origin.getY() + 1.5, origin.getZ() + 5.5, Set.of(), 180.0F, 25.0F, true);
    }

    private static void open(ServerPlayer player, BlockPos pos) {
        player.openMenu(player.level().getBlockState(pos).getMenuProvider(player.level(), pos));
    }

    private static void onServer(Minecraft minecraft, java.util.function.Consumer<ServerPlayer> action) {
        var server = minecraft.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    /** Clicks the middle of the slot at this position in the screen. */
    private static void click(Minecraft minecraft, int x, int y, int modifiers) {
        minecraft.gui.screen().mouseClicked(at(minecraft, x, y, modifiers), false);
    }

    private static void release(Minecraft minecraft, int x, int y) {
        minecraft.gui.screen().mouseReleased(at(minecraft, x, y, 0));
    }

    private static MouseButtonEvent at(Minecraft minecraft, int x, int y, int modifiers) {
        var screen = (AbstractContainerScreen<?>) minecraft.gui.screen();
        return new MouseButtonEvent(screen.getLeftPos() + x + 8, screen.getTopPos() + y + 8,
                new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, modifiers));
    }

    private static void report(String check, boolean passed) {
        LogUtils.getLogger().info("VISUAL CHECK {}: {}", check, passed ? "PASSED" : "FAILED");
    }

    private static void shoot(Minecraft minecraft, String name) {
        Screenshot.grab(minecraft.gameDirectory, name + ".png", minecraft.gameRenderer.mainRenderTarget(), 1, message -> {});
    }
}
