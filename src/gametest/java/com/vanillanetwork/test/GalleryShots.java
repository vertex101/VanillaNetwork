package com.vanillanetwork.test;

import com.vanillanetwork.VanillaNetwork;
import com.vanillanetwork.block.ConnectorBlock;
import com.vanillanetwork.block.ConnectorSide;
import com.vanillanetwork.block.TerminalBlock;
import com.vanillanetwork.block.entity.ConnectorBlockEntity;
import com.vanillanetwork.menu.ConnectorMenu;
import com.vanillanetwork.menu.CraftingTerminalMenu;
import com.vanillanetwork.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.FrontAndTop;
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
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Drives the gallery run: builds a storage room, takes the pictures for the mod's store pages, and quits. */
@EventBusSubscriber(modid = VanillaNetwork.MOD_ID, value = Dist.CLIENT)
public final class GalleryShots {
    private static final boolean ENABLED = Boolean.getBoolean("vanillanetwork.gallery");
    private static final Item[] PISTON = {
            Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS,
            Items.COBBLESTONE, Items.IRON_INGOT, Items.COBBLESTONE,
            Items.COBBLESTONE, Items.REDSTONE, Items.COBBLESTONE};
    private static boolean worldRequested;
    private static int ticks;
    /** Middle of the room's front edge, one block above the floor. The back wall is to the south. */
    private static BlockPos origin;

    private GalleryShots() {}

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        if (!ENABLED) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gui.toastManager().clear();
        if (minecraft.player == null) {
            if (!worldRequested && minecraft.gui.screen() != null && ++ticks > 20) {
                worldRequested = true;
                ticks = 0;
                minecraft.getTutorial().setStep(TutorialSteps.NONE);
                createWorld(minecraft);
            }
            return;
        }

        minecraft.options.pauseOnLostFocus = false;
        // Keep the pointer in a corner, so that no slot or button is highlighted.
        ObfuscationReflectionHelper.setPrivateValue(net.minecraft.client.MouseHandler.class, minecraft.mouseHandler, 1.0, "xpos");
        ObfuscationReflectionHelper.setPrivateValue(net.minecraft.client.MouseHandler.class, minecraft.mouseHandler, 1.0, "ypos");
        switch (++ticks) {
            case 5 -> minecraft.gui.hud.toggle();
            case 20 -> onServer(minecraft, GalleryShots::build);
            case 30 -> look(minecraft, 0.5, 0.7, 1.0, 0, -1);
            case 90 -> shoot(minecraft, "storage_room_front");
            case 91 -> look(minecraft, -3.4, 0.9, 1.6, -30, 1);
            case 110 -> shoot(minecraft, "storage_room");
            case 111 -> look(minecraft, 1.4, 0.9, 4.2, -40, 2);
            case 130 -> shoot(minecraft, "cables_and_connectors");
            case 131 -> look(minecraft, 0.5, 0.3, 4.0, 0, 2);
            case 150 -> shoot(minecraft, "terminals");
            case 151 -> onServer(minecraft, player -> open(player, terminal()));
            case 175 -> shoot(minecraft, "terminal_screen");
            case 176 -> {
                minecraft.gui.screen().setFocused(minecraft.gui.screen().children().getFirst());
                "iron".chars().forEach(letter -> minecraft.gui.screen().charTyped(new CharacterEvent(letter)));
            }
            case 186 -> shoot(minecraft, "terminal_search");
            case 187 -> onServer(minecraft, player -> open(player, terminal().west(2)));
            case 192 -> onServer(minecraft, GalleryShots::fillGrid);
            case 212 -> shoot(minecraft, "crafting_terminal");
            case 213 -> minecraft.gui.screen().onClose();
            case 220 -> onServer(minecraft, player ->
                    ((ConnectorBlockEntity) player.level().getBlockEntity(origin.offset(3, 1, 7))).open(player, Direction.EAST));
            case 225 -> onServer(minecraft, GalleryShots::setFilter);
            case 245 -> shoot(minecraft, "connector_filter");
            case 246 -> minecraft.gui.screen().onClose();
            case 248 -> onServer(minecraft, GalleryShots::buildSharedCable);
            case 250 -> look(minecraft, 1.3, 0.4, 1.9, 17, 10);
            case 270 -> shoot(minecraft, "shared_cable");
            case 271 -> onServer(minecraft, GalleryShots::buildAutocrafting);
            case 273 -> look(minecraft, 1.5, 0.75, 1.7, 14, 27);
            case 330 -> shoot(minecraft, "autocrafting");
            case 331 -> onServer(minecraft, player ->
                    ((ConnectorBlockEntity) player.level().getBlockEntity(origin.offset(1, 0, 4))).open(player, Direction.WEST));
            case 355 -> shoot(minecraft, "crafter_settings");
            case 360 -> minecraft.stop();
            default -> {}
        }
    }

    private static void createWorld(Minecraft minecraft) {
        minecraft.createWorldOpenFlows().createFreshLevel(
                "gallery_" + System.currentTimeMillis(),
                new LevelSettings("Gallery", GameType.CREATIVE,
                        new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT),
                new WorldOptions(0L, false, false),
                registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                minecraft.gui.screen());
    }

    private static BlockPos terminal() {
        return origin.offset(1, 1, 7);
    }

    private static void build(ServerPlayer player) {
        ServerLevel level = player.level();
        origin = player.blockPosition();
        List<BlockPos> network = new ArrayList<>();

        // The room: planks and logs around a stone brick wall.
        for (int x = -7; x <= 7; x++) {
            for (int z = -4; z <= 8; z++) {
                boolean border = Math.abs(x) == 7 || z == 8;
                place(level, x, -1, z, border ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.SPRUCE_PLANKS);
                place(level, x, 6, z, Math.abs(x) % 4 == 3 ? Blocks.SPRUCE_LOG : Blocks.DARK_OAK_PLANKS);
                for (int y = 0; y <= 5; y++) {
                    if (border) {
                        boolean pillar = Math.abs(x) == 7 && (z == 8 || z % 4 == 0);
                        place(level, x, y, z, pillar ? Blocks.SPRUCE_LOG : Blocks.STONE_BRICKS);
                    } else if (y == 5 || z < 7 && y % 2 == 0) {
                        place(level, x, y, z, Blocks.LIGHT);
                    }
                }
            }
        }

        // Shelves: columns of containers, each with a column of connectors beside it, joined along the top.
        List<Container> containers = new ArrayList<>();
        ConnectorBlock connector = ModBlocks.CONNECTOR.get();
        for (int side : new int[] {-1, 1}) {
            Direction outward = side < 0 ? Direction.WEST : Direction.EAST;
            for (int column : new int[] {4, 6}) {
                for (int y = 0; y < 4; y++) {
                    BlockPos pos = origin.offset(side * column, y, 7);
                    level.setBlockAndUpdate(pos, column == 6
                            ? Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH)
                            : Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH));
                    containers.add((Container) level.getBlockEntity(pos));
                    BlockPos panel = pos.relative(outward.getOpposite());
                    // A connector faces away from its container.
                    level.setBlockAndUpdate(panel, connector.attachedTo(outward));
                    network.add(panel);
                }
            }
        }
        for (int x = -5; x <= 5; x++) {
            network.add(cable(level, x, 4));
        }
        for (int y = 1; y < 4; y++) {
            network.add(cable(level, 0, y));
        }

        // The desk in the middle.
        for (int x = -2; x <= 2; x++) {
            place(level, x, 0, 7, Math.abs(x) == 2 ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.BOOKSHELF);
        }
        place(level, -2, 1, 7, Blocks.POTTED_FERN);
        place(level, 2, 1, 7, Blocks.POTTED_AZALEA);
        level.setBlockAndUpdate(terminal(), ModBlocks.TERMINAL.get().defaultBlockState().setValue(TerminalBlock.FACING, Direction.NORTH));
        level.setBlockAndUpdate(terminal().west(2),
                ModBlocks.CRAFTING_TERMINAL.get().defaultBlockState().setValue(TerminalBlock.FACING, Direction.NORTH));
        for (int x : new int[] {-3, 3}) {
            level.setBlockAndUpdate(origin.offset(x, 5, 4), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        network.forEach(pos -> level.setBlockAndUpdate(pos, Block.updateFromNeighbourShapes(level.getBlockState(pos), level, pos)));

        fill(containers);
        player.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        player.getInventory().setItem(1, new ItemStack(Items.IRON_AXE));
        player.getInventory().setItem(2, new ItemStack(Items.TORCH, 41));
        player.getInventory().setItem(3, new ItemStack(Items.BREAD, 12));
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
    }

    /** Four containers around one block, with a cable leading back to the terminals. */
    private static void buildSharedCable(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos shared = origin.offset(0, 1, 4);
        BlockState connectors = ModBlocks.CONNECTOR.get().defaultBlockState().setValue(ConnectorBlock.CABLE, true);
        for (Direction side : new Direction[] {Direction.WEST, Direction.EAST, Direction.UP, Direction.DOWN}) {
            level.setBlockAndUpdate(shared.relative(side), side.getAxis().isVertical()
                    ? Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH)
                    : Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
            connectors = connectors.setValue(ConnectorBlock.SIDES.get(side), ConnectorSide.CONNECTOR);
        }
        level.setBlockAndUpdate(shared, connectors);
        level.setBlockAndUpdate(shared.south(), ModBlocks.CABLE.get().defaultBlockState());
        level.setBlockAndUpdate(shared.south(2), ModBlocks.CABLE.get().defaultBlockState());
        for (BlockPos pos : List.of(shared, shared.south(), shared.south(2))) {
            level.setBlockAndUpdate(pos, Block.updateFromNeighbourShapes(level.getBlockState(pos), level, pos));
        }
    }

    /** In place of the shared cable: a chest, a Crafter making pistons, and a barrel whose contents go back into the network. */
    private static void buildAutocrafting(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos shared = origin.offset(0, 1, 4);
        for (BlockPos pos : List.of(shared, shared.west(), shared.east(), shared.above(), shared.below())) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        BlockPos crafter = origin.offset(0, 0, 4);
        level.setBlockAndUpdate(crafter, Blocks.CRAFTER.defaultBlockState().setValue(BlockStateProperties.ORIENTATION, FrontAndTop.WEST_UP));
        level.setBlockAndUpdate(crafter.west(), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH));
        level.setBlockAndUpdate(crafter.east(2), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        List<BlockPos> cables = List.of(crafter.east(), crafter.east().above(), crafter.above(), crafter.west().above());
        cables.forEach(pos -> level.setBlockAndUpdate(pos, ModBlocks.CABLE.get().defaultBlockState()));
        cables.forEach(pos -> level.setBlockAndUpdate(pos, Block.updateFromNeighbourShapes(level.getBlockState(pos), level, pos)));
        attach(player, ModBlocks.CONNECTOR.asItem(), crafter.east(2), Direction.WEST);
        attach(player, ModBlocks.CRAFTER_CONNECTOR.get(), crafter, Direction.EAST);
        attach(player, ModBlocks.IMPORT_CONNECTOR.get(), crafter.west(), Direction.UP);

        var connector = (ConnectorBlockEntity) level.getBlockEntity(crafter.east());
        connector.upgrade(Direction.WEST);
        ConnectorMenu menu = connector.settings(Direction.WEST).createMenu(0, player.getInventory(), false);
        for (int slot = 0; slot < PISTON.length; slot++) {
            menu.getSlot(slot).set(new ItemStack(PISTON[slot]));
        }
        menu.clickMenuButton(player, ConnectorMenu.BUTTON_RAISE_MORE);
    }

    /** Uses a connector on one face of a container. */
    private static void attach(ServerPlayer player, Item connector, BlockPos container, Direction face) {
        ItemStack stack = new ItemStack(connector);
        stack.useOn(new UseOnContext(player.level(), player, InteractionHand.MAIN_HAND, stack,
                new BlockHitResult(Vec3.atCenterOf(container).relative(face, 0.5), face, container, false)));
    }

    private static void place(ServerLevel level, int x, int y, int z, Block block) {
        level.setBlockAndUpdate(origin.offset(x, y, z), block.defaultBlockState());
    }

    private static BlockPos cable(ServerLevel level, int x, int y) {
        BlockPos pos = origin.offset(x, y, 7);
        level.setBlockAndUpdate(pos, ModBlocks.CABLE.get().defaultBlockState());
        return pos;
    }

    private record Stock(Item item, int count) {}

    /** What a survival player might own after a few evenings, spread over the containers. */
    private static void fill(List<Container> containers) {
        List<Stock> stock = List.of(
                new Stock(Items.COBBLESTONE, 1420), new Stock(Items.COBBLED_DEEPSLATE, 803), new Stock(Items.STONE, 256),
                new Stock(Items.DIRT, 611), new Stock(Items.GRAVEL, 187), new Stock(Items.SAND, 342), new Stock(Items.GLASS, 96),
                new Stock(Items.ANDESITE, 233), new Stock(Items.DIORITE, 148), new Stock(Items.GRANITE, 171), new Stock(Items.TUFF, 92),
                new Stock(Items.OAK_LOG, 214), new Stock(Items.SPRUCE_LOG, 387), new Stock(Items.BIRCH_LOG, 75),
                new Stock(Items.OAK_PLANKS, 128), new Stock(Items.SPRUCE_PLANKS, 190), new Stock(Items.STICK, 83),
                new Stock(Items.COAL, 298), new Stock(Items.CHARCOAL, 40), new Stock(Items.TORCH, 152),
                new Stock(Items.IRON_INGOT, 164), new Stock(Items.RAW_IRON, 58), new Stock(Items.IRON_NUGGET, 27),
                new Stock(Items.COPPER_INGOT, 233), new Stock(Items.RAW_COPPER, 310), new Stock(Items.GOLD_INGOT, 37),
                new Stock(Items.REDSTONE, 275), new Stock(Items.LAPIS_LAZULI, 119), new Stock(Items.DIAMOND, 14),
                new Stock(Items.QUARTZ, 45), new Stock(Items.CLAY_BALL, 64), new Stock(Items.BRICK, 32),
                new Stock(Items.WHEAT, 143), new Stock(Items.WHEAT_SEEDS, 220), new Stock(Items.BREAD, 31),
                new Stock(Items.CARROT, 118), new Stock(Items.POTATO, 97), new Stock(Items.BAKED_POTATO, 48),
                new Stock(Items.APPLE, 19), new Stock(Items.COOKED_BEEF, 52), new Stock(Items.LEATHER, 23),
                new Stock(Items.FEATHER, 34), new Stock(Items.STRING, 61), new Stock(Items.BONE, 72), new Stock(Items.ROTTEN_FLESH, 88),
                new Stock(Items.GUNPOWDER, 29), new Stock(Items.ENDER_PEARL, 11), new Stock(Items.ARROW, 176),
                new Stock(Items.PAPER, 26), new Stock(Items.BOOK, 9), new Stock(Items.SUGAR_CANE, 57), new Stock(Items.KELP, 66),
                new Stock(Items.IRON_SWORD, 1), new Stock(Items.IRON_CHESTPLATE, 1), new Stock(Items.SHIELD, 1),
                new Stock(Items.BUCKET, 3), new Stock(Items.WATER_BUCKET, 1), new Stock(Items.IRON_DOOR, 2), new Stock(Items.HOPPER, 5));
        List<ItemStack> stacks = new ArrayList<>();
        for (Stock entry : stock) {
            int size = new ItemStack(entry.item()).getMaxStackSize();
            for (int left = entry.count(); left > 0; left -= size) {
                stacks.add(new ItemStack(entry.item(), Math.min(left, size)));
            }
        }
        for (int index = 0; index < stacks.size(); index++) {
            containers.get(index % containers.size()).setItem(index / containers.size(), stacks.get(index));
        }
    }

    private static void fillGrid(ServerPlayer player) {
        for (int slot = 0; slot < PISTON.length; slot++) {
            player.containerMenu.getSlot(CraftingTerminalMenu.GRID_START + slot).set(new ItemStack(PISTON[slot], 16));
        }
    }

    private static void setFilter(ServerPlayer player) {
        Item[] listed = {Items.IRON_INGOT, Items.COPPER_INGOT, Items.GOLD_INGOT, Items.DIAMOND, Items.REDSTONE, Items.LAPIS_LAZULI};
        for (int slot = 0; slot < listed.length; slot++) {
            player.containerMenu.getSlot(slot).set(new ItemStack(listed[slot]));
        }
        for (int raise = 0; raise < 3; raise++) {
            player.containerMenu.clickMenuButton(player, ConnectorMenu.BUTTON_RAISE);
        }
    }

    /** Moves the player to a place relative to the room; yaw 0 faces the back wall and negative yaws turn left. */
    private static void look(Minecraft minecraft, double x, double y, double z, float yaw, float pitch) {
        onServer(minecraft, player -> player.teleportTo(player.level(), origin.getX() + x, origin.getY() + y, origin.getZ() + z,
                Set.of(), yaw, pitch, true));
    }

    private static void open(ServerPlayer player, BlockPos pos) {
        player.openMenu(player.level().getBlockState(pos).getMenuProvider(player.level(), pos));
    }

    private static void onServer(Minecraft minecraft, Consumer<ServerPlayer> action) {
        var server = minecraft.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private static void shoot(Minecraft minecraft, String name) {
        Screenshot.grab(minecraft.gameDirectory, name + ".png", minecraft.gameRenderer.mainRenderTarget(), 1, message -> {});
    }
}
