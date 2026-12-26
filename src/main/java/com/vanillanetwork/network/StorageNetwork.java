package com.vanillanetwork.network;

import com.vanillanetwork.block.ConnectorBlock;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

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

    /** Totals of everything in the network. Items count as the same kind only if all their data matches. */
    public List<StoredItem> countItems(Level level) {
        Map<ItemResource, Long> counts = new LinkedHashMap<>();
        for (ResourceHandler<ItemResource> handler : this.handlers(level)) {
            for (int slot = 0; slot < handler.size(); slot++) {
                ItemResource resource = handler.getResource(slot);
                long amount = handler.getAmountAsLong(slot);
                if (!resource.isEmpty() && amount > 0) {
                    counts.merge(resource, amount, Long::sum);
                }
            }
        }
        return counts.entrySet().stream().map(entry -> new StoredItem(entry.getKey(), entry.getValue())).toList();
    }

    /**
     * Stores up to {@code amount} of an item, filling containers that already hold it before using any other.
     *
     * @return how many were stored
     */
    public int insert(Level level, ItemResource resource, int amount) {
        List<ResourceHandler<ItemResource>> preferred = new ArrayList<>();
        List<ResourceHandler<ItemResource>> others = new ArrayList<>();
        for (ResourceHandler<ItemResource> handler : this.handlers(level)) {
            (contains(handler, resource) ? preferred : others).add(handler);
        }
        preferred.addAll(others);

        int inserted = 0;
        try (Transaction transaction = Transaction.openRoot()) {
            for (ResourceHandler<ItemResource> handler : preferred) {
                if (inserted >= amount) {
                    break;
                }
                inserted += handler.insert(resource, amount - inserted, transaction);
            }
            transaction.commit();
        }
        return inserted;
    }

    /**
     * Removes up to {@code amount} of an item, from as many containers as needed.
     *
     * @return how many were removed
     */
    public int extract(Level level, ItemResource resource, int amount) {
        int extracted = 0;
        try (Transaction transaction = Transaction.openRoot()) {
            for (ResourceHandler<ItemResource> handler : this.handlers(level)) {
                if (extracted >= amount) {
                    break;
                }
                extracted += handler.extract(resource, amount - extracted, transaction);
            }
            transaction.commit();
        }
        return extracted;
    }

    private List<ResourceHandler<ItemResource>> handlers(Level level) {
        List<ResourceHandler<ItemResource>> handlers = new ArrayList<>();
        for (Container container : this.containers) {
            ResourceHandler<ItemResource> handler = level.getCapability(Capabilities.Item.BLOCK, container.pos(), container.side());
            if (handler != null) {
                handlers.add(handler);
            }
        }
        return handlers;
    }

    private static boolean contains(ResourceHandler<ItemResource> handler, ItemResource resource) {
        for (int slot = 0; slot < handler.size(); slot++) {
            if (handler.getAmountAsLong(slot) > 0 && handler.getResource(slot).equals(resource)) {
                return true;
            }
        }
        return false;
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
