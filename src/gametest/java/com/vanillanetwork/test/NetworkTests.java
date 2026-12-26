package com.vanillanetwork.test;

import com.vanillanetwork.VanillaNetwork;
import com.vanillanetwork.block.CableBlock;
import com.vanillanetwork.block.ConnectorBlock;
import com.vanillanetwork.block.TerminalBlock;
import com.vanillanetwork.network.StorageNetwork;
import com.vanillanetwork.registry.ModBlocks;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = VanillaNetwork.MOD_ID)
public final class NetworkTests {
    private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();
    private static final BlockPos TERMINAL = new BlockPos(1, 1, 4);

    static {
        TESTS.put("finds_containers", NetworkTests::findsContainers);
        TESTS.put("double_chest_counts_once", NetworkTests::doubleChestCountsOnce);
        TESTS.put("connector_required", NetworkTests::connectorRequired);
        TESTS.put("broken_cable_splits_network", NetworkTests::brokenCableSplitsNetwork);
        TESTS.put("range_limit", NetworkTests::rangeLimit);
        TESTS.put("loops_are_safe", NetworkTests::loopsAreSafe);
        TESTS.put("cable_arms_follow_links", NetworkTests::cableArmsFollowLinks);
        TESTS.put("connector_attaches_to_all_faces", NetworkTests::connectorAttachesToAllFaces);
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
                new TestData<>(environment, id("test_area"), 40, 1, true))));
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
        // A connector pointing elsewhere, and the front of a terminal, must not link.
        helper.setBlock(cable.south(), ModBlocks.CONNECTOR.get().defaultBlockState().setValue(ConnectorBlock.FACING, Direction.UP));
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

    private static void connectorAttachesToAllFaces(GameTestHelper helper) {
        BlockPos chest = new BlockPos(4, 4, 4);
        helper.setBlock(chest, Blocks.CHEST);
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.CONNECTOR.get(), Direction.values().length));
        for (Direction face : Direction.values()) {
            BlockPos clicked = helper.absolutePos(chest);
            player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(clicked).relative(face, 0.5), face, clicked, false)));
            helper.assertBlockProperty(chest.relative(face), ConnectorBlock.FACING, face);
        }
        helper.succeed();
    }

    private static void blocksDropThemselves(GameTestHelper helper) {
        int x = 1;
        for (var block : new Block[] {ModBlocks.CABLE.get(), ModBlocks.CONNECTOR.get(), ModBlocks.TERMINAL.get()}) {
            BlockPos pos = new BlockPos(x, 1, 4);
            helper.setBlock(pos, block);
            helper.getLevel().destroyBlock(helper.absolutePos(pos), true);
            helper.assertItemEntityPresent(block.asItem(), pos, 2.0);
            x += 3;
        }
        helper.succeed();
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
                ModBlocks.CONNECTOR.get().defaultBlockState().setValue(ConnectorBlock.FACING, direction.getOpposite()));
    }

    private static void expect(GameTestHelper helper, int containers) {
        helper.assertValueEqual(
                StorageNetwork.scan(helper.getLevel(), helper.absolutePos(TERMINAL)).containers().size(), containers, "linked containers");
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(VanillaNetwork.MOD_ID, path);
    }
}
