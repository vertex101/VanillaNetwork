package com.vanillanetwork.test;

import com.vanillanetwork.VanillaNetwork;
import com.vanillanetwork.block.CableBlock;
import com.vanillanetwork.block.ConnectorBlock;
import com.vanillanetwork.block.ConnectorSide;
import com.vanillanetwork.block.ConnectorType;
import com.vanillanetwork.block.LegacyConnectorBlock;
import com.vanillanetwork.block.TerminalBlock;
import com.vanillanetwork.block.entity.ConnectorBlockEntity;
import com.vanillanetwork.block.entity.ConnectorSettings;
import com.vanillanetwork.block.entity.CrafterStatus;
import com.vanillanetwork.block.entity.FacadeBlockEntity;
import com.vanillanetwork.client.ItemSearch;
import com.vanillanetwork.menu.ConnectorMenu;
import com.vanillanetwork.menu.CraftingTerminalMenu;
import com.vanillanetwork.menu.GridPlan;
import com.vanillanetwork.menu.TerminalClickPayload;
import com.vanillanetwork.menu.TerminalContentsPayload;
import com.vanillanetwork.menu.TerminalMenu;
import com.vanillanetwork.network.StorageNetwork;
import com.vanillanetwork.network.StoredItem;
import com.vanillanetwork.registry.ModBlocks;
import com.vanillanetwork.registry.ModItems;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.FrontAndTop;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

@EventBusSubscriber(modid = VanillaNetwork.MOD_ID)
public final class NetworkTests {
    private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();
    /** Menus number the left button 0 and the right one 1, unlike the mouse itself. */
    private static final int LEFT_CLICK = 0;
    private static final BlockPos TERMINAL = new BlockPos(1, 1, 4);

    static {
        TESTS.put("finds_containers", NetworkTests::findsContainers);
        TESTS.put("double_chest_counts_once", NetworkTests::doubleChestCountsOnce);
        TESTS.put("connector_required", NetworkTests::connectorRequired);
        TESTS.put("broken_cable_splits_network", NetworkTests::brokenCableSplitsNetwork);
        TESTS.put("range_limit", NetworkTests::rangeLimit);
        TESTS.put("loops_are_safe", NetworkTests::loopsAreSafe);
        TESTS.put("cable_arms_follow_links", NetworkTests::cableArmsFollowLinks);
        TESTS.put("connector_shares_block_with_cable", NetworkTests::connectorSharesBlockWithCable);
        TESTS.put("neighbouring_connectors_link", NetworkTests::neighbouringConnectorsLink);
        TESTS.put("connector_attaches_to_all_faces", NetworkTests::connectorAttachesToAllFaces);
        TESTS.put("counts_items_across_containers", NetworkTests::countsItemsAcrossContainers);
        TESTS.put("terminal_notices_changes", NetworkTests::terminalNoticesChanges);
        TESTS.put("contents_survive_network_transfer", NetworkTests::contentsSurviveNetworkTransfer);
        TESTS.put("shortens_counts", NetworkTests::shortensCounts);
        TESTS.put("take_and_put_with_cursor", NetworkTests::takeAndPutWithCursor);
        TESTS.put("shift_click_both_ways", NetworkTests::shiftClickBothWays);
        TESTS.put("prefers_matching_container", NetworkTests::prefersMatchingContainer);
        TESTS.put("full_storage_and_inventory_lose_nothing", NetworkTests::fullStorageAndInventoryLoseNothing);
        TESTS.put("rejects_bad_requests", NetworkTests::rejectsBadRequests);
        TESTS.put("search_matches", NetworkTests::searchMatches);
        TESTS.put("recipes_craft", NetworkTests::recipesCraft);
        TESTS.put("crafting_refills_from_network", NetworkTests::craftingRefillsFromNetwork);
        TESTS.put("shift_crafting_makes_one_stack", NetworkTests::shiftCraftingMakesOneStack);
        TESTS.put("shift_crafting_stops_without_room", NetworkTests::shiftCraftingStopsWithoutRoom);
        TESTS.put("crafting_keeps_empty_buckets", NetworkTests::craftingKeepsEmptyBuckets);
        TESTS.put("clearing_grid_stores_items", NetworkTests::clearingGridStoresItems);
        TESTS.put("grid_plan_chooses_well", NetworkTests::gridPlanChoosesWell);
        TESTS.put("fill_grid_from_network_and_inventory", NetworkTests::fillGridFromNetworkAndInventory);
        TESTS.put("fill_grid_max", NetworkTests::fillGridMax);
        TESTS.put("fill_grid_keeps_items_when_full", NetworkTests::fillGridKeepsItemsWhenFull);
        TESTS.put("filter_modes", NetworkTests::filterModes);
        TESTS.put("filter_decides_destination", NetworkTests::filterDecidesDestination);
        TESTS.put("filter_copies_items_only", NetworkTests::filterCopiesItemsOnly);
        TESTS.put("filter_is_saved", NetworkTests::filterIsSaved);
        TESTS.put("building_onto_connector", NetworkTests::buildingOntoConnector);
        TESTS.put("connectors_share_a_cable", NetworkTests::connectorsShareACable);
        TESTS.put("connector_added_by_clicking_cable", NetworkTests::connectorAddedByClickingCable);
        TESTS.put("connectors_have_own_filters", NetworkTests::connectorsHaveOwnFilters);
        TESTS.put("breaking_one_connector", NetworkTests::breakingOneConnector);
        TESTS.put("all_connectors_drop", NetworkTests::allConnectorsDrop);
        TESTS.put("old_connectors_convert", NetworkTests::oldConnectorsConvert);
        TESTS.put("import_moves_into_storage", NetworkTests::importMovesIntoStorage);
        TESTS.put("import_waits_for_room", NetworkTests::importWaitsForRoom);
        TESTS.put("export_keeps_stock", NetworkTests::exportKeepsStock);
        TESTS.put("furnace_runs_itself", NetworkTests::furnaceRunsItself);
        TESTS.put("import_from_below_furnace", NetworkTests::importFromBelowFurnace);
        TESTS.put("export_amounts", NetworkTests::exportAmounts);
        TESTS.put("connector_types_are_kept", NetworkTests::connectorTypesAreKept);
        TESTS.put("crafter_waits_for_redstone", NetworkTests::crafterWaitsForRedstone);
        TESTS.put("crafter_pulses_once_per_set", NetworkTests::crafterPulsesOncePerSet);
        TESTS.put("crafter_stops_at_stock", NetworkTests::crafterStopsAtStock);
        TESTS.put("crafter_needs_all_ingredients", NetworkTests::crafterNeedsAllIngredients);
        TESTS.put("crafter_needs_room", NetworkTests::crafterNeedsRoom);
        TESTS.put("crafter_leaves_other_items_alone", NetworkTests::crafterLeavesOtherItemsAlone);
        TESTS.put("crafter_loop", NetworkTests::crafterLoop);
        TESTS.put("crafter_is_fast", NetworkTests::crafterIsFast);
        TESTS.put("import_takes_what_fits", NetworkTests::importTakesWhatFits);
        TESTS.put("shared_contents_count_once", NetworkTests::sharedContentsCountOnce);
        TESTS.put("sophisticated_controller_counts_once", NetworkTests::sophisticatedControllerCountsOnce);
        TESTS.put("sophisticated_double_chest_counts_once", NetworkTests::sophisticatedDoubleChestCountsOnce);
        TESTS.put("crafter_settings", NetworkTests::crafterSettings);
        TESTS.put("upgrade_is_kept_and_returned", NetworkTests::upgradeIsKeptAndReturned);
        TESTS.put("process_smelts_up_to_stock", NetworkTests::processSmeltsUpToStock);
        TESTS.put("process_keeps_machine_busy", NetworkTests::processKeepsMachineBusy);
        TESTS.put("process_ignores_fuel", NetworkTests::processIgnoresFuel);
        TESTS.put("process_sends_full_sets", NetworkTests::processSendsFullSets);
        TESTS.put("process_reports_problems", NetworkTests::processReportsProblems);
        TESTS.put("process_settings", NetworkTests::processSettings);
        TESTS.put("facade_links", NetworkTests::facadeLinks);
        TESTS.put("facade_copies_looks", NetworkTests::facadeCopiesLooks);
        TESTS.put("facade_look_is_kept", NetworkTests::facadeLookIsKept);
        TESTS.put("facade_replaces_cable", NetworkTests::facadeReplacesCable);
        TESTS.put("blocks_drop_themselves", NetworkTests::blocksDropThemselves);
    }

    private NetworkTests() {}

    @SubscribeEvent
    static void registerFunctions(RegisterEvent event) {
        TESTS.forEach((name, test) -> event.register(Registries.TEST_FUNCTION, id(name), () -> test));
    }

    @SubscribeEvent
    static void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(id("default"));
        TESTS.keySet().forEach(name -> event.registerTest(id(name), new FunctionGameTestInstance(
                ResourceKey.create(Registries.TEST_FUNCTION, id(name)),
                new TestData<>(environment, id("test_area"), 200, 1, true))));
    }

    private static void findsContainers(GameTestHelper helper) {
        cableLine(helper, 4);
        attach(helper, new BlockPos(3, 1, 4), Direction.NORTH, Blocks.CHEST);
        attach(helper, new BlockPos(4, 1, 4), Direction.UP, Blocks.BARREL);
        attach(helper, new BlockPos(5, 1, 4), Direction.SOUTH, Blocks.STONE);
        expect(helper, 2);
        helper.succeed();
    }

    private static void doubleChestCountsOnce(GameTestHelper helper) {
        cableLine(helper, 4);
        attach(helper, new BlockPos(3, 1, 4), Direction.NORTH, Blocks.CHEST);
        attach(helper, new BlockPos(4, 1, 4), Direction.NORTH, Blocks.CHEST);
        expect(helper, 2);
        // Join the two chests: facing north, the LEFT half's partner is to the east.
        var chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
        helper.setBlock(new BlockPos(3, 1, 2), Blocks.AIR);
        helper.setBlock(new BlockPos(4, 1, 2), Blocks.AIR);
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        helper.getLevel().setBlock(helper.absolutePos(new BlockPos(3, 1, 2)), chest.setValue(ChestBlock.TYPE, ChestType.LEFT), flags);
        helper.getLevel().setBlock(helper.absolutePos(new BlockPos(4, 1, 2)), chest.setValue(ChestBlock.TYPE, ChestType.RIGHT), flags);
        expect(helper, 1);
        helper.succeed();
    }

    private static void connectorRequired(GameTestHelper helper) {
        cableLine(helper, 2);
        helper.setBlock(new BlockPos(4, 1, 4), Blocks.CHEST);
        expect(helper, 0);
        helper.succeed();
    }

    private static void brokenCableSplitsNetwork(GameTestHelper helper) {
        cableLine(helper, 4);
        attach(helper, new BlockPos(5, 1, 4), Direction.NORTH, Blocks.CHEST);
        expect(helper, 1);
        helper.setBlock(new BlockPos(3, 1, 4), Blocks.AIR);
        expect(helper, 0);
        helper.succeed();
    }

    private static void rangeLimit(GameTestHelper helper) {
        cableLine(helper, 4);
        attach(helper, new BlockPos(5, 1, 4), Direction.NORTH, Blocks.CHEST);
        // Four cables, then the connector: five blocks from the terminal.
        BlockPos start = helper.absolutePos(TERMINAL);
        helper.assertValueEqual(StorageNetwork.scan(helper.getLevel(), start, 5).containers().size(), 1, "containers in range");
        helper.assertValueEqual(StorageNetwork.scan(helper.getLevel(), start, 4).containers().size(), 0, "containers out of range");
        helper.succeed();
    }

    private static void loopsAreSafe(GameTestHelper helper) {
        cableLine(helper, 4);
        for (int x = 2; x <= 5; x++) {
            helper.setBlock(new BlockPos(x, 2, 4), ModBlocks.CABLE.get());
        }
        attach(helper, new BlockPos(5, 1, 4), Direction.NORTH, Blocks.CHEST);
        expect(helper, 1);
        helper.succeed();
    }

    private static void cableArmsFollowLinks(GameTestHelper helper) {
        BlockPos cable = new BlockPos(4, 2, 4);
        helper.setBlock(cable, ModBlocks.CABLE.get());
        helper.setBlock(cable.east(), ModBlocks.CABLE.get());
        helper.setBlock(cable.above(), Blocks.CHEST);
        attach(helper, cable, Direction.NORTH, Blocks.CHEST);
        // The panel side of a connector, and the front of a terminal, must not link.
        helper.setBlock(cable.south(), ModBlocks.CONNECTOR.get().attachedTo(Direction.NORTH));
        helper.setBlock(cable.west(), ModBlocks.TERMINAL.get().defaultBlockState().setValue(TerminalBlock.FACING, Direction.EAST));
        helper.assertBlockProperty(cable, CableBlock.EAST, true);
        helper.assertBlockProperty(cable, CableBlock.NORTH, true);
        helper.assertBlockProperty(cable, CableBlock.UP, false);
        helper.assertBlockProperty(cable, CableBlock.SOUTH, false);
        helper.assertBlockProperty(cable, CableBlock.WEST, false);
        helper.setBlock(cable.east(), Blocks.AIR);
        helper.assertBlockProperty(cable, CableBlock.EAST, false);
        helper.succeed();
    }

    private static void connectorSharesBlockWithCable(GameTestHelper helper) {
        BlockPos connector = new BlockPos(4, 4, 4);
        helper.setBlock(connector.north(), Blocks.CHEST);
        helper.setBlock(connector, ModBlocks.CONNECTOR.get().attachedTo(Direction.NORTH));
        // Alone, it is a panel two pixels thick against the chest.
        BlockPos pos = helper.absolutePos(connector);
        helper.assertValueEqual(helper.getLevel().getBlockState(pos).getShape(helper.getLevel(), pos).bounds().getZsize(), 0.125, "panel thickness");
        for (Direction side : Direction.values()) {
            if (side != Direction.NORTH) {
                helper.setBlock(connector.relative(side), ModBlocks.CABLE.get());
                helper.assertBlockProperty(connector, ConnectorBlock.SIDES.get(side), ConnectorSide.CABLE);
                helper.assertBlockProperty(connector.relative(side), CableBlock.PROPERTY_BY_DIRECTION.get(side.getOpposite()), true);
            }
        }
        helper.setBlock(connector.north(), ModBlocks.CABLE.get());
        helper.assertBlockProperty(connector, ConnectorBlock.SIDES.get(Direction.NORTH), ConnectorSide.CONNECTOR);
        helper.succeed();
    }

    /** A row of containers needs only connectors, with no cable between them. */
    private static void neighbouringConnectorsLink(GameTestHelper helper) {
        cableLine(helper, 0);
        for (int x = 1; x <= 3; x++) {
            helper.setBlock(TERMINAL.east(x), ModBlocks.CONNECTOR.get().attachedTo(Direction.NORTH));
            helper.setBlock(TERMINAL.east(x).north(), Blocks.BARREL);
        }
        expect(helper, 3);
        helper.succeed();
    }

    private static void connectorAttachesToAllFaces(GameTestHelper helper) {
        BlockPos chest = new BlockPos(4, 4, 4);
        helper.setBlock(chest, Blocks.CHEST);
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.CONNECTOR.get(), Direction.values().length));
        for (Direction face : Direction.values()) {
            BlockPos clicked = helper.absolutePos(chest);
            player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(clicked).relative(face, 0.5), face, clicked, false)));
            helper.assertBlockProperty(chest.relative(face), ConnectorBlock.SIDES.get(face.getOpposite()), ConnectorSide.CONNECTOR);
        }
        helper.succeed();
    }

    private static void blocksDropThemselves(GameTestHelper helper) {
        int x = 1;
        for (var block : new Block[] {ModBlocks.CABLE.get(), ModBlocks.CONNECTOR.get(), ModBlocks.TERMINAL.get(), ModBlocks.CRAFTING_TERMINAL.get(),
                ModBlocks.FACADE_CABLE.get()}) {
            BlockPos pos = new BlockPos(x, 1, 4);
            helper.setBlock(pos, block);
            helper.getLevel().destroyBlock(helper.absolutePos(pos), true);
            helper.assertItemEntityPresent(block.asItem(), pos, 1.5);
            x += 2;
        }
        helper.succeed();
    }

    private static void countsItemsAcrossContainers(GameTestHelper helper) {
        fillTwoContainers(helper);
        List<StoredItem> items = StorageNetwork.scan(helper.getLevel(), helper.absolutePos(TERMINAL)).countItems(helper.getLevel());
        ItemStack damaged = new ItemStack(Items.IRON_SWORD);
        damaged.setDamageValue(10);
        // Damaged and undamaged swords are different items.
        helper.assertValueEqual(Set.copyOf(items), Set.of(
                new StoredItem(ItemResource.of(Items.COBBLESTONE), 138),
                new StoredItem(ItemResource.of(Items.IRON_SWORD), 1),
                new StoredItem(ItemResource.of(damaged), 1)), "stored items");
        // Looking must never move anything.
        helper.assertValueEqual(container(helper, new BlockPos(3, 1, 2)).getItem(0).getCount(), 64, "cobblestone left in the chest");
        helper.succeed();
    }

    private static void terminalNoticesChanges(GameTestHelper helper) {
        fillTwoContainers(helper);
        TerminalMenu menu = new TerminalMenu(1, helper.makeMockPlayer(GameType.SURVIVAL).getInventory(),
                ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(TERMINAL)));
        helper.assertTrue(menu.refresh(), "first read should count as a change");
        helper.assertValueEqual(menu.contents().containerCount(), 2, "linked containers");
        helper.assertFalse(menu.refresh(), "nothing changed");
        container(helper, new BlockPos(3, 1, 2)).setItem(5, new ItemStack(Items.DIAMOND, 3));
        helper.assertTrue(menu.refresh(), "added diamonds should be noticed");
        helper.assertTrue(menu.contents().items().contains(new StoredItem(ItemResource.of(Items.DIAMOND), 3)), "diamonds should be listed");
        helper.succeed();
    }

    private static void contentsSurviveNetworkTransfer(GameTestHelper helper) {
        ItemStack named = new ItemStack(Items.DIAMOND_PICKAXE);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Digger"));
        var sent = new TerminalContentsPayload(7, 3, List.of(
                new StoredItem(ItemResource.of(named), 1), new StoredItem(ItemResource.of(Items.DIRT), 5_000_000_000L)));
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        TerminalContentsPayload.STREAM_CODEC.encode(buffer, sent);
        helper.assertValueEqual(TerminalContentsPayload.STREAM_CODEC.decode(buffer), sent, "received contents");
        helper.succeed();
    }

    private static void shortensCounts(GameTestHelper helper) {
        Map.of(999L, "999", 1000L, "1K", 1299L, "1.2K", 9999L, "9.9K", 12_345L, "12K", 999_999L, "999K", 3_400_000L, "3.4M", 5_000_000_000L, "5B")
                .forEach((count, text) -> helper.assertValueEqual(StoredItem.shorten(count), text, "short count"));
        helper.succeed();
    }

    private static void takeAndPutWithCursor(GameTestHelper helper) {
        fillTwoContainers(helper);
        TerminalMenu menu = openMenu(helper, helper.makeMockPlayer(GameType.SURVIVAL));
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE);
        menu.handleClick(TerminalClickPayload.Action.TAKE_STACK, cobble);
        expectStack(helper, menu.getCarried(), Items.COBBLESTONE, 64);
        helper.assertValueEqual(stored(helper, cobble), 74L, "stored after taking a stack");
        menu.handleClick(TerminalClickPayload.Action.PUT_ONE, null);
        expectStack(helper, menu.getCarried(), Items.COBBLESTONE, 63);
        menu.handleClick(TerminalClickPayload.Action.PUT_ALL, null);
        helper.assertTrue(menu.getCarried().isEmpty(), "cursor should be empty");
        helper.assertValueEqual(stored(helper, cobble), 138L, "stored after putting everything back");
        menu.handleClick(TerminalClickPayload.Action.TAKE_HALF, cobble);
        expectStack(helper, menu.getCarried(), Items.COBBLESTONE, 32);
        menu.handleClick(TerminalClickPayload.Action.PUT_ALL, null);
        // Half of a single item is that item, and its data must survive.
        ItemStack damaged = new ItemStack(Items.IRON_SWORD);
        damaged.setDamageValue(10);
        menu.handleClick(TerminalClickPayload.Action.TAKE_HALF, ItemResource.of(damaged));
        helper.assertTrue(ItemStack.matches(menu.getCarried(), damaged), "should hold the damaged sword");
        helper.succeed();
    }

    private static void shiftClickBothWays(GameTestHelper helper) {
        fillTwoContainers(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        TerminalMenu menu = openMenu(helper, player);
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE);
        menu.handleClick(TerminalClickPayload.Action.TAKE_TO_INVENTORY, cobble);
        // Like a vanilla chest, the last hotbar slot fills first.
        expectStack(helper, player.getInventory().getItem(8), Items.COBBLESTONE, 64);
        helper.assertValueEqual(stored(helper, cobble), 74L, "stored after taking");
        menu.quickMoveStack(player, 35);
        helper.assertTrue(player.getInventory().getItem(8).isEmpty(), "hotbar slot should be empty");
        helper.assertValueEqual(stored(helper, cobble), 138L, "stored after putting back");
        helper.succeed();
    }

    private static void prefersMatchingContainer(GameTestHelper helper) {
        fillTwoContainers(helper);
        container(helper, new BlockPos(5, 1, 6)).setItem(0, new ItemStack(Items.DIAMOND));
        TerminalMenu menu = openMenu(helper, helper.makeMockPlayer(GameType.SURVIVAL));
        // The chest is closer, but only the barrel holds diamonds.
        menu.setCarried(new ItemStack(Items.DIAMOND, 5));
        menu.handleClick(TerminalClickPayload.Action.PUT_ALL, null);
        expectStack(helper, container(helper, new BlockPos(5, 1, 6)).getItem(0), Items.DIAMOND, 6);
        helper.succeed();
    }

    private static void fullStorageAndInventoryLoseNothing(GameTestHelper helper) {
        cableLine(helper, 1);
        attach(helper, new BlockPos(2, 1, 4), Direction.NORTH, Blocks.BARREL);
        Container barrel = container(helper, new BlockPos(2, 1, 2));
        for (int slot = 0; slot < 27; slot++) {
            barrel.setItem(slot, new ItemStack(Items.DIRT, slot == 0 ? 54 : 64));
        }
        ItemResource dirt = ItemResource.of(Items.DIRT);
        long total = 27 * 64 - 10;
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        TerminalMenu menu = openMenu(helper, player);
        // Room for only 10 of these 64.
        player.getInventory().setItem(0, new ItemStack(Items.DIRT, 64));
        menu.quickMoveStack(player, 27);
        expectStack(helper, player.getInventory().getItem(0), Items.DIRT, 54);
        helper.assertValueEqual(stored(helper, dirt), total + 10, "stored in full barrel");
        // An unrelated item does not fit at all.
        menu.setCarried(new ItemStack(Items.STONE, 7));
        menu.handleClick(TerminalClickPayload.Action.PUT_ALL, null);
        expectStack(helper, menu.getCarried(), Items.STONE, 7);
        menu.setCarried(ItemStack.EMPTY);
        // The player has room for 10 dirt and nothing else.
        for (int slot = 1; slot < 36; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
        }
        menu.handleClick(TerminalClickPayload.Action.TAKE_TO_INVENTORY, dirt);
        expectStack(helper, player.getInventory().getItem(0), Items.DIRT, 64);
        helper.assertValueEqual(stored(helper, dirt), total, "stored after filling the inventory");
        menu.handleClick(TerminalClickPayload.Action.TAKE_TO_INVENTORY, dirt);
        helper.assertValueEqual(stored(helper, dirt), total, "stored when the inventory is full");
        helper.succeed();
    }

    /** What a modified client could send. */
    private static void rejectsBadRequests(GameTestHelper helper) {
        fillTwoContainers(helper);
        TerminalMenu menu = openMenu(helper, helper.makeMockPlayer(GameType.SURVIVAL));
        menu.handleClick(TerminalClickPayload.Action.TAKE_STACK, ItemResource.of(Items.NETHERITE_BLOCK));
        menu.handleClick(TerminalClickPayload.Action.TAKE_HALF, ItemResource.of(Items.NETHERITE_BLOCK));
        menu.handleClick(TerminalClickPayload.Action.TAKE_STACK, null);
        menu.handleClick(TerminalClickPayload.Action.TAKE_TO_INVENTORY, ItemResource.EMPTY);
        menu.handleClick(TerminalClickPayload.Action.PUT_ALL, null);
        helper.assertTrue(menu.getCarried().isEmpty(), "nothing should have been taken");
        // Taking with a full cursor must not overwrite what it holds.
        menu.setCarried(new ItemStack(Items.DIAMOND, 2));
        menu.handleClick(TerminalClickPayload.Action.TAKE_STACK, ItemResource.of(Items.COBBLESTONE));
        expectStack(helper, menu.getCarried(), Items.DIAMOND, 2);
        helper.assertValueEqual(stored(helper, ItemResource.of(Items.COBBLESTONE)), 138L, "stored cobblestone");
        helper.succeed();
    }

    private static void searchMatches(GameTestHelper helper) {
        helper.assertTrue(ItemSearch.matches("", "Oak Planks", "minecraft"), "an empty search shows everything");
        helper.assertTrue(ItemSearch.matches("PLANK oak", "Oak Planks", "minecraft"), "any case, any order");
        helper.assertFalse(ItemSearch.matches("oak door", "Oak Planks", "minecraft"), "every word must match");
        helper.assertTrue(ItemSearch.matches("@vanillanet cable", "Network Cable", "vanillanetwork"), "mod and name");
        helper.assertFalse(ItemSearch.matches("@vanillanet", "Oak Planks", "minecraft"), "other mod");
        helper.succeed();
    }

    private static void recipesCraft(GameTestHelper helper) {
        Item cu = Items.COPPER_INGOT;
        Item binder = ModItems.BINDER.get();
        expectCraft(helper, ModBlocks.CABLE.asItem(), 8, binder, binder, binder, cu, cu, cu, binder, binder, binder);
        expectCraft(helper, ModBlocks.FACADE_CABLE.asItem(), 1, ModBlocks.CABLE.asItem(), binder);
        expectCraft(helper, ModBlocks.CRAFTING_TERMINAL.asItem(), 1, ModBlocks.TERMINAL.asItem(), Items.CRAFTING_TABLE);
        // Shapeless and small enough for the inventory's own 2x2 grid; red sand and coarse dirt also work.
        expectCraft(helper, ModItems.BINDER_MIX.get(), 4, Items.DIRT, Items.SAND, Items.AIR, Items.GRAVEL, Items.CLAY_BALL);
        expectCraft(helper, ModItems.BINDER_MIX.get(), 4, Items.RED_SAND, Items.COARSE_DIRT, Items.AIR, Items.CLAY_BALL, Items.GRAVEL);
        SingleRecipeInput mix = new SingleRecipeInput(new ItemStack(ModItems.BINDER_MIX.get()));
        ItemStack smelted = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.SMELTING, mix, helper.getLevel())
                .map(recipe -> recipe.value().assemble(mix)).orElse(ItemStack.EMPTY);
        expectStack(helper, smelted, binder, 1);
        expectCraft(helper, ModBlocks.IMPORT_CONNECTOR.get(), 1, ModBlocks.CONNECTOR.asItem(), Items.HOPPER);
        expectCraft(helper, ModBlocks.EXPORT_CONNECTOR.get(), 1, ModBlocks.CONNECTOR.asItem(), Items.DROPPER);
        expectCraft(helper, ModBlocks.CRAFTER_CONNECTOR.get(), 1, ModBlocks.CONNECTOR.asItem(), Items.REDSTONE, Items.CRAFTING_TABLE);
        expectCraft(helper, ModItems.REDSTONE_UPGRADE.get(), 1, Items.REPEATER, Items.REDSTONE_TORCH, cu);
        expectCraft(helper, ModBlocks.CONNECTOR.asItem(), 4, Items.AIR, cu, Items.AIR, cu, Items.HOPPER, cu, Items.AIR, cu, Items.AIR);
        Item plank = Items.BIRCH_PLANKS;
        expectCraft(helper, ModBlocks.TERMINAL.asItem(), 1, plank, Items.GLASS, plank, cu, Items.REDSTONE, cu, plank, plank, plank);
        helper.succeed();
    }

    private static void expectCraft(GameTestHelper helper, Item result, int count, Item... grid) {
        CraftingInput input = CraftingInput.of(3, 3, Arrays.stream(Arrays.copyOf(grid, 9)).map(item -> item == null ? ItemStack.EMPTY : new ItemStack(item)).toList());
        ItemStack crafted = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
        expectStack(helper, crafted, result, count);
    }

    private static void craftingRefillsFromNetwork(GameTestHelper helper) {
        fillTwoContainers(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        CraftingTerminalMenu menu = openCraftingMenu(helper, player);
        ItemResource cobble = ItemResource.of(Items.COBBLESTONE);
        for (int slot = 0; slot < 9; slot++) {
            if (slot != 4) {
                menu.getSlot(CraftingTerminalMenu.GRID_START + slot).set(new ItemStack(Items.COBBLESTONE));
            }
        }
        expectStack(helper, menu.getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem(), Items.FURNACE, 1);
        menu.clicked(CraftingTerminalMenu.RESULT_SLOT, LEFT_CLICK, ContainerInput.PICKUP, player);
        expectStack(helper, menu.getCarried(), Items.FURNACE, 1);
        helper.assertValueEqual(stored(helper, cobble), 130L, "stored after refilling 8");
        expectStack(helper, menu.getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem(), Items.FURNACE, 1);
        // 130 left refill 16 more times; the last refill is incomplete, so crafting stops there.
        menu.setCarried(ItemStack.EMPTY);
        menu.quickMoveStack(player, CraftingTerminalMenu.RESULT_SLOT);
        helper.assertValueEqual(player.getInventory().countItem(Items.FURNACE), 17, "furnaces");
        helper.assertValueEqual(stored(helper, cobble), 0L, "stored after using it all");
        int inGrid = 0;
        for (int slot = 0; slot < 9; slot++) {
            inGrid += menu.getSlot(CraftingTerminalMenu.GRID_START + slot).getItem().getCount();
        }
        helper.assertValueEqual(inGrid, 2, "cobblestone left in the grid");
        helper.succeed();
    }

    private static void shiftCraftingMakesOneStack(GameTestHelper helper) {
        fillTwoContainers(helper);
        container(helper, new BlockPos(5, 1, 6)).setItem(0, new ItemStack(Items.OAK_LOG, 64));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        CraftingTerminalMenu menu = openCraftingMenu(helper, player);
        menu.getSlot(CraftingTerminalMenu.GRID_START).set(new ItemStack(Items.OAK_LOG));
        menu.quickMoveStack(player, CraftingTerminalMenu.RESULT_SLOT);
        helper.assertValueEqual(player.getInventory().countItem(Items.OAK_PLANKS), 64, "planks");
        helper.assertValueEqual(stored(helper, ItemResource.of(Items.OAK_LOG)), 48L, "logs left");
        helper.succeed();
    }

    private static void shiftCraftingStopsWithoutRoom(GameTestHelper helper) {
        fillTwoContainers(helper);
        container(helper, new BlockPos(5, 1, 6)).setItem(0, new ItemStack(Items.OAK_LOG, 64));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (int slot = 0; slot < 36; slot++) {
            player.getInventory().setItem(slot, slot == 0 ? new ItemStack(Items.OAK_PLANKS, 54) : new ItemStack(Items.STONE, 64));
        }
        CraftingTerminalMenu menu = openCraftingMenu(helper, player);
        menu.getSlot(CraftingTerminalMenu.GRID_START).set(new ItemStack(Items.OAK_LOG));
        menu.quickMoveStack(player, CraftingTerminalMenu.RESULT_SLOT);
        // Room for 10, so two crafts of 4 fit.
        helper.assertValueEqual(player.getInventory().countItem(Items.OAK_PLANKS), 62, "planks");
        helper.assertValueEqual(stored(helper, ItemResource.of(Items.OAK_LOG)), 62L, "logs left");
        helper.assertItemEntityNotPresent(Items.OAK_PLANKS);
        helper.succeed();
    }

    private static void craftingKeepsEmptyBuckets(GameTestHelper helper) {
        fillTwoContainers(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        CraftingTerminalMenu menu = openCraftingMenu(helper, player);
        Item[] cake = {Items.MILK_BUCKET, Items.MILK_BUCKET, Items.MILK_BUCKET, Items.SUGAR, Items.EGG, Items.SUGAR, Items.WHEAT, Items.WHEAT, Items.WHEAT};
        for (int slot = 0; slot < 9; slot++) {
            menu.getSlot(CraftingTerminalMenu.GRID_START + slot).set(new ItemStack(cake[slot]));
        }
        menu.quickMoveStack(player, CraftingTerminalMenu.RESULT_SLOT);
        helper.assertValueEqual(player.getInventory().countItem(Items.CAKE), 1, "cakes");
        for (int slot = 0; slot < 9; slot++) {
            ItemStack left = menu.getSlot(CraftingTerminalMenu.GRID_START + slot).getItem();
            helper.assertTrue(slot < 3 ? left.is(Items.BUCKET) : left.isEmpty(), "slot " + slot + " holds " + left);
        }
        helper.succeed();
    }

    private static void clearingGridStoresItems(GameTestHelper helper) {
        fillTwoContainers(helper);
        CraftingTerminalMenu menu = openCraftingMenu(helper, helper.makeMockPlayer(GameType.SURVIVAL));
        menu.getSlot(CraftingTerminalMenu.GRID_START + 3).set(new ItemStack(Items.COBBLESTONE, 12));
        menu.getSlot(CraftingTerminalMenu.GRID_START + 8).set(new ItemStack(Items.OAK_LOG, 2));
        menu.handleClick(TerminalClickPayload.Action.CLEAR_GRID, null);
        helper.assertValueEqual(stored(helper, ItemResource.of(Items.COBBLESTONE)), 150L, "stored cobblestone");
        helper.assertValueEqual(stored(helper, ItemResource.of(Items.OAK_LOG)), 2L, "stored logs");
        helper.assertTrue(menu.slots.subList(CraftingTerminalMenu.RESULT_SLOT, menu.slots.size()).stream().noneMatch(Slot::hasItem), "grid and result should be empty");
        helper.succeed();
    }

    private static final BlockPos CHEST_CONNECTOR = new BlockPos(3, 1, 3);
    private static final BlockPos BARREL_CONNECTOR = new BlockPos(5, 1, 5);

    private static void filterModes(GameTestHelper helper) {
        fillTwoContainers(helper);
        ConnectorMenu chest = connectorMenu(helper, CHEST_CONNECTOR);
        ConnectorMenu barrel = connectorMenu(helper, BARREL_CONNECTOR);
        // One click, since the barrel lists nothing.
        barrel.clickMenuButton(null, ConnectorMenu.BUTTON_MODE);
        helper.assertValueEqual(barrel.mode(), ConnectorSettings.Mode.NOTHING, "barrel mode");
        list(chest, Items.DIAMOND);
        StorageNetwork network = StorageNetwork.scan(helper.getLevel(), helper.absolutePos(TERMINAL));
        ItemResource dirt = ItemResource.of(Items.DIRT);
        ItemResource diamond = ItemResource.of(Items.DIAMOND);
        helper.assertValueEqual(network.insert(helper.getLevel(), dirt, 5), 0, "dirt allowed by neither");
        helper.assertValueEqual(network.insert(helper.getLevel(), diamond, 5), 5, "diamonds listed for the chest");
        chest.clickMenuButton(null, ConnectorMenu.BUTTON_MODE);
        helper.assertValueEqual(network.insert(helper.getLevel(), diamond, 5), 0, "diamonds excluded");
        helper.assertValueEqual(network.insert(helper.getLevel(), dirt, 5), 5, "dirt not excluded");
        // Filters never stop items from being taken: 10 of these are in the barrel.
        helper.assertValueEqual(network.extract(helper.getLevel(), ItemResource.of(Items.COBBLESTONE), 200), 138, "cobblestone taken");
        helper.succeed();
    }

    private static void filterDecidesDestination(GameTestHelper helper) {
        fillTwoContainers(helper);
        Container chest = container(helper, new BlockPos(3, 1, 2));
        Container barrel = container(helper, new BlockPos(5, 1, 6));
        ConnectorMenu barrelMenu = connectorMenu(helper, BARREL_CONNECTOR);
        StorageNetwork network = StorageNetwork.scan(helper.getLevel(), helper.absolutePos(TERMINAL));
        network.insert(helper.getLevel(), ItemResource.of(Items.DIRT), 1);
        helper.assertValueEqual(chest.countItem(Items.DIRT), 1, "closest container first");
        // The chest now holds dirt, but the barrel is set up for it. A damaged sword counts as a sword.
        list(barrelMenu, Items.DIRT);
        list(barrelMenu, Items.IRON_SWORD);
        network.insert(helper.getLevel(), ItemResource.of(Items.DIRT), 1);
        ItemStack damaged = new ItemStack(Items.IRON_SWORD);
        damaged.setDamageValue(50);
        network.insert(helper.getLevel(), ItemResource.of(damaged), 1);
        helper.assertValueEqual(barrel.countItem(Items.DIRT), 1, "listed container before one that holds it");
        helper.assertValueEqual(barrel.countItem(Items.IRON_SWORD), 2, "swords in the barrel");
        // Priority beats everything else.
        connectorMenu(helper, CHEST_CONNECTOR).clickMenuButton(null, ConnectorMenu.BUTTON_RAISE);
        network.insert(helper.getLevel(), ItemResource.of(Items.DIRT), 1);
        helper.assertValueEqual(chest.countItem(Items.DIRT), 2, "higher priority first");
        for (int i = 0; i < 30; i++) {
            barrelMenu.clickMenuButton(null, ConnectorMenu.BUTTON_LOWER);
        }
        helper.assertValueEqual(barrelMenu.priority(), -9, "lowest priority");
        helper.succeed();
    }

    /** No click may turn a filter's copy into a real item, or use up the player's own. */
    private static void filterCopiesItemsOnly(GameTestHelper helper) {
        fillTwoContainers(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 5));
        ConnectorMenu menu = connectorMenu(helper, CHEST_CONNECTOR, player);
        menu.clicked(36, LEFT_CLICK, ContainerInput.QUICK_MOVE, player);
        menu.clicked(36, LEFT_CLICK, ContainerInput.QUICK_MOVE, player);
        expectStack(helper, menu.getSlot(0).getItem(), Items.DIAMOND, 1);
        helper.assertTrue(menu.getSlot(1).getItem().isEmpty(), "the same item should be listed once");
        for (ContainerInput input : ContainerInput.values()) {
            for (int button : new int[] {LEFT_CLICK, 1, 3, 40}) {
                menu.clicked(0, button, input, player);
                menu.setCarried(ItemStack.EMPTY.copy());
                if (menu.getSlot(0).getItem().isEmpty()) {
                    menu.getSlot(0).set(new ItemStack(Items.DIAMOND));
                }
            }
        }
        // Double-clicking a real stack gathers matching items, but not the copy.
        menu.setCarried(new ItemStack(Items.DIAMOND));
        menu.clicked(10, LEFT_CLICK, ContainerInput.PICKUP_ALL, player);
        helper.assertValueEqual(menu.getCarried().getCount() + player.getInventory().countItem(Items.DIAMOND), 6, "diamonds owned");
        menu.setCarried(new ItemStack(Items.DIRT, 20));
        menu.clicked(4, LEFT_CLICK, ContainerInput.PICKUP, player);
        expectStack(helper, menu.getSlot(4).getItem(), Items.DIRT, 1);
        expectStack(helper, menu.getCarried(), Items.DIRT, 20);
        helper.assertItemEntityNotPresent(Items.DIAMOND);
        // Breaking the connector must not drop the copies either.
        helper.getLevel().destroyBlock(helper.absolutePos(CHEST_CONNECTOR), true);
        helper.assertItemEntityNotPresent(Items.DIAMOND);
        helper.assertItemEntityNotPresent(Items.DIRT);
        helper.succeed();
    }

    private static void filterIsSaved(GameTestHelper helper) {
        fillTwoContainers(helper);
        ConnectorMenu menu = connectorMenu(helper, CHEST_CONNECTOR);
        menu.getSlot(6).set(new ItemStack(Items.EMERALD));
        menu.clickMenuButton(null, ConnectorMenu.BUTTON_MODE);
        menu.clickMenuButton(null, ConnectorMenu.BUTTON_RAISE);
        BlockPos pos = helper.absolutePos(CHEST_CONNECTOR);
        var registries = helper.getLevel().registryAccess();
        var saved = helper.getLevel().getBlockEntity(pos).saveWithFullMetadata(registries);
        var loaded = (ConnectorBlockEntity) BlockEntity.loadStatic(pos, helper.getLevel().getBlockState(pos), saved, registries);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ConnectorMenu reopened = loaded.settings(Direction.NORTH).createMenu(1, player.getInventory(), false);
        expectStack(helper, reopened.getSlot(6).getItem(), Items.EMERALD, 1);
        helper.assertValueEqual(reopened.mode(), ConnectorSettings.Mode.EXCEPT, "saved mode");
        helper.assertValueEqual(reopened.priority(), 1, "saved priority");
        helper.succeed();
    }

    /** Clicking a connector with a cable places it instead of opening the settings. */
    private static void buildingOntoConnector(GameTestHelper helper) {
        BlockPos connector = new BlockPos(4, 2, 4);
        helper.setBlock(connector, ModBlocks.CONNECTOR.get().attachedTo(Direction.SOUTH));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.CABLE.get()));
        BlockPos pos = helper.absolutePos(connector);
        helper.useBlock(connector, player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
        helper.assertBlockPresent(ModBlocks.CABLE.get(), connector.north());
        helper.succeed();
    }

    private static final BlockPos HUB = TERMINAL.east();

    /** A cable next to the terminal with barrels on three sides, joined by clicking each barrel with a connector. */
    private static Player buildHub(GameTestHelper helper) {
        cableLine(helper, 1);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.CONNECTOR.get(), 5));
        for (Direction side : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.EAST}) {
            helper.setBlock(HUB.relative(side), Blocks.BARREL);
            place(helper, player, HUB.relative(side), side.getOpposite(), 0.5);
        }
        return player;
    }

    /** Uses the held item on a face of a block, or on something inside it at the given distance from its middle. */
    private static void place(GameTestHelper helper, Player player, BlockPos clicked, Direction face, double distance) {
        BlockPos pos = helper.absolutePos(clicked);
        player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).relative(face, distance), face, pos, false)));
    }

    private static void connectorsShareACable(GameTestHelper helper) {
        Player player = buildHub(helper);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "connectors left");
        for (Direction side : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.EAST}) {
            helper.assertBlockProperty(HUB, ConnectorBlock.SIDES.get(side), ConnectorSide.CONNECTOR);
        }
        helper.assertBlockProperty(HUB, ConnectorBlock.SIDES.get(Direction.WEST), ConnectorSide.CABLE);
        helper.assertBlockProperty(HUB, ConnectorBlock.SIDES.get(Direction.UP), ConnectorSide.NONE);
        helper.assertBlockProperty(HUB, ConnectorBlock.CABLE, true);
        expect(helper, 3);
        // The same side again: nothing to add, and nothing used up.
        place(helper, player, HUB.north(), Direction.SOUTH, 0.5);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "connectors after a repeat");
        // Cable still goes next to it, not into it.
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.CABLE.get()));
        place(helper, player, HUB, Direction.UP, 0.125);
        helper.assertBlockPresent(ModBlocks.CABLE.get(), HUB.above());
        helper.assertBlockProperty(HUB, ConnectorBlock.SIDES.get(Direction.UP), ConnectorSide.CABLE);
        helper.succeed();
    }

    private static void connectorAddedByClickingCable(GameTestHelper helper) {
        cableLine(helper, 1);
        helper.setBlock(HUB.north(), Blocks.BARREL);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.CONNECTOR.get(), 5));
        // The top of the cable: the only container is to the north, so that is where the connector goes.
        place(helper, player, HUB, Direction.UP, 0.125);
        helper.assertBlockProperty(HUB, ConnectorBlock.SIDES.get(Direction.NORTH), ConnectorSide.CONNECTOR);
        expect(helper, 1);
        // No container is left, so the next one goes on the clicked side.
        place(helper, player, HUB, Direction.UP, 0.125);
        helper.assertBlockProperty(HUB, ConnectorBlock.SIDES.get(Direction.UP), ConnectorSide.CONNECTOR);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 3, "connectors left");
        helper.succeed();
    }

    private static void connectorsHaveOwnFilters(GameTestHelper helper) {
        Player player = buildHub(helper);
        list(connectorMenu(helper, HUB, Direction.NORTH, player), Items.DIAMOND);
        list(connectorMenu(helper, HUB, Direction.SOUTH, player), Items.DIRT);
        connectorMenu(helper, HUB, Direction.EAST, player).clickMenuButton(player, ConnectorMenu.BUTTON_MODE);
        StorageNetwork network = StorageNetwork.scan(helper.getLevel(), helper.absolutePos(TERMINAL));
        network.insert(helper.getLevel(), ItemResource.of(Items.DIAMOND), 7);
        network.insert(helper.getLevel(), ItemResource.of(Items.DIRT), 9);
        helper.assertValueEqual(network.insert(helper.getLevel(), ItemResource.of(Items.STONE), 1), 0, "stone allowed nowhere");
        helper.assertValueEqual(container(helper, HUB.north()).countItem(Items.DIAMOND), 7, "diamonds in the north");
        helper.assertValueEqual(container(helper, HUB.south()).countItem(Items.DIRT), 9, "dirt in the south");
        helper.succeed();
    }

    /** Puts a container next to the hub and joins it with the given connector. Returns the connector's settings screen. */
    private static ConnectorMenu join(GameTestHelper helper, Player player, Direction side, Block container, Item connector) {
        helper.setBlock(HUB.relative(side), container);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(connector));
        place(helper, player, HUB.relative(side), side.getOpposite(), 0.5);
        helper.assertTrue(player.getMainHandItem().isEmpty(), "the connector should be placed");
        return connectorMenu(helper, HUB, side, player);
    }

    /** Storage to the north, and an import connector on a barrel to the south that lists cobblestone. */
    private static void importMovesIntoStorage(GameTestHelper helper) {
        cableLine(helper, 1);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        join(helper, player, Direction.NORTH, Blocks.CHEST, ModBlocks.CONNECTOR.asItem());
        ConnectorMenu menu = join(helper, player, Direction.SOUTH, Blocks.BARREL, ModBlocks.IMPORT_CONNECTOR.get());
        Container source = container(helper, HUB.south());
        source.setItem(0, new ItemStack(Items.DIRT, 5));
        source.setItem(3, new ItemStack(Items.COBBLESTONE, 3));
        list(menu, Items.COBBLESTONE);
        // Import containers are not storage, so the terminal must not show or fill them.
        expect(helper, 1);
        helper.runAfterDelay(12, () -> helper.assertTrue(source.countItem(Items.COBBLESTONE) > 0, "it should be no faster than a hopper"));
        helper.runAfterDelay(38, () -> {
            helper.assertValueEqual(container(helper, HUB.north()).countItem(Items.COBBLESTONE), 3, "imported");
            helper.assertValueEqual(source.countItem(Items.COBBLESTONE), 0, "left behind");
            helper.assertValueEqual(source.countItem(Items.DIRT), 5, "not listed");
            helper.succeed();
        });
    }

    private static void importWaitsForRoom(GameTestHelper helper) {
        cableLine(helper, 1);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        join(helper, player, Direction.NORTH, Blocks.BARREL, ModBlocks.CONNECTOR.asItem());
        Container storage = container(helper, HUB.north());
        for (int slot = 0; slot < storage.getContainerSize(); slot++) {
            storage.setItem(slot, new ItemStack(Items.DIRT, 64));
        }
        join(helper, player, Direction.SOUTH, Blocks.BARREL, ModBlocks.IMPORT_CONNECTOR.get());
        container(helper, HUB.south()).setItem(0, new ItemStack(Items.COBBLESTONE, 10));
        helper.runAfterDelay(30, () -> {
            helper.assertValueEqual(container(helper, HUB.south()).countItem(Items.COBBLESTONE), 10, "waiting");
            helper.assertItemEntityNotPresent(Items.COBBLESTONE);
            helper.succeed();
        });
    }

    private static void exportKeepsStock(GameTestHelper helper) {
        cableLine(helper, 1);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        join(helper, player, Direction.NORTH, Blocks.CHEST, ModBlocks.CONNECTOR.asItem());
        container(helper, HUB.north()).setItem(0, new ItemStack(Items.COAL, 20));
        ConnectorMenu menu = join(helper, player, Direction.SOUTH, Blocks.BARREL, ModBlocks.EXPORT_CONNECTOR.get());
        // Nothing is listed yet, so nothing may move.
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(container(helper, HUB.south()).isEmpty(), "nothing is listed yet");
            menu.getSlot(0).set(new ItemStack(Items.COAL, 2));
        });
        helper.runAfterDelay(39, () -> {
            helper.assertValueEqual(container(helper, HUB.south()).countItem(Items.COAL), 2, "exported");
            helper.assertValueEqual(container(helper, HUB.north()).countItem(Items.COAL), 18, "left in storage");
            helper.succeed();
        });
    }

    /** Ore and fuel go in, ingots come out, all with connectors: a furnace has other slots on each side. */
    private static void furnaceRunsItself(GameTestHelper helper) {
        BlockPos furnace = HUB.south();
        cableLine(helper, 1);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        join(helper, player, Direction.NORTH, Blocks.CHEST, ModBlocks.CONNECTOR.asItem());
        Container storage = container(helper, HUB.north());
        storage.setItem(0, new ItemStack(Items.COAL, 5));
        storage.setItem(1, new ItemStack(Items.RAW_IRON, 5));
        join(helper, player, Direction.SOUTH, Blocks.FURNACE, ModBlocks.EXPORT_CONNECTOR.get()).getSlot(0).set(new ItemStack(Items.COAL, 1));
        helper.setBlock(HUB.above(), ModBlocks.CABLE.get());
        helper.setBlock(furnace.above(), ModBlocks.CABLE.get());
        helper.setBlock(HUB.above().south(), ModBlocks.CABLE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.EXPORT_CONNECTOR.get()));
        place(helper, player, furnace, Direction.UP, 0.5);
        connectorMenu(helper, furnace.above(), Direction.DOWN, player).getSlot(0).set(new ItemStack(Items.RAW_IRON, 1));
        helper.runAfterDelay(35, () -> {
            var blockEntity = (Container) helper.getLevel().getBlockEntity(helper.absolutePos(furnace));
            expectStack(helper, blockEntity.getItem(0), Items.RAW_IRON, 1);
            helper.assertTrue(storage.countItem(Items.COAL) < 5, "fuel should arrive through the side");
            helper.assertValueEqual(helper.getLevel().getBlockState(helper.absolutePos(furnace)).getValue(FurnaceBlock.LIT), true, "furnace lit");
            helper.succeed();
        });
    }

    /** Like a hopper, an import connector below a furnace takes what is finished and leaves the rest. */
    private static void importFromBelowFurnace(GameTestHelper helper) {
        cableLine(helper, 1);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        join(helper, player, Direction.NORTH, Blocks.CHEST, ModBlocks.CONNECTOR.asItem());
        join(helper, player, Direction.UP, Blocks.FURNACE, ModBlocks.IMPORT_CONNECTOR.get());
        var furnace = (Container) helper.getLevel().getBlockEntity(helper.absolutePos(HUB.above()));
        furnace.setItem(1, new ItemStack(Items.COAL, 4));
        furnace.setItem(2, new ItemStack(Items.IRON_INGOT, 3));
        helper.runAfterDelay(38, () -> {
            helper.assertValueEqual(container(helper, HUB.north()).countItem(Items.IRON_INGOT), 3, "ingots imported");
            expectStack(helper, furnace.getItem(1), Items.COAL, 4);
            helper.succeed();
        });
    }

    private static void exportAmounts(GameTestHelper helper) {
        cableLine(helper, 1);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ConnectorMenu menu = join(helper, player, Direction.SOUTH, Blocks.BARREL, ModBlocks.EXPORT_CONNECTOR.get());
        int rightClick = 1;
        menu.setCarried(new ItemStack(Items.COAL, 20));
        menu.clicked(0, LEFT_CLICK, ContainerInput.PICKUP, player);
        expectStack(helper, menu.getSlot(0).getItem(), Items.COAL, 20);
        menu.clicked(0, rightClick, ContainerInput.PICKUP, player);
        expectStack(helper, menu.getSlot(0).getItem(), Items.COAL, 21);
        menu.clicked(1, rightClick, ContainerInput.PICKUP, player);
        expectStack(helper, menu.getSlot(1).getItem(), Items.COAL, 1);
        expectStack(helper, menu.getCarried(), Items.COAL, 20);
        menu.setCarried(ItemStack.EMPTY);
        menu.clicked(0, rightClick, ContainerInput.PICKUP, player);
        expectStack(helper, menu.getSlot(0).getItem(), Items.COAL, 20);
        menu.clicked(1, rightClick, ContainerInput.PICKUP, player);
        helper.assertTrue(menu.getSlot(1).getItem().isEmpty(), "one less than one is none");
        helper.assertTrue(menu.getCarried().isEmpty(), "copies must not be picked up");
        helper.assertFalse(menu.clickMenuButton(player, ConnectorMenu.BUTTON_MODE), "export connectors have no modes");
        helper.succeed();
    }

    /** Types must survive saving, reach players, and decide what drops. */
    private static void connectorTypesAreKept(GameTestHelper helper) {
        cableLine(helper, 1);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        join(helper, player, Direction.NORTH, Blocks.BARREL, ModBlocks.CONNECTOR.asItem());
        join(helper, player, Direction.SOUTH, Blocks.BARREL, ModBlocks.IMPORT_CONNECTOR.get());
        join(helper, player, Direction.EAST, Blocks.BARREL, ModBlocks.EXPORT_CONNECTOR.get());
        BlockPos pos = helper.absolutePos(HUB);
        var level = helper.getLevel();
        var entity = level.getBlockEntity(pos);
        for (CompoundTag tag : new CompoundTag[] {entity.saveWithFullMetadata(level.registryAccess()), entity.getUpdateTag(level.registryAccess())}) {
            tag.putString("id", "vanillanetwork:connector");
            var loaded = (ConnectorBlockEntity) BlockEntity.loadStatic(pos, level.getBlockState(pos), tag, level.registryAccess());
            helper.assertValueEqual(loaded.type(Direction.NORTH), ConnectorType.STORAGE, "north");
            helper.assertValueEqual(loaded.type(Direction.SOUTH), ConnectorType.IMPORT, "south");
            helper.assertValueEqual(loaded.type(Direction.EAST), ConnectorType.EXPORT, "east");
        }
        breakSide(helper, player, Direction.SOUTH);
        helper.assertItemEntityCountIs(ModBlocks.IMPORT_CONNECTOR.get(), HUB, 2.0, 1);
        level.destroyBlock(pos, true);
        helper.assertItemEntityCountIs(ModBlocks.IMPORT_CONNECTOR.get(), HUB, 2.0, 1);
        helper.assertItemEntityCountIs(ModBlocks.EXPORT_CONNECTOR.get(), HUB, 2.0, 1);
        helper.assertItemEntityCountIs(ModBlocks.CONNECTOR.asItem(), HUB, 2.0, 1);
        helper.assertItemEntityCountIs(ModBlocks.CABLE.asItem(), HUB, 2.0, 1);
        helper.succeed();
    }

    /** Makes the player look at a side of the hub from above and break what is there. */
    private static final BlockPos CRAFTER = HUB.south();
    private static final BlockPos OUTPUT = CRAFTER.south();

    /** Storage with planks to the north, and to the south a Crafter that makes sticks into a barrel. */
    private static ConnectorMenu buildCrafter(GameTestHelper helper, Player player, int planks) {
        cableLine(helper, 1);
        join(helper, player, Direction.NORTH, Blocks.CHEST, ModBlocks.CONNECTOR.asItem());
        container(helper, HUB.north()).setItem(0, new ItemStack(Items.OAK_PLANKS, planks));
        helper.setBlock(OUTPUT, Blocks.BARREL);
        helper.setBlock(CRAFTER, Blocks.CRAFTER.defaultBlockState().setValue(BlockStateProperties.ORIENTATION, FrontAndTop.SOUTH_UP));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.CRAFTER_CONNECTOR.get()));
        place(helper, player, CRAFTER, Direction.NORTH, 0.5);
        ConnectorMenu menu = connectorMenu(helper, HUB, Direction.SOUTH, player);
        menu.getSlot(1).set(new ItemStack(Items.OAK_PLANKS));
        menu.getSlot(4).set(new ItemStack(Items.OAK_PLANKS));
        return menu;
    }

    /** Clicks the connector on the Crafter with an upgrade in hand. */
    private static void upgrade(GameTestHelper helper, Player player) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.REDSTONE_UPGRADE.get()));
        BlockPos pos = helper.absolutePos(HUB);
        Vec3 panel = Vec3.atCenterOf(pos).relative(Direction.SOUTH, 0.44).add(0.0, 0.3, 0.0);
        helper.getLevel().getBlockState(pos).useItemOn(player.getMainHandItem(), helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(panel, Direction.UP, pos, false));
    }

    private static Container crafter(GameTestHelper helper) {
        return (Container) helper.getLevel().getBlockEntity(helper.absolutePos(CRAFTER));
    }

    /** One set is loaded, one pulse crafts it, and the next set follows. */
    private static void crafterWaitsForRedstone(GameTestHelper helper) {
        ConnectorMenu menu = buildCrafter(helper, helper.makeMockPlayer(GameType.SURVIVAL), 10);
        // Turned off by a player for an earlier recipe.
        ((CrafterBlockEntity) crafter(helper)).setSlotState(4, false);
        helper.runAfterDelay(30, () -> {
            expectStack(helper, crafter(helper).getItem(1), Items.OAK_PLANKS, 1);
            expectStack(helper, crafter(helper).getItem(4), Items.OAK_PLANKS, 1);
            helper.assertValueEqual(crafter(helper).countItem(Items.OAK_PLANKS), 2, "loaded");
            helper.assertTrue(container(helper, OUTPUT).isEmpty(), "nothing should be crafted without a pulse");
            helper.assertValueEqual(menu.status(), CrafterStatus.NEEDS_REDSTONE, "status");
            helper.setBlock(CRAFTER.above(), Blocks.REDSTONE_BLOCK);
        });
        helper.runAfterDelay(70, () -> {
            helper.assertValueEqual(container(helper, OUTPUT).countItem(Items.STICK), 4, "one pulse crafts once");
            helper.assertValueEqual(crafter(helper).countItem(Items.OAK_PLANKS), 2, "loaded again");
            helper.assertValueEqual(container(helper, HUB.north()).countItem(Items.OAK_PLANKS), 6, "left in storage");
            helper.succeed();
        });
    }

    /** The upgrade sends a pulse for each set it loads, and none when there is nothing to craft. */
    private static void crafterPulsesOncePerSet(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ConnectorMenu menu = buildCrafter(helper, player, 5);
        // Added only after the first set was loaded, which must not get stuck.
        helper.runAfterDelay(25, () -> upgrade(helper, player));
        helper.runAfterDelay(80, () -> {
            helper.assertValueEqual(container(helper, OUTPUT).countItem(Items.STICK), 8, "two sets");
            helper.assertTrue(crafter(helper).isEmpty(), "half a set must not be loaded");
            helper.assertValueEqual(container(helper, HUB.north()).countItem(Items.OAK_PLANKS), 1, "left in storage");
            helper.assertValueEqual(menu.status(), CrafterStatus.MISSING_ITEMS, "status");
            helper.assertFalse(helper.getLevel().getBlockTicks().hasScheduledTick(helper.absolutePos(CRAFTER), Blocks.CRAFTER), "no pulse without a set");
            helper.succeed();
        });
    }

    private static void crafterStopsAtStock(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ConnectorMenu menu = buildCrafter(helper, player, 20);
        upgrade(helper, player);
        // 3 in storage and 4 in the output make 7, so 6 takes one craft.
        container(helper, HUB.north()).setItem(5, new ItemStack(Items.STICK, 3));
        menu.clickMenuButton(player, ConnectorMenu.BUTTON_LOWER_MORE);
        for (int i = 0; i < 6; i++) {
            menu.clickMenuButton(player, ConnectorMenu.BUTTON_RAISE);
        }
        helper.assertValueEqual(menu.stock(), 6, "amount to keep");
        helper.runAfterDelay(75, () -> {
            helper.assertValueEqual(container(helper, OUTPUT).countItem(Items.STICK), 4, "crafted");
            helper.assertTrue(crafter(helper).isEmpty(), "nothing should be loaded with enough in stock");
            helper.assertValueEqual(menu.status(), CrafterStatus.IN_STOCK, "status");
            helper.succeed();
        });
    }

    /** Also checks that only exact matches are used. */
    private static void crafterNeedsAllIngredients(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ConnectorMenu menu = buildCrafter(helper, player, 1);
        ItemStack named = new ItemStack(Items.OAK_PLANKS);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Keepsake"));
        container(helper, HUB.north()).setItem(1, named);
        upgrade(helper, player);
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(crafter(helper).isEmpty(), "all or nothing");
            helper.assertValueEqual(container(helper, HUB.north()).countItem(Items.OAK_PLANKS), 2, "left in storage");
            helper.assertValueEqual(menu.status(), CrafterStatus.MISSING_ITEMS, "status");
            helper.succeed();
        });
    }

    private static void crafterNeedsRoom(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ConnectorMenu menu = buildCrafter(helper, player, 10);
        upgrade(helper, player);
        helper.setBlock(OUTPUT, Blocks.AIR);
        helper.runAfterDelay(30, () -> {
            helper.assertValueEqual(menu.status(), CrafterStatus.NO_OUTPUT, "status without a container");
            helper.assertTrue(crafter(helper).isEmpty(), "nothing should be loaded without a container");
            helper.setBlock(OUTPUT, Blocks.BARREL);
            Container output = container(helper, OUTPUT);
            for (int slot = 0; slot < output.getContainerSize(); slot++) {
                output.setItem(slot, new ItemStack(Items.DIRT, 64));
            }
            // Room for 3 of the 4 sticks.
            output.setItem(0, new ItemStack(Items.STICK, 61));
            for (int i = 0; i < 10; i++) {
                menu.clickMenuButton(player, ConnectorMenu.BUTTON_RAISE_MORE);
            }
        });
        helper.runAfterDelay(75, () -> {
            helper.assertValueEqual(menu.status(), CrafterStatus.OUTPUT_FULL, "status with a full container");
            helper.assertTrue(crafter(helper).isEmpty(), "nothing should be loaded without room");
            helper.assertItemEntityNotPresent(Items.STICK);
            helper.succeed();
        });
    }

    private static void crafterLeavesOtherItemsAlone(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ConnectorMenu menu = buildCrafter(helper, player, 10);
        crafter(helper).setItem(0, new ItemStack(Items.OAK_LOG));
        upgrade(helper, player);
        helper.runAfterDelay(45, () -> {
            helper.assertValueEqual(menu.status(), CrafterStatus.IN_USE, "status");
            expectStack(helper, crafter(helper).getItem(0), Items.OAK_LOG, 1);
            helper.assertTrue(container(helper, OUTPUT).isEmpty(), "someone else's items must not be crafted");
            helper.succeed();
        });
    }

    /** With an import connector on the output, results end up in storage. */
    private static void crafterLoop(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ConnectorMenu menu = buildCrafter(helper, player, 20);
        upgrade(helper, player);
        for (BlockPos pos : List.of(HUB.east(), CRAFTER.east(), OUTPUT.east())) {
            helper.setBlock(pos, ModBlocks.CABLE.get());
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.IMPORT_CONNECTOR.get()));
        place(helper, player, OUTPUT, Direction.EAST, 0.5);
        menu.clickMenuButton(player, ConnectorMenu.BUTTON_LOWER_MORE);
        for (int i = 0; i < 5; i++) {
            menu.clickMenuButton(player, ConnectorMenu.BUTTON_RAISE);
        }
        helper.succeedWhen(() -> {
            helper.assertValueEqual(container(helper, HUB.north()).countItem(Items.STICK), 8, "sticks in storage");
            helper.assertTrue(container(helper, OUTPUT).isEmpty(), "output should be emptied");
            helper.assertValueEqual(container(helper, HUB.north()).countItem(Items.OAK_PLANKS), 16, "planks left");
            helper.assertValueEqual(menu.status(), CrafterStatus.IN_STOCK, "status");
        });
    }

    /** At the pace of a hopper, with an import connector that keeps up although each craft makes 4 items. */
    private static void crafterIsFast(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ConnectorMenu menu = buildCrafter(helper, player, 64);
        upgrade(helper, player);
        helper.setBlock(HUB.east(), ModBlocks.CABLE.get());
        helper.setBlock(CRAFTER.east(), ModBlocks.CABLE.get());
        helper.setBlock(OUTPUT.east(), ModBlocks.CABLE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.IMPORT_CONNECTOR.get()));
        place(helper, player, OUTPUT, Direction.EAST, 0.5);
        for (int i = 0; i < 10; i++) {
            menu.clickMenuButton(player, ConnectorMenu.BUTTON_RAISE_MORE);
        }
        helper.runAfterDelay(95, () -> {
            int stored = container(helper, HUB.north()).countItem(Items.STICK);
            int waiting = container(helper, OUTPUT).countItem(Items.STICK);
            helper.assertTrue(stored + waiting >= 36, "9 crafts in 95 ticks, but only made " + (stored + waiting));
            helper.assertTrue(stored + waiting <= 48, "not faster than a hopper, but made " + (stored + waiting));
            helper.assertTrue(waiting <= 8, "import should keep up, but left " + waiting);
            helper.succeed();
        });
    }

    /** Taking many results at once must not lose any when only some fit. */
    private static void importTakesWhatFits(GameTestHelper helper) {
        cableLine(helper, 1);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        join(helper, player, Direction.NORTH, Blocks.BARREL, ModBlocks.CONNECTOR.asItem());
        Container storage = container(helper, HUB.north());
        for (int slot = 0; slot < storage.getContainerSize(); slot++) {
            storage.setItem(slot, new ItemStack(Items.DIRT, 64));
        }
        storage.setItem(3, new ItemStack(Items.STICK, 54));
        join(helper, player, Direction.SOUTH, Blocks.BARREL, ModBlocks.IMPORT_CONNECTOR.get());
        helper.setBlock(HUB.south(2), Blocks.CRAFTER.defaultBlockState().setValue(BlockStateProperties.ORIENTATION, FrontAndTop.NORTH_UP));
        container(helper, HUB.south()).setItem(0, new ItemStack(Items.STICK, 40));
        helper.runAfterDelay(45, () -> {
            helper.assertValueEqual(storage.countItem(Items.STICK), 64, "stored");
            helper.assertValueEqual(container(helper, HUB.south()).countItem(Items.STICK), 30, "left waiting");
            helper.succeed();
        });
    }

    private static void sharedContentsCountOnce(GameTestHelper helper) {
        cableLine(helper, 1);
        for (Direction side : new Direction[] {Direction.NORTH, Direction.SOUTH}) {
            helper.setBlock(HUB.relative(side), Blocks.BARREL);
            container(helper, HUB.relative(side)).setItem(0, new ItemStack(Items.COAL, 10));
            container(helper, HUB.relative(side)).setItem(1, new ItemStack(Items.STICK, 3));
        }
        var north = new StorageNetwork.Container(helper.absolutePos(HUB.north()), Direction.SOUTH, helper.absolutePos(HUB));
        var northAgain = new StorageNetwork.Container(helper.absolutePos(HUB.north()), Direction.UP, helper.absolutePos(HUB));
        var south = new StorageNetwork.Container(helper.absolutePos(HUB.south()), Direction.NORTH, helper.absolutePos(HUB));
        StorageNetwork network = new StorageNetwork(List.of(north, northAgain, south));
        // Two barrels with equal contents are still two barrels.
        ItemResource coal = ItemResource.of(Items.COAL);
        helper.assertValueEqual(Set.copyOf(network.countItems(helper.getLevel())),
                Set.of(new StoredItem(coal, 20), new StoredItem(ItemResource.of(Items.STICK), 6)), "counted");
        var output = helper.getLevel().getCapability(Capabilities.Item.BLOCK, south.pos(), Direction.UP);
        helper.assertValueEqual(network.count(helper.getLevel(), coal, output), 20L, "an output that is also storage");
        helper.assertValueEqual(container(helper, HUB.north()).countItem(Items.COAL), 10, "counting must not take anything");
        helper.succeed();
    }

    private static Block sophisticated(String name) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("sophisticatedstorage", name));
    }

    /** Both of these only check something with Sophisticated Storage and Core in run/<version>/gametest/mods. */
    private static void sophisticatedControllerCountsOnce(GameTestHelper helper) {
        if (!ModList.get().isLoaded("sophisticatedstorage")) {
            helper.succeed();
            return;
        }
        cableLine(helper, 1);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        // A chest with a connector, which also touches a controller with a connector, as well as a chest without one.
        BlockPos chest = HUB.south();
        BlockPos controller = chest.east();
        helper.setBlock(HUB.east(), ModBlocks.CABLE.get());
        helper.setBlock(chest, sophisticated("diamond_chest"));
        helper.setBlock(controller.east(), sophisticated("diamond_chest"));
        helper.setBlock(controller.south(), Blocks.STONE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(sophisticated("controller")));
        place(helper, player, controller.south(), Direction.NORTH, 0.5);
        helper.assertBlockPresent(sophisticated("controller"), controller);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.CONNECTOR.get(), 2));
        place(helper, player, chest, Direction.NORTH, 0.5);
        place(helper, player, controller, Direction.NORTH, 0.5);
        expect(helper, 2);
        ItemResource coal = ItemResource.of(Items.COAL);
        helper.runAfterDelay(5, () -> {
            insertInto(helper, chest, coal, 40);
            insertInto(helper, controller.east(), coal, 7);
        });
        helper.runAfterDelay(10, () -> {
            var viaController = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(controller), Direction.NORTH);
            long shown = 0;
            for (int slot = 0; slot < viaController.size(); slot++) {
                shown += viaController.getResource(slot).equals(coal) ? viaController.getAmountAsLong(slot) : 0;
            }
            helper.assertValueEqual(shown, 47L, "the controller should show both chests");
            helper.assertValueEqual(stored(helper, coal), 47L, "counted");
            // Again, since counting must not have changed anything.
            helper.assertValueEqual(stored(helper, coal), 47L, "counted again");
            StorageNetwork network = StorageNetwork.scan(helper.getLevel(), helper.absolutePos(HUB));
            helper.assertValueEqual(network.extract(helper.getLevel(), coal, 100), 47, "taken out");
            helper.assertValueEqual(stored(helper, coal), 0L, "left");
            helper.succeed();
        });
    }

    private static void sophisticatedDoubleChestCountsOnce(GameTestHelper helper) {
        if (!ModList.get().isLoaded("sophisticatedstorage")) {
            helper.succeed();
            return;
        }
        cableLine(helper, 2);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos left = HUB.south();
        BlockPos right = left.east();
        helper.setBlock(HUB.east(), ModBlocks.CABLE.get());
        helper.setBlock(left.south(), Blocks.STONE);
        helper.setBlock(right.south(), Blocks.STONE);
        // Chests face the player, so look south to have their fronts to the north.
        player.setYRot(0.0F);
        for (BlockPos pos : new BlockPos[] {left, right}) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(sophisticated("diamond_chest")));
            place(helper, player, pos.south(), Direction.NORTH, 0.5);
        }
        var type = helper.getLevel().getBlockState(helper.absolutePos(left)).getValue(ChestBlock.TYPE);
        helper.assertTrue(type != ChestType.SINGLE, "the chests should join");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.CONNECTOR.get(), 2));
        place(helper, player, left, Direction.NORTH, 0.5);
        place(helper, player, right, Direction.NORTH, 0.5);
        expect(helper, 2);
        insertInto(helper, left, ItemResource.of(Items.COAL), 40);
        helper.assertValueEqual(stored(helper, ItemResource.of(Items.COAL)), 40L, "counted");
        helper.succeed();
    }

    private static void insertInto(GameTestHelper helper, BlockPos pos, ItemResource item, int amount) {
        var handler = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(pos), Direction.NORTH);
        try (Transaction transaction = Transaction.openRoot()) {
            helper.assertValueEqual(handler.insert(item, amount, transaction), amount, "inserted");
            transaction.commit();
        }
    }

    private static final BlockPos MACHINE = HUB.south();

    /** Storage to the north, and a machine with a crafter connector on its top. */
    private static ConnectorMenu buildMachine(GameTestHelper helper, Player player, Block machine) {
        cableLine(helper, 1);
        join(helper, player, Direction.NORTH, Blocks.CHEST, ModBlocks.CONNECTOR.asItem());
        helper.setBlock(MACHINE, machine);
        helper.setBlock(HUB.above(), ModBlocks.CABLE.get());
        helper.setBlock(MACHINE.above(), ModBlocks.CABLE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.CRAFTER_CONNECTOR.get()));
        place(helper, player, MACHINE, Direction.UP, 0.5);
        return connectorMenu(helper, MACHINE.above(), Direction.DOWN, player);
    }

    private static Container machine(GameTestHelper helper) {
        return (Container) helper.getLevel().getBlockEntity(helper.absolutePos(MACHINE));
    }

    private static void setProcess(ConnectorMenu menu, Item result, int keep, ItemStack... ingredients) {
        menu.setProcess(Arrays.stream(ingredients).map(stack -> List.of(ItemResource.of(stack))).toList(),
                Arrays.stream(ingredients).map(ItemStack::getCount).toList(), new ItemStack(result));
        int change = keep - menu.stock();
        for (int i = 0; i < Math.abs(change); i++) {
            menu.clickMenuButton(null, change < 0 ? ConnectorMenu.BUTTON_LOWER : ConnectorMenu.BUTTON_RAISE);
        }
    }

    /** A real blast furnace, which takes 100 ticks, with its result imported from the side. */
    private static void processSmeltsUpToStock(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ConnectorMenu menu = buildMachine(helper, player, Blocks.BLAST_FURNACE);
        Container storage = container(helper, HUB.north());
        storage.setItem(0, new ItemStack(Items.RAW_IRON, 10));
        machine(helper).setItem(1, new ItemStack(Items.COAL, 2));
        setProcess(menu, Items.IRON_INGOT, 1, new ItemStack(Items.RAW_IRON));
        helper.runAfterDelay(160, () -> {
            helper.assertValueEqual(machine(helper).getItem(2).getCount(), 1, "ingots waiting in the furnace");
            helper.assertTrue(machine(helper).getItem(0).isEmpty(), "nothing more should be sent");
            helper.assertValueEqual(storage.countItem(Items.RAW_IRON), 9, "raw iron left");
            helper.assertValueEqual(menu.status(), CrafterStatus.IN_STOCK, "status");
            helper.succeed();
        });
    }

    /** One waits while another is smelted, and everything on its way counts towards the amount to keep. */
    private static void processKeepsMachineBusy(GameTestHelper helper) {
        ConnectorMenu menu = buildMachine(helper, helper.makeMockPlayer(GameType.SURVIVAL), Blocks.FURNACE);
        Container storage = container(helper, HUB.north());
        storage.setItem(0, new ItemStack(Items.RAW_IRON, 10));
        storage.setItem(1, new ItemStack(Items.IRON_INGOT, 4));
        setProcess(menu, Items.IRON_INGOT, 16, new ItemStack(Items.RAW_IRON));
        helper.runAfterDelay(45, () -> {
            expectStack(helper, machine(helper).getItem(0), Items.RAW_IRON, 2);
            helper.assertValueEqual(menu.status(), CrafterStatus.PROCESSING, "status");
            // 4 in storage, 1 finished and 1 waiting make 6.
            machine(helper).setItem(0, new ItemStack(Items.RAW_IRON));
            machine(helper).setItem(2, new ItemStack(Items.IRON_INGOT));
            setProcess(menu, Items.IRON_INGOT, 6, new ItemStack(Items.RAW_IRON));
        });
        helper.runAfterDelay(90, () -> {
            expectStack(helper, machine(helper).getItem(0), Items.RAW_IRON, 1);
            helper.assertValueEqual(storage.countItem(Items.RAW_IRON), 8, "raw iron left");
            helper.succeed();
        });
    }

    /** Logs burn and make charcoal, so the ones used as fuel must not count as waiting. */
    private static void processIgnoresFuel(GameTestHelper helper) {
        ConnectorMenu menu = buildMachine(helper, helper.makeMockPlayer(GameType.SURVIVAL), Blocks.FURNACE);
        container(helper, HUB.north()).setItem(0, new ItemStack(Items.OAK_LOG, 10));
        machine(helper).setItem(1, new ItemStack(Items.OAK_LOG, 5));
        setProcess(menu, Items.CHARCOAL, 16, new ItemStack(Items.OAK_LOG));
        helper.runAfterDelay(45, () -> {
            expectStack(helper, machine(helper).getItem(0), Items.OAK_LOG, 2);
            helper.succeed();
        });
    }

    private static void processSendsFullSets(GameTestHelper helper) {
        ConnectorMenu menu = buildMachine(helper, helper.makeMockPlayer(GameType.SURVIVAL), Blocks.BARREL);
        Container storage = container(helper, HUB.north());
        storage.setItem(0, new ItemStack(Items.SAND, 8));
        ItemStack named = new ItemStack(Items.GRAVEL, 5);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Keepsake"));
        storage.setItem(1, named);
        setProcess(menu, Items.BRICK, 16, new ItemStack(Items.SAND, 3), new ItemStack(Items.GRAVEL));
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(machine(helper).isEmpty(), "sand must not be sent without plain gravel");
            helper.assertValueEqual(storage.countItem(Items.SAND), 8, "sand left");
            helper.assertValueEqual(menu.status(), CrafterStatus.MISSING_ITEMS, "status");
            storage.setItem(2, new ItemStack(Items.GRAVEL, 5));
        });
        helper.runAfterDelay(100, () -> {
            helper.assertValueEqual(machine(helper).countItem(Items.SAND), 6, "two sets of sand");
            helper.assertValueEqual(machine(helper).countItem(Items.GRAVEL), 2, "two sets of gravel");
            helper.succeed();
        });
    }

    private static void processReportsProblems(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        buildMachine(helper, player, Blocks.FURNACE);
        container(helper, HUB.north()).setItem(0, new ItemStack(Items.RAW_IRON, 10));
        // The side of a furnace only takes fuel.
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.CRAFTER_CONNECTOR.get()));
        place(helper, player, MACHINE, Direction.NORTH, 0.5);
        ConnectorMenu side = connectorMenu(helper, HUB, Direction.SOUTH, player);
        helper.runAfterDelay(25, () -> {
            helper.assertValueEqual(side.status(), CrafterStatus.NO_RECIPE, "status without a recipe");
            setProcess(side, Items.IRON_INGOT, 16, new ItemStack(Items.RAW_IRON));
        });
        helper.runAfterDelay(50, () -> {
            helper.assertValueEqual(side.status(), CrafterStatus.DOES_NOT_FIT, "status on the side");
            helper.assertValueEqual(container(helper, HUB.north()).countItem(Items.RAW_IRON), 10, "raw iron left");
            upgrade(helper, player);
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "a furnace has no use for the upgrade");
            helper.setBlock(MACHINE, Blocks.STONE);
        });
        helper.runAfterDelay(75, () -> {
            helper.assertValueEqual(side.status(), CrafterStatus.NO_MACHINE, "status on stone");
            helper.succeed();
        });
    }

    private static void processSettings(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ConnectorMenu menu = buildMachine(helper, player, Blocks.FURNACE);
        helper.assertTrue(menu.isProcessing(), "a furnace is for processing");
        int rightClick = 1;
        int resultSlot = menu.slots.size() - 1;
        menu.setCarried(new ItemStack(Items.RAW_IRON, 20));
        menu.clicked(0, LEFT_CLICK, ContainerInput.PICKUP, player);
        menu.clicked(0, rightClick, ContainerInput.PICKUP, player);
        expectStack(helper, menu.getSlot(0).getItem(), Items.RAW_IRON, 2);
        expectStack(helper, menu.getCarried(), Items.RAW_IRON, 20);
        menu.setCarried(new ItemStack(Items.IRON_INGOT, 5));
        menu.clicked(resultSlot, LEFT_CLICK, ContainerInput.PICKUP, player);
        menu.broadcastChanges();
        expectStack(helper, menu.result(), Items.IRON_INGOT, 1);
        // Copies must never become real items.
        menu.setCarried(ItemStack.EMPTY);
        for (ContainerInput input : ContainerInput.values()) {
            if (input != ContainerInput.PICKUP && input != ContainerInput.QUICK_MOVE) {
                menu.clicked(resultSlot, LEFT_CLICK, input, player);
            }
        }
        menu.quickMoveStack(player, resultSlot);
        helper.assertTrue(menu.getCarried().isEmpty() && player.getInventory().countItem(Items.IRON_INGOT) == 0, "the result must not be taken");

        BlockPos pos = helper.absolutePos(MACHINE.above());
        var level = helper.getLevel();
        var loaded = (ConnectorBlockEntity) BlockEntity.loadStatic(pos, level.getBlockState(pos),
                level.getBlockEntity(pos).saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        expectStack(helper, loaded.settings(Direction.DOWN).recipe().getFirst(), Items.RAW_IRON, 2);
        expectStack(helper, loaded.settings(Direction.DOWN).result().getItem(0), Items.IRON_INGOT, 1);
        menu.clicked(resultSlot, LEFT_CLICK, ContainerInput.PICKUP, player);
        helper.assertTrue(menu.result().isEmpty(), "an empty cursor should clear the result");
        helper.succeed();
    }

    private static InteractionResult useOn(GameTestHelper helper, Player player, Item item, BlockPos relative, Direction face) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item, 2));
        BlockPos pos = helper.absolutePos(relative);
        return helper.getLevel().getBlockState(pos).useItemOn(player.getMainHandItem(), helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false));
    }

    private static FacadeBlockEntity facade(GameTestHelper helper, BlockPos pos) {
        return (FacadeBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
    }

    /** Works like any other cable, both next to cables and next to connectors. */
    private static void facadeLinks(GameTestHelper helper) {
        cableLine(helper, 4);
        attach(helper, new BlockPos(5, 1, 4), Direction.NORTH, Blocks.CHEST);
        expect(helper, 1);
        helper.setBlock(new BlockPos(3, 1, 4), Blocks.STONE);
        expect(helper, 0);
        helper.setBlock(new BlockPos(3, 1, 4), ModBlocks.FACADE_CABLE.get());
        expect(helper, 1);
        helper.assertBlockProperty(new BlockPos(2, 1, 4), CableBlock.EAST, true);
        helper.setBlock(new BlockPos(5, 1, 4), ModBlocks.FACADE_CABLE.get());
        expect(helper, 1);
        useOn(helper, helper.makeMockPlayer(GameType.SURVIVAL), Items.STONE, new BlockPos(3, 1, 4), Direction.UP);
        expect(helper, 1);
        helper.succeed();
    }

    private static void facadeCopiesLooks(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.setBlock(HUB, ModBlocks.FACADE_CABLE.get());
        // Blocks with gaps, blocks that need more than a model, and other parts of the network.
        for (Item item : new Item[] {Items.GLASS, Items.OAK_LEAVES, Items.OAK_SLAB, Items.CHEST, Items.STICK, ModBlocks.TERMINAL.asItem()}) {
            helper.assertFalse(useOn(helper, player, item, HUB, Direction.NORTH).consumesAction(), item + " should not be accepted");
            helper.assertTrue(facade(helper, HUB).look() == null, item + " should not give a look");
        }
        helper.assertTrue(useOn(helper, player, Items.OAK_LOG, HUB, Direction.NORTH).consumesAction(), "a log should be accepted");
        helper.assertValueEqual(facade(helper, HUB).look(), Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z), "look");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "the block should not be used up");
        // With a look, blocks can be built against it.
        helper.assertFalse(useOn(helper, player, Items.STONE, HUB, Direction.NORTH).consumesAction(), "stone should be placed instead");
        helper.assertTrue(facade(helper, HUB).look().is(Blocks.OAK_LOG), "the look should stay");

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        BlockPos pos = helper.absolutePos(HUB);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
        helper.getLevel().getBlockState(pos).useWithoutItem(helper.getLevel(), player, hit);
        helper.assertTrue(facade(helper, HUB).look() != null, "only sneaking should remove the look");
        player.setShiftKeyDown(true);
        helper.getLevel().getBlockState(pos).useWithoutItem(helper.getLevel(), player, hit);
        helper.assertTrue(facade(helper, HUB).look() == null, "sneaking should remove the look");
        helper.succeed();
    }

    private static void facadeLookIsKept(GameTestHelper helper) {
        helper.setBlock(HUB, ModBlocks.FACADE_CABLE.get());
        useOn(helper, helper.makeMockPlayer(GameType.SURVIVAL), Items.GRASS_BLOCK, HUB, Direction.UP);
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(HUB);
        CompoundTag saved = facade(helper, HUB).saveWithFullMetadata(level.registryAccess());
        CompoundTag update = facade(helper, HUB).getUpdateTag(level.registryAccess());
        update.putString("id", "vanillanetwork:facade_cable");
        for (CompoundTag tag : new CompoundTag[] {saved, update}) {
            var loaded = (FacadeBlockEntity) BlockEntity.loadStatic(pos, level.getBlockState(pos), tag, level.registryAccess());
            helper.assertValueEqual(loaded.look(), Blocks.GRASS_BLOCK.defaultBlockState(), "look");
        }
        helper.succeed();
    }

    private static void facadeReplacesCable(GameTestHelper helper) {
        cableLine(helper, 4);
        attach(helper, new BlockPos(5, 1, 4), Direction.NORTH, Blocks.CHEST);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos middle = new BlockPos(3, 1, 4);
        useOn(helper, player, ModBlocks.FACADE_CABLE.asItem(), middle, Direction.UP);
        helper.assertBlockPresent(ModBlocks.FACADE_CABLE.get(), middle);
        helper.assertValueEqual(player.getInventory().countItem(ModBlocks.FACADE_CABLE.asItem()), 1, "facade cables left");
        helper.assertValueEqual(player.getInventory().countItem(ModBlocks.CABLE.asItem()), 1, "cables returned");
        helper.assertItemEntityNotPresent(ModBlocks.CABLE.asItem());
        expect(helper, 1);
        helper.succeed();
    }

    private static void crafterSettings(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ConnectorMenu menu = buildCrafter(helper, player, 10);
        menu.broadcastChanges();
        expectStack(helper, menu.result(), Items.STICK, 4);
        // The result is only shown, never handed out.
        int resultSlot = menu.slots.size() - 1;
        for (ContainerInput input : ContainerInput.values()) {
            menu.clicked(resultSlot, LEFT_CLICK, input, player);
        }
        menu.quickMoveStack(player, resultSlot);
        helper.assertTrue(menu.getCarried().isEmpty() && player.getInventory().countItem(Items.STICK) == 0, "the result must not be taken");
        helper.assertFalse(menu.clickMenuButton(player, ConnectorMenu.BUTTON_MODE), "crafter connectors have no modes");
        for (int i = 0; i < 3; i++) {
            menu.clickMenuButton(player, ConnectorMenu.BUTTON_LOWER_MORE);
        }
        helper.assertValueEqual(menu.stock(), 0, "lowest amount");

        // JEI's + button: takes the wood there is most of, and leaves the other slots empty.
        List<ItemResource> planks = List.of(ItemResource.of(Items.BIRCH_PLANKS), ItemResource.of(Items.OAK_PLANKS));
        menu.setRecipe(List.of(planks, planks, List.of(), planks, planks));
        for (int slot : new int[] {0, 1, 3, 4}) {
            expectStack(helper, menu.getSlot(slot).getItem(), Items.OAK_PLANKS, 1);
        }
        helper.assertTrue(menu.getSlot(2).getItem().isEmpty() && menu.getSlot(8).getItem().isEmpty(), "other slots");
        expectStack(helper, menu.result(), Items.CRAFTING_TABLE, 1);
        // Also works for a recipe with nothing in stock, but not on other connectors.
        menu.setRecipe(List.of(List.of(ItemResource.of(Items.DIAMOND))));
        expectStack(helper, menu.getSlot(0).getItem(), Items.DIAMOND, 1);
        ConnectorMenu storage = connectorMenu(helper, HUB, Direction.NORTH, player);
        storage.setRecipe(List.of(planks));
        helper.assertTrue(storage.isFilterEmpty(), "a storage connector has no recipe");
        helper.succeed();
    }

    private static void upgradeIsKeptAndReturned(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ConnectorMenu menu = buildCrafter(helper, player, 0);
        menu.clickMenuButton(player, ConnectorMenu.BUTTON_RAISE);
        upgrade(helper, player);
        helper.assertTrue(player.getMainHandItem().isEmpty(), "the upgrade should be used");
        upgrade(helper, player);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "a second upgrade must not be used up");

        BlockPos pos = helper.absolutePos(HUB);
        var level = helper.getLevel();
        var entity = level.getBlockEntity(pos);
        CompoundTag saved = entity.saveWithFullMetadata(level.registryAccess());
        var loaded = (ConnectorBlockEntity) BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, level.registryAccess());
        ConnectorSettings settings = loaded.settings(Direction.SOUTH);
        helper.assertTrue(settings.isUpgraded(), "saved upgrade");
        helper.assertValueEqual(settings.stock(), 17, "saved amount");
        expectStack(helper, settings.recipe().get(4), Items.OAK_PLANKS, 1);
        helper.assertTrue(settings.recipe().get(0).isEmpty(), "saved recipe should keep its shape");
        CompoundTag update = entity.getUpdateTag(level.registryAccess());
        update.putString("id", "vanillanetwork:connector");
        var client = (ConnectorBlockEntity) BlockEntity.loadStatic(pos, level.getBlockState(pos), update, level.registryAccess());
        helper.assertTrue(client.settings(Direction.SOUTH).isUpgraded(), "players should see the upgrade");

        breakSide(helper, player, Direction.SOUTH);
        helper.assertItemEntityCountIs(ModBlocks.CRAFTER_CONNECTOR.get(), HUB, 2.0, 1);
        helper.assertItemEntityCountIs(ModItems.REDSTONE_UPGRADE.get(), HUB, 2.0, 1);
        // The whole block at once.
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.CRAFTER_CONNECTOR.get()));
        place(helper, player, CRAFTER, Direction.NORTH, 0.5);
        helper.assertFalse(((ConnectorBlockEntity) level.getBlockEntity(pos)).settings(Direction.SOUTH).isUpgraded(), "a new connector has no upgrade");
        upgrade(helper, player);
        level.destroyBlock(pos, true);
        helper.assertItemEntityCountIs(ModBlocks.CRAFTER_CONNECTOR.get(), HUB, 2.0, 2);
        helper.assertItemEntityCountIs(ModItems.REDSTONE_UPGRADE.get(), HUB, 2.0, 2);
        helper.succeed();
    }

    private static void breakSide(GameTestHelper helper, Player player, Direction side) {
        BlockPos pos = helper.absolutePos(HUB);
        Vec3 target = Vec3.atCenterOf(pos).relative(side, 0.44).add(0.0, 0.3, 0.0);
        player.snapTo(target.x, target.y + 2.0 - player.getEyeHeight(), target.z, 0.0F, 90.0F);
        var level = helper.getLevel();
        var state = level.getBlockState(pos);
        state.onDestroyedByPlayer(level, pos, player, ItemStack.EMPTY, true, state.getFluidState());
    }

    private static void breakingOneConnector(GameTestHelper helper) {
        Player player = buildHub(helper);
        ConnectorMenu open = connectorMenu(helper, HUB, Direction.NORTH, player);
        list(open, Items.DIAMOND);
        list(connectorMenu(helper, HUB, Direction.SOUTH, player), Items.DIRT);
        breakSide(helper, player, Direction.NORTH);
        helper.assertBlockProperty(HUB, ConnectorBlock.SIDES.get(Direction.NORTH), ConnectorSide.NONE);
        helper.assertFalse(open.stillValid(player), "settings of a removed connector should close");
        expectStack(helper, connectorMenu(helper, HUB, Direction.SOUTH, player).getSlot(0).getItem(), Items.DIRT, 1);
        expect(helper, 2);
        helper.assertItemEntityCountIs(ModBlocks.CONNECTOR.asItem(), HUB, 2.0, 1);
        // Placed again, it starts with an empty filter.
        place(helper, player, HUB.north(), Direction.SOUTH, 0.5);
        helper.assertTrue(connectorMenu(helper, HUB, Direction.NORTH, player).isFilterEmpty(), "a new connector should have no filter");
        // The cable outlasts its connectors.
        for (Direction side : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.EAST}) {
            breakSide(helper, player, side);
        }
        helper.assertBlockPresent(ModBlocks.CABLE.get(), HUB);
        helper.assertBlockProperty(HUB, CableBlock.WEST, true);
        helper.assertItemEntityCountIs(ModBlocks.CONNECTOR.asItem(), HUB, 2.0, 4);
        helper.succeed();
    }

    private static void allConnectorsDrop(GameTestHelper helper) {
        buildHub(helper);
        helper.getLevel().destroyBlock(helper.absolutePos(HUB), true);
        helper.assertItemEntityCountIs(ModBlocks.CONNECTOR.asItem(), HUB, 2.0, 3);
        helper.assertItemEntityCountIs(ModBlocks.CABLE.asItem(), HUB, 2.0, 1);
        helper.succeed();
    }

    /** A connector saved by version 0.1.x must become a new one, with the same links and settings. */
    private static void oldConnectorsConvert(GameTestHelper helper) {
        cableLine(helper, 1);
        BlockPos connector = HUB.north();
        helper.setBlock(connector.north(), Blocks.BARREL);
        helper.setBlock(connector, ModBlocks.LEGACY_CONNECTOR.get().defaultBlockState()
                .setValue(LegacyConnectorBlock.FACING, Direction.SOUTH).setValue(LegacyConnectorBlock.SOUTH, true));
        BlockPos pos = helper.absolutePos(connector);
        var level = helper.getLevel();
        CompoundTag old = level.getBlockEntity(pos).saveWithFullMetadata(level.registryAccess());
        CompoundTag listed = new CompoundTag();
        listed.putByte("Slot", (byte) 2);
        listed.putString("id", "minecraft:emerald");
        listed.putInt("count", 1);
        ListTag items = new ListTag();
        items.add(listed);
        old.put("Items", items);
        old.putInt("mode", ConnectorSettings.Mode.EXCEPT.ordinal());
        old.putInt("priority", 4);
        level.setBlockEntity(BlockEntity.loadStatic(pos, level.getBlockState(pos), old, level.registryAccess()));
        // It works even before it is converted.
        expect(helper, 1);
        helper.runAfterDelay(5, () -> {
            helper.assertBlockPresent(ModBlocks.CONNECTOR.get(), connector);
            helper.assertBlockProperty(connector, ConnectorBlock.SIDES.get(Direction.NORTH), ConnectorSide.CONNECTOR);
            helper.assertBlockProperty(connector, ConnectorBlock.SIDES.get(Direction.SOUTH), ConnectorSide.CABLE);
            ConnectorMenu menu = connectorMenu(helper, connector);
            expectStack(helper, menu.getSlot(2).getItem(), Items.EMERALD, 1);
            helper.assertValueEqual(menu.mode(), ConnectorSettings.Mode.EXCEPT, "converted mode");
            helper.assertValueEqual(menu.priority(), 4, "converted priority");
            expect(helper, 1);
            helper.succeed();
        });
    }

    private static void list(ConnectorMenu menu, Item item) {
        for (int slot = 0; slot < ConnectorSettings.FILTER_SIZE; slot++) {
            if (!menu.getSlot(slot).hasItem()) {
                menu.getSlot(slot).set(new ItemStack(item));
                return;
            }
        }
    }

    private static ConnectorMenu connectorMenu(GameTestHelper helper, BlockPos connector) {
        return connectorMenu(helper, connector, helper.makeMockPlayer(GameType.SURVIVAL));
    }

    private static ConnectorMenu connectorMenu(GameTestHelper helper, BlockPos connector, Player player) {
        BlockPos pos = helper.absolutePos(connector);
        Direction side = ModBlocks.CONNECTOR.get().connectorSides(helper.getLevel().getBlockState(pos)).getFirst();
        return connectorMenu(helper, connector, side, player);
    }

    private static ConnectorMenu connectorMenu(GameTestHelper helper, BlockPos connector, Direction side, Player player) {
        var entity = (ConnectorBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(connector));
        return entity.settings(side).createMenu(1, player.getInventory(), entity.isProcessing(side));
    }

    private static void gridPlanChoosesWell(GameTestHelper helper) {
        ItemResource oak = ItemResource.of(Items.OAK_PLANKS);
        ItemResource birch = ItemResource.of(Items.BIRCH_PLANKS);
        // Uses one kind of plank throughout: the most plentiful.
        GridPlan table = GridPlan.of(Collections.nCopies(4, List.of(oak, birch)), Map.of(oak, 5L, birch, 9L));
        helper.assertValueEqual(table, new GridPlan(Collections.nCopies(4, Optional.of(birch)), List.of(), 2), "crafting table");
        // The first slot must leave the oak for the second, which accepts nothing else.
        GridPlan picky = GridPlan.of(List.of(List.of(oak, birch), List.of(oak)), Map.of(oak, 1L, birch, 1L));
        helper.assertValueEqual(picky.slots(), List.of(Optional.of(birch), Optional.of(oak)), "picky slot");
        GridPlan missing = GridPlan.of(List.of(List.of(oak), List.of(), List.of(oak)), Map.of(oak, 1L));
        helper.assertValueEqual(missing.missing(), List.of(2), "missing slots");
        // Never more than one stack in a slot.
        helper.assertValueEqual(GridPlan.of(List.of(List.of(oak)), Map.of(oak, 5000L)).sets(), 64, "sets");
        helper.succeed();
    }

    private static void fillGridFromNetworkAndInventory(GameTestHelper helper) {
        fillTwoContainers(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(20, new ItemStack(Items.STICK, 3));
        CraftingTerminalMenu menu = openCraftingMenu(helper, player);
        // Left over from an earlier recipe: goes back to storage.
        menu.getSlot(CraftingTerminalMenu.GRID_START + 8).set(new ItemStack(Items.DIRT, 5));
        List<ItemResource> cobble = List.of(ItemResource.of(Items.COBBLESTONE));
        List<ItemResource> stick = List.of(ItemResource.of(Items.STICK));
        menu.fillGrid(List.of(cobble, cobble, cobble, List.of(), stick, List.of(), List.of(), stick, List.of()), false);
        expectStack(helper, menu.getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem(), Items.STONE_PICKAXE, 1);
        helper.assertTrue(menu.getSlot(CraftingTerminalMenu.GRID_START + 8).getItem().isEmpty(), "old item should be gone");
        helper.assertValueEqual(stored(helper, ItemResource.of(Items.DIRT)), 5L, "stored dirt");
        helper.assertValueEqual(stored(helper, cobble.getFirst()), 135L, "stored cobblestone");
        helper.assertValueEqual(player.getInventory().countItem(Items.STICK), 1, "sticks left");
        helper.succeed();
    }

    private static void fillGridMax(GameTestHelper helper) {
        fillTwoContainers(helper);
        CraftingTerminalMenu menu = openCraftingMenu(helper, helper.makeMockPlayer(GameType.SURVIVAL));
        List<ItemResource> cobble = List.of(ItemResource.of(Items.COBBLESTONE));
        List<List<ItemResource>> furnace = new ArrayList<>(Collections.nCopies(9, cobble));
        furnace.set(4, List.of());
        menu.fillGrid(furnace, true);
        // 138 cobblestone make 17 furnaces with 2 to spare.
        expectStack(helper, menu.getSlot(CraftingTerminalMenu.GRID_START).getItem(), Items.COBBLESTONE, 17);
        helper.assertValueEqual(stored(helper, cobble.getFirst()), 2L, "stored cobblestone");
        // Filling again must count what is already in the grid.
        menu.fillGrid(furnace, false);
        expectStack(helper, menu.getSlot(CraftingTerminalMenu.GRID_START).getItem(), Items.COBBLESTONE, 1);
        helper.assertValueEqual(stored(helper, cobble.getFirst()), 130L, "stored cobblestone after one set");
        helper.succeed();
    }

    private static void fillGridKeepsItemsWhenFull(GameTestHelper helper) {
        cableLine(helper, 1);
        attach(helper, new BlockPos(2, 1, 4), Direction.NORTH, Blocks.BARREL);
        Container barrel = container(helper, new BlockPos(2, 1, 2));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (int slot = 0; slot < 36; slot++) {
            if (slot < 27) {
                barrel.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
            }
            player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
        }
        CraftingTerminalMenu menu = openCraftingMenu(helper, player);
        menu.getSlot(CraftingTerminalMenu.GRID_START).set(new ItemStack(Items.DIAMOND, 3));
        menu.fillGrid(List.of(List.of(), List.of(ItemResource.of(Items.COBBLESTONE))), false);
        // Nowhere to put the diamonds, so nothing changes.
        expectStack(helper, menu.getSlot(CraftingTerminalMenu.GRID_START).getItem(), Items.DIAMOND, 3);
        helper.assertValueEqual(stored(helper, ItemResource.of(Items.COBBLESTONE)), 27L * 64, "stored cobblestone");
        // With room for them in the inventory, it goes ahead.
        player.getInventory().setItem(0, ItemStack.EMPTY);
        menu.fillGrid(List.of(List.of(), List.of(ItemResource.of(Items.COBBLESTONE))), false);
        helper.assertValueEqual(player.getInventory().countItem(Items.DIAMOND), 3, "diamonds");
        expectStack(helper, menu.getSlot(CraftingTerminalMenu.GRID_START + 1).getItem(), Items.COBBLESTONE, 1);
        helper.succeed();
    }

    private static CraftingTerminalMenu openCraftingMenu(GameTestHelper helper, Player player) {
        return new CraftingTerminalMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(TERMINAL)));
    }

    private static TerminalMenu openMenu(GameTestHelper helper, Player player) {
        return new TerminalMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(TERMINAL)));
    }

    private static long stored(GameTestHelper helper, ItemResource item) {
        return StorageNetwork.scan(helper.getLevel(), helper.absolutePos(TERMINAL)).countItems(helper.getLevel()).stream()
                .filter(stored -> stored.resource().equals(item)).mapToLong(StoredItem::count).sum();
    }

    private static void expectStack(GameTestHelper helper, ItemStack stack, Item item, int count) {
        helper.assertTrue(stack.is(item) && stack.getCount() == count, "expected " + count + " " + item + " but found " + stack);
    }

    /** 138 cobblestone split over a chest and a barrel, plus one new and one damaged sword. */
    private static void fillTwoContainers(GameTestHelper helper) {
        cableLine(helper, 4);
        attach(helper, new BlockPos(3, 1, 4), Direction.NORTH, Blocks.CHEST);
        attach(helper, new BlockPos(5, 1, 4), Direction.SOUTH, Blocks.BARREL);
        ItemStack damaged = new ItemStack(Items.IRON_SWORD);
        damaged.setDamageValue(10);
        Container chest = container(helper, new BlockPos(3, 1, 2));
        chest.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        chest.setItem(9, new ItemStack(Items.COBBLESTONE, 64));
        chest.setItem(10, new ItemStack(Items.IRON_SWORD));
        Container barrel = container(helper, new BlockPos(5, 1, 6));
        barrel.setItem(3, new ItemStack(Items.COBBLESTONE, 10));
        barrel.setItem(4, damaged);
    }

    private static Container container(GameTestHelper helper, BlockPos pos) {
        return (Container) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
    }

    /** Terminal with its screen facing west and a straight line of cables running east from it. */
    private static void cableLine(GameTestHelper helper, int length) {
        helper.setBlock(TERMINAL, ModBlocks.TERMINAL.get().defaultBlockState().setValue(TerminalBlock.FACING, Direction.WEST));
        for (int i = 1; i <= length; i++) {
            helper.setBlock(TERMINAL.east(i), ModBlocks.CABLE.get());
        }
    }

    /** Puts a connector next to the cable in the given direction, with a container behind it. */
    private static void attach(GameTestHelper helper, BlockPos cable, Direction direction, Block container) {
        helper.setBlock(cable.relative(direction, 2), container);
        helper.setBlock(cable.relative(direction),
                ModBlocks.CONNECTOR.get().attachedTo(direction));
    }

    private static void expect(GameTestHelper helper, int containers) {
        helper.assertValueEqual(
                StorageNetwork.scan(helper.getLevel(), helper.absolutePos(TERMINAL)).containers().size(), containers, "linked containers");
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(VanillaNetwork.MOD_ID, path);
    }
}
