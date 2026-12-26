package com.vanillanetwork.network;

import com.vanillanetwork.block.ConnectorBlock;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * Snapshot of the containers reachable from a starting block. It holds positions only;
 * the items always stay in the containers.
 */
public record StorageNetwork(List<Container> containers) {
    /** How many blocks away from the terminal, measured along the cables, the network reaches. */
    public static final int MAX_RANGE = 64;

    /** A container and the side its connector touches. */
    public record Container(BlockPos pos, Direction side) {}

    private record Step(BlockPos pos, int distance) {}

    public static StorageNetwork scan(Level level, BlockPos start) {
        return scan(level, start, MAX_RANGE);
    }

    public static StorageNetwork scan(Level level, BlockPos start, int maxRange) {
        List<Container> containers = new ArrayList<>();
        Set<BlockPos> seenContainers = new HashSet<>();
        Set<BlockPos> visited = new HashSet<>();
        Queue<Step> queue = new ArrayDeque<>();
        visited.add(start);
        queue.add(new Step(start, 0));

        // Breadth-first, so every block is reached by its shortest route and the range limit is exact.
        while (!queue.isEmpty()) {
            Step step = queue.remove();
            BlockPos pos = step.pos();
            BlockState state = level.getBlockState(pos);

            if (state.getBlock() instanceof ConnectorBlock) {
                Direction side = state.getValue(ConnectorBlock.FACING);
                addContainer(level, pos.relative(side.getOpposite()), side, seenContainers, containers);
            }

            if (step.distance() >= maxRange) {
                continue;
            }

            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                // Never load chunks just to look for more network.
                if (NetworkNode.accepts(state, direction) && !visited.contains(next) && level.isLoaded(next)
                        && NetworkNode.accepts(level.getBlockState(next), direction.getOpposite())) {
                    visited.add(next);
                    queue.add(new Step(next, step.distance() + 1));
                }
            }
        }

        return new StorageNetwork(List.copyOf(containers));
    }

    private static void addContainer(Level level, BlockPos pos, Direction side, Set<BlockPos> seen, List<Container> containers) {
        if (level.isLoaded(pos)
                && level.getCapability(Capabilities.Item.BLOCK, pos, side) != null
                && seen.add(canonicalPos(level, pos))) {
            containers.add(new Container(pos, side));
        }
    }

    /** Both halves of a double chest share one inventory, so they must map to the same position. */
    private static BlockPos canonicalPos(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            BlockPos other = ChestBlock.getConnectedBlockPos(pos, state);
            return pos.compareTo(other) <= 0 ? pos : other;
        }
        return pos;
    }
}
