package com.vanillanetwork.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import com.vanillanetwork.VanillaNetwork;
import com.vanillanetwork.block.ConnectorBlock;
import com.vanillanetwork.block.TerminalBlock;
import com.vanillanetwork.block.entity.ConnectorBlockEntity;
import com.vanillanetwork.block.entity.ConnectorSettings;
import com.vanillanetwork.block.entity.FacadeBlockEntity;
import com.vanillanetwork.menu.ConnectorMenu;
import com.vanillanetwork.menu.CraftingTerminalMenu;
import com.vanillanetwork.menu.TerminalMenu;
import com.vanillanetwork.network.StoredItem;
import com.vanillanetwork.registry.ModBlocks;
import com.vanillanetwork.registry.ModItems;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.FrontAndTop;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** Drives the visualCheck run: builds a sample network, takes screenshots, and quits. Does nothing in other runs. */
@EventBusSubscriber(modid = VanillaNetwork.MOD_ID, value = Dist.CLIENT)
public final class VisualCheck {
    private static final boolean ENABLED = Boolean.getBoolean("vanillanetwork.visualCheck");
    private static boolean worldRequested;
    private static int ticks;
    private static BlockPos origin;
    private static long cobblestoneBefore;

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
            case 76 -> onServer(minecraft, VisualCheck::viewCloseUp);
            case 88 -> shoot(minecraft, "1_close_up");
            case 90 -> onServer(minecraft, player -> open(player, origin));
            case 104 -> at(minecraft, 26, 36, 0);
            case 107 -> shoot(minecraft, "2_terminal_tooltip");
            case 108 -> at(minecraft, -50, 0, 0);
            case 110 -> shoot(minecraft, "2_terminal");
            // Real clicks through the screen: take the first item, store it again, then store the torches.
            case 111 -> click(minecraft, 8, 18, 0);
            case 112 -> release(minecraft, 8, 18);
            case 120 -> report("take", !minecraft.player.containerMenu.getCarried().isEmpty());
            case 121 -> shoot(minecraft, "2_terminal_holding");
            case 122 -> click(minecraft, 8, 18, 0);
            case 123 -> release(minecraft, 8, 18);
            case 131 -> report("put", minecraft.player.containerMenu.getCarried().isEmpty());
            case 132 -> click(minecraft, 8, 198, InputConstants.MOD_SHIFT);
            case 133 -> release(minecraft, 8, 198);
            case 141 -> report("shift-click", minecraft.player.getInventory().getItem(0).isEmpty()
                    && ((TerminalMenu) minecraft.player.containerMenu).contents().items().contains(new StoredItem(ItemResource.of(Items.TORCH), 12)));
            case 142 -> minecraft.gui.screen().mouseScrolled(0, 0, 0, -1);
            case 146 -> shoot(minecraft, "3_scrolled");
            // Type "e" in the search box: it must search, not close the screen. Then sort by amount.
            case 148 -> {
                click(minecraft, 105, 2, 0);
                release(minecraft, 105, 2);
                minecraft.gui.screen().keyPressed(new KeyEvent(InputConstants.KEY_E, InputConstants.KEY_E, 0, false));
                "sword".chars().forEach(letter -> minecraft.gui.screen().charTyped(new CharacterEvent(letter)));
            }
            case 154 -> shoot(minecraft, "5_search");
            case 155 -> report("typing keeps the screen open", minecraft.gui.screen() instanceof AbstractContainerScreen<?>);
            case 156 -> {
                minecraft.gui.screen().mouseClicked(at(minecraft, 105, 2, 0, InputConstants.MOUSE_BUTTON_RIGHT), false);
                minecraft.gui.screen().mouseReleased(at(minecraft, 105, 2, 0, InputConstants.MOUSE_BUTTON_RIGHT));
                click(minecraft, 173, 2, 0);
                release(minecraft, 173, 2);
            }
            case 162 -> shoot(minecraft, "6_sorted_by_amount");
            // Back to the default, since the choice is remembered.
            case 163 -> click(minecraft, 173, 2, 0);
            case 164 -> onServer(minecraft, player -> open(player, origin.west(4)));
            case 184 -> shoot(minecraft, "4_no_containers");
            // Craft a furnace with real clicks: the grid must refill, and closing must return what is left in it.
            case 192 -> onServer(minecraft, player -> open(player, origin.west()));
            case 197 -> onServer(minecraft, VisualCheck::fillGrid);
            case 207 -> shoot(minecraft, "7_crafting");
            case 208 -> cobblestoneBefore = stored(minecraft, Items.COBBLESTONE);
            case 209 -> click(minecraft, 224, 196, 0);
            case 210 -> release(minecraft, 224, 196);
            case 222 -> report("craft and refill", minecraft.player.containerMenu.getCarried().is(Items.FURNACE)
                    && minecraft.player.containerMenu.getSlot(CraftingTerminalMenu.GRID_START).hasItem()
                    && minecraft.player.containerMenu.getSlot(CraftingTerminalMenu.RESULT_SLOT).hasItem()
                    && stored(minecraft, Items.COBBLESTONE) == cobblestoneBefore - 8);
            case 223 -> minecraft.gui.screen().onClose();
            case 232 -> report("closing returns items", minecraft.player.getInventory().countItem(Items.COBBLESTONE) == 8
                    && minecraft.player.getInventory().countItem(Items.FURNACE) == 1);
            // JEI's + button, if JEI is in run/<version>/visual/mods.
            case 234 -> onServer(minecraft, player -> open(player, origin.west()));
            case 244 -> {
                if (ModList.get().isLoaded("jei")) {
                    report("JEI refuses without ingredients", JeiCheck.transfer(minecraft, "diamond_block").isPresent());
                    report("JEI accepts", JeiCheck.transfer(minecraft, "furnace").isEmpty());
                }
            }
            case 259 -> {
                if (ModList.get().isLoaded("jei")) {
                    report("JEI fills the grid", minecraft.player.containerMenu.getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().is(Items.FURNACE)
                            && minecraft.player.containerMenu.getSlot(CraftingTerminalMenu.GRID_START).getItem().getCount() == 64);
                    shoot(minecraft, "8_jei");
                }
            }
            // Connector settings with real clicks: list the furnace from the hotbar, change the mode, raise the priority.
            case 264 -> minecraft.gui.screen().onClose();
            case 268 -> onServer(minecraft, player -> ((ConnectorBlockEntity) player.level().getBlockEntity(origin.south().east(2))).open(player, Direction.NORTH));
            case 278 -> {
                click(minecraft, 8, 148, InputConstants.MOD_SHIFT);
                release(minecraft, 8, 148);
                click(minecraft, 80, 41, 0);
                release(minecraft, 80, 41);
                click(minecraft, 154, 60, 0);
                release(minecraft, 154, 60);
            }
            case 290 -> {
                ConnectorMenu menu = (ConnectorMenu) minecraft.player.containerMenu;
                report("connector settings", menu.getSlot(0).getItem().is(Items.FURNACE) && menu.mode() == ConnectorSettings.Mode.EXCEPT
                        && menu.priority() == 1 && minecraft.player.getInventory().getItem(0).is(Items.FURNACE));
                shoot(minecraft, "9_connector");
            }
            // Several connectors around one cable, added by clicking the containers, then one of them broken again.
            case 294 -> minecraft.gui.screen().onClose();
            case 296 -> onServer(minecraft, VisualCheck::buildHub);
            case 312 -> shoot(minecraft, "10_hub");
            case 313 -> minecraft.gameMode.destroyBlock(((BlockHitResult) minecraft.hitResult).getBlockPos());
            case 325 -> {
                BlockState hub = minecraft.level.getBlockState(hub());
                report("breaks one connector", hub.is(ModBlocks.CONNECTOR.get()) && !ConnectorBlock.hasConnector(hub, Direction.EAST)
                        && ModBlocks.CONNECTOR.get().connectorSides(hub).size() == 3);
                shoot(minecraft, "11_hub_after_breaking");
            }
            case 326 -> onServer(minecraft, player -> connectorsAt(player, hub()).open(player, Direction.WEST));
            case 336 -> {
                click(minecraft, 8, 148, InputConstants.MOD_SHIFT);
                release(minecraft, 8, 148);
            }
            case 344 -> shoot(minecraft, "12_import");
            case 345 -> minecraft.gui.screen().onClose();
            case 347 -> onServer(minecraft, player -> connectorsAt(player, hub()).open(player, Direction.DOWN));
            case 357 -> {
                click(minecraft, 26, 148, InputConstants.MOD_SHIFT);
                release(minecraft, 26, 148);
            }
            case 365 -> {
                report("export amount", minecraft.player.containerMenu.getSlot(0).getItem().getCount() == 64);
                shoot(minecraft, "13_export");
            }
            // A crafter connector: recipe from JEI, more in stock with shift, then the upgrade.
            case 366 -> minecraft.gui.screen().onClose();
            case 368 -> onServer(minecraft, VisualCheck::buildCrafter);
            case 372 -> onServer(minecraft, player -> connectorsAt(player, crafterHub()).open(player, Direction.SOUTH));
            case 382 -> {
                if (ModList.get().isLoaded("jei")) {
                    report("JEI sets the recipe", JeiCheck.transfer(minecraft, "furnace").isEmpty());
                }
                click(minecraft, 154, 39, InputConstants.MOD_SHIFT);
                release(minecraft, 154, 39);
            }
            case 410 -> {
                ConnectorMenu menu = (ConnectorMenu) minecraft.player.containerMenu;
                report("crafter shows its result", !ModList.get().isLoaded("jei") || menu.result().is(Items.FURNACE));
                report("shift changes the amount by 16", menu.stock() == 32);
                shoot(minecraft, "14_crafter");
            }
            case 411 -> onServer(minecraft, VisualCheck::upgradeCrafter);
            case 440 -> {
                report("upgrade reaches the screen", ((ConnectorMenu) minecraft.player.containerMenu).isUpgraded());
                shoot(minecraft, "15_crafter_upgraded");
            }
            case 441 -> minecraft.gui.screen().onClose();
            case 452 -> shoot(minecraft, "16_crafter_blocks");
            // Facade cables in a wall: plain, stone bricks, grass, and a log lying on its side.
            case 456 -> onServer(minecraft, VisualCheck::buildFacades);
            case 476 -> {
                var facade = (FacadeBlockEntity) minecraft.level.getBlockEntity(facades().west(3));
                report("facade look reaches players", facade.look() != null && facade.look().is(Blocks.GRASS_BLOCK));
                shoot(minecraft, "17_facades");
            }
            case 478 -> onServer(minecraft, player -> ((FacadeBlockEntity) player.level().getBlockEntity(facades().west(2))).setLook(null));
            case 492 -> shoot(minecraft, "18_facade_cleared");
            // A crafter connector on a furnace, set up from JEI.
            case 494 -> onServer(minecraft, player -> {
                player.teleportTo(crafterHub().getX() + 0.5, crafterHub().getY(), crafterHub().getZ() + 4.5);
                player.level().setBlockAndUpdate(crafterHub().south(), Blocks.FURNACE.defaultBlockState());
                connectorsAt(player, crafterHub()).open(player, Direction.SOUTH);
            });
            case 506 -> {
                shoot(minecraft, "19_process_empty");
                if (ModList.get().isLoaded("jei")) {
                    report("JEI sets a process", JeiCheck.transferSmelting(minecraft, "stone").isEmpty());
                }
            }
            case 530 -> {
                ConnectorMenu menu = (ConnectorMenu) minecraft.player.containerMenu;
                report("process settings", !ModList.get().isLoaded("jei") || menu.isProcessing() && menu.result().is(Items.STONE)
                        && menu.getSlot(0).getItem().is(Items.COBBLESTONE) && menu.getSlot(1).getItem().isEmpty());
                shoot(minecraft, "20_process");
            }
            case 534 -> minecraft.stop();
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
        level.setBlockAndUpdate(origin.west(), ModBlocks.CRAFTING_TERMINAL.get().defaultBlockState().setValue(TerminalBlock.FACING, Direction.NORTH));

        // Containers level with the terminal, and one line of cables and connectors behind them.
        BlockPos corner = origin.south();
        level.setBlockAndUpdate(origin.east(2), Blocks.CHEST.defaultBlockState());
        level.setBlockAndUpdate(origin.east(4), Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(corner.east(3).above(2), Blocks.BARREL.defaultBlockState());
        ConnectorBlock connector = ModBlocks.CONNECTOR.get();
        BlockState cable = ModBlocks.CABLE.get().defaultBlockState();
        Map<BlockPos, BlockState> line = Map.of(
                corner, cable,
                corner.east(), cable,
                corner.east(2), connector.attachedTo(Direction.NORTH),
                corner.east(3), cable,
                corner.east(4), connector.attachedTo(Direction.NORTH),
                corner.east(3).above(), connector.attachedTo(Direction.UP));
        line.forEach(level::setBlockAndUpdate);
        line.keySet().forEach(pos -> level.setBlockAndUpdate(pos, Block.updateFromNeighbourShapes(level.getBlockState(pos), level, pos)));
        // A panel with nothing linked, seen from the front.
        level.setBlockAndUpdate(origin.west(2), Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(origin.west(2).north(), connector.attachedTo(Direction.SOUTH));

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
        // Three-digit counts, which are the ones most likely to run into each other.
        for (int slot = 5; slot < 11; slot++) {
            top.setItem(slot, new ItemStack(slot < 7 ? Items.GLASS : Items.OAK_LOG, 64));
        }
        top.setItem(3, new ItemStack(ModItems.BINDER.get(), 6));
        top.setItem(4, new ItemStack(ModItems.BINDER_MIX.get(), 4));
        player.getInventory().setItem(0, new ItemStack(Items.TORCH, 12));

        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        player.teleportTo(level, origin.getX() + 1.5, origin.getY() + 2.2, origin.getZ() - 3.5, Set.of(), 0.0F, 30.0F, true);
    }

    private static ConnectorBlockEntity connectorsAt(ServerPlayer player, BlockPos pos) {
        return (ConnectorBlockEntity) player.level().getBlockEntity(pos);
    }

    private static BlockPos hub() {
        return origin.offset(0, 1, -12);
    }

    private static void buildHub(ServerPlayer player) {
        ServerLevel level = player.level();
        level.setBlockAndUpdate(hub(), ModBlocks.CABLE.get().defaultBlockState());
        level.setBlockAndUpdate(hub().above(), ModBlocks.CABLE.get().defaultBlockState());
        ItemStack connectors = new ItemStack(ModBlocks.CONNECTOR.get(), 4);
        for (Direction side : new Direction[] {Direction.EAST, Direction.WEST, Direction.SOUTH, Direction.DOWN}) {
            BlockPos container = hub().relative(side);
            level.setBlockAndUpdate(container, (side == Direction.WEST ? Blocks.CHEST : Blocks.BARREL).defaultBlockState());
            Direction face = side.getOpposite();
            // One of each type, so that the picture shows them side by side.
            ItemStack stack = side == Direction.WEST ? new ItemStack(ModBlocks.IMPORT_CONNECTOR.get())
                    : side == Direction.DOWN ? new ItemStack(ModBlocks.EXPORT_CONNECTOR.get()) : connectors;
            stack.useOn(new UseOnContext(level, player, InteractionHand.MAIN_HAND, stack,
                    new BlockHitResult(Vec3.atCenterOf(container).relative(face, 0.5), face, container, false)));
        }
        // Looking down at the panel on the east side, past the cable.
        Vec3 target = Vec3.atCenterOf(hub()).add(0.44, 0.3, -0.1);
        Vec3 eye = target.add(-0.1, 1.2, -1.6);
        Vec3 look = target.subtract(eye);
        player.teleportTo(level, eye.x, eye.y - player.getEyeHeight(), eye.z, Set.of(),
                (float) Math.toDegrees(-Math.atan2(look.x, look.z)), (float) Math.toDegrees(-Math.asin(look.y / look.length())), true);
    }

    private static BlockPos crafterHub() {
        return hub().west(6);
    }

    /** Two crafters side by side, so that the picture shows a connector with and without the upgrade. */
    private static void buildCrafter(ServerPlayer player) {
        ServerLevel level = player.level();
        for (BlockPos hub : new BlockPos[] {crafterHub(), crafterHub().west()}) {
            BlockPos crafter = hub.south();
            level.setBlockAndUpdate(hub, ModBlocks.CABLE.get().defaultBlockState());
            level.setBlockAndUpdate(crafter, Blocks.CRAFTER.defaultBlockState().setValue(BlockStateProperties.ORIENTATION, FrontAndTop.SOUTH_UP));
            level.setBlockAndUpdate(crafter.south(), Blocks.BARREL.defaultBlockState());
            use(level, player, new ItemStack(ModBlocks.CRAFTER_CONNECTOR.get()), crafter);
        }
        BlockPos chest = crafterHub().east();
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        ((Container) level.getBlockEntity(chest)).setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        ItemStack connector = new ItemStack(ModBlocks.CONNECTOR.get());
        connector.useOn(new UseOnContext(level, player, InteractionHand.MAIN_HAND, connector,
                new BlockHitResult(Vec3.atCenterOf(chest).relative(Direction.WEST, 0.5), Direction.WEST, chest, false)));
        player.teleportTo(level, crafterHub().getX(), crafterHub().getY() - 0.4, crafterHub().getZ() - 1.6, Set.of(), 0.0F, 25.0F, true);
    }

    private static void use(ServerLevel level, ServerPlayer player, ItemStack stack, BlockPos crafter) {
        stack.useOn(new UseOnContext(level, player, InteractionHand.MAIN_HAND, stack,
                new BlockHitResult(Vec3.atCenterOf(crafter).relative(Direction.NORTH, 0.5), Direction.NORTH, crafter, false)));
    }

    private static void upgradeCrafter(ServerPlayer player) {
        ItemStack upgrade = new ItemStack(ModItems.REDSTONE_UPGRADE.get());
        player.level().getBlockState(crafterHub()).useItemOn(upgrade, player.level(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(crafterHub()).add(0.0, 0.3, 0.44), Direction.NORTH, crafterHub(), false));
    }

    private static BlockPos facades() {
        return hub().offset(-14, 0, 2);
    }

    private static void buildFacades(ServerPlayer player) {
        ServerLevel level = player.level();
        for (int x = 0; x <= 5; x++) {
            for (int y = -1; y <= 1; y++) {
                level.setBlockAndUpdate(facades().offset(-x, y, 0), Blocks.STONE_BRICKS.defaultBlockState());
            }
            level.setBlockAndUpdate(facades().west(x), (x == 0 || x == 5 ? ModBlocks.CABLE.get() : ModBlocks.FACADE_CABLE.get()).defaultBlockState());
        }
        for (int x : new int[] {0, 5}) {
            BlockPos pos = facades().west(x);
            level.setBlockAndUpdate(pos, Block.updateFromNeighbourShapes(level.getBlockState(pos), level, pos));
        }
        Item[] looks = {Items.STONE_BRICKS, Items.GRASS_BLOCK, Items.OAK_LOG};
        for (int i = 0; i < looks.length; i++) {
            BlockPos pos = facades().west(2 + i);
            Direction face = looks[i] == Items.OAK_LOG ? Direction.EAST : Direction.UP;
            level.getBlockState(pos).useItemOn(new ItemStack(looks[i]), level, player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false));
        }
        level.setBlockAndUpdate(facades().west(3).above(), Blocks.AIR.defaultBlockState());
        player.teleportTo(level, facades().getX() - 2.0, facades().getY() + 0.5, facades().getZ() - 3.2, Set.of(), 0.0F, 25.0F, true);
    }

    private static void viewFromBehind(ServerPlayer player) {
        player.teleportTo(player.level(), origin.getX() + 2.0, origin.getY() + 1.5, origin.getZ() + 5.5, Set.of(), 180.0F, 25.0F, true);
    }

    private static void fillGrid(ServerPlayer player) {
        for (int slot = 0; slot < 9; slot++) {
            if (slot != 4) {
                player.containerMenu.getSlot(CraftingTerminalMenu.GRID_START + slot).set(new ItemStack(Items.COBBLESTONE));
            }
        }
    }

    private static long stored(Minecraft minecraft, Item item) {
        return ((TerminalMenu) minecraft.player.containerMenu).contents().items().stream()
                .filter(stored -> stored.resource().is(item)).mapToLong(StoredItem::count).sum();
    }

    private static void viewCloseUp(ServerPlayer player) {
        player.teleportTo(player.level(), origin.getX() - 0.6, origin.getY() + 0.3, origin.getZ() - 1.8, Set.of(), 0.0F, 30.0F, true);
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
        return at(minecraft, x, y, modifiers, InputConstants.MOUSE_BUTTON_LEFT);
    }

    private static MouseButtonEvent at(Minecraft minecraft, int x, int y, int modifiers, int button) {
        var screen = (AbstractContainerScreen<?>) minecraft.gui.screen();
        double mouseX = screen.getLeftPos() + x + 8;
        double mouseY = screen.getTopPos() + y + 8;
        // Slots look at where the mouse is instead of at the event.
        var window = minecraft.getWindow();
        ObfuscationReflectionHelper.setPrivateValue(MouseHandler.class, minecraft.mouseHandler,
                mouseX * window.getScreenWidth() / window.getGuiScaledWidth(), "xpos");
        ObfuscationReflectionHelper.setPrivateValue(MouseHandler.class, minecraft.mouseHandler,
                mouseY * window.getScreenHeight() / window.getGuiScaledHeight(), "ypos");
        return new MouseButtonEvent(mouseX, mouseY, new MouseButtonInfo(button, modifiers));
    }

    private static void report(String check, boolean passed) {
        LogUtils.getLogger().info("VISUAL CHECK {}: {}", check, passed ? "PASSED" : "FAILED");
    }

    private static void shoot(Minecraft minecraft, String name) {
        Screenshot.grab(minecraft.gameDirectory, name + ".png", minecraft.gameRenderer.mainRenderTarget(), 1, message -> {});
    }
}
