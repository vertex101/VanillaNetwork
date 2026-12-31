package com.vanillanetwork.network;

import com.vanillanetwork.block.ConnectorType;
import com.vanillanetwork.block.entity.ConnectorBlockEntity;
import com.vanillanetwork.block.entity.ConnectorSettings;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/**
 * Snapshot of the containers reachable from a starting block. It holds positions only;
 * the items always stay in the containers.
 */
public record StorageNetwork(List<Container> containers) {
    /** How many blocks away from the terminal, measured along the cables, the network reaches. */
    public static final int MAX_RANGE = 64;

    /** A container, the side its connector touches, and where that connector is. */
    public record Container(BlockPos pos, Direction side, BlockPos connector) {}

    /** A container that may receive an item, with what decides its turn. */
    private record Target(ResourceHandler<ItemResource> handler, int priority, boolean meantFor, boolean holdsItem) {
        static final Comparator<Target> BEST_FIRST =
                Comparator.comparingInt(Target::priority).thenComparing(Target::meantFor).thenComparing(Target::holdsItem).reversed();
    }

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

            if (state.getBlock() instanceof NetworkNode node) {
                for (Direction side : node.connectorSides(state)) {
                    // Import and export connectors only move items; their containers are not storage.
                    if (isStorage(level, pos, side)) {
                        addContainer(level, pos, side.getOpposite(), seenContainers, containers);
                    }
                }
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
        for (Contents contents : distinct(this.handlers(level, null), item -> true)) {
            contents.counts().forEach((item, amount) -> counts.merge(item, amount, Long::sum));
        }
        return counts.entrySet().stream().map(entry -> new StoredItem(entry.getKey(), entry.getValue())).toList();
    }

    /**
     * Stores up to {@code amount} of an item in the containers whose connector allows it. Higher priorities go
     * first, then connectors that list the item, then containers that already hold it, then the closest.
     *
     * @return how many were stored
     */
    public int insert(Level level, ItemResource resource, int amount) {
        return this.insert(level, resource, amount, null, null);
    }

    /** As above, but never into the container at {@code except}, and undone if {@code parent} is. */
    public int insert(Level level, ItemResource resource, int amount, @Nullable BlockPos except, @Nullable TransactionContext parent) {
        int inserted = 0;
        try (Transaction transaction = Transaction.open(parent)) {
            for (Target target : this.targetsFor(level, resource, except)) {
                if (inserted >= amount) {
                    break;
                }
                inserted += target.handler().insert(resource, amount - inserted, transaction);
            }
            transaction.commit();
        }
        return inserted;
    }

    private List<Target> targetsFor(Level level, ItemResource resource, @Nullable BlockPos except) {
        List<Target> targets = new ArrayList<>();
        for (Container container : this.containersExcept(level, except)) {
            ResourceHandler<ItemResource> handler = handler(level, container);
            // The connector may have been replaced since the scan.
            if (handler != null && isStorage(level, container.connector(), container.side().getOpposite())
                    && level.getBlockEntity(container.connector()) instanceof ConnectorBlockEntity connector) {
                ConnectorSettings settings = connector.settings(container.side().getOpposite());
                if (settings.allows(resource)) {
                    targets.add(new Target(handler, settings.priority(), settings.isMeantFor(resource), contains(handler, resource)));
                }
            }
        }
        // The sort keeps equally good containers in order of distance.
        targets.sort(Target.BEST_FIRST);
        return targets;
    }

    /**
     * Removes up to {@code amount} of an item, from as many containers as needed.
     *
     * @return how many were removed
     */
    public int extract(Level level, ItemResource resource, int amount) {
        return this.extract(level, resource, amount, null, null);
    }

    /** As above, but never from the container at {@code except}, and undone if {@code parent} is. */
    public int extract(Level level, ItemResource resource, int amount, @Nullable BlockPos except, @Nullable TransactionContext parent) {
        int extracted = 0;
        try (Transaction transaction = Transaction.open(parent)) {
            for (ResourceHandler<ItemResource> handler : this.handlers(level, except)) {
                if (extracted >= amount) {
                    break;
                }
                extracted += handler.extract(resource, amount - extracted, transaction);
            }
            transaction.commit();
        }
        return extracted;
    }

    /** How many of exactly this item are stored, here and in {@code extra}, which may be part of the storage as well. */
    public long count(Level level, ItemResource resource, ResourceHandler<ItemResource> extra) {
        List<ResourceHandler<ItemResource>> handlers = this.handlers(level, null);
        handlers.add(extra);
        return distinct(handlers, resource::equals).stream().mapToLong(contents -> contents.counts().get(resource)).sum();
    }

    /** What a container holds, added up per item. */
    private record Contents(ResourceHandler<ItemResource> handler, Map<ItemResource, Long> counts) {
        static Contents of(ResourceHandler<ItemResource> handler, Predicate<ItemResource> filter) {
            Map<ItemResource, Long> counts = new LinkedHashMap<>();
            for (int slot = 0; slot < handler.size(); slot++) {
                ItemResource resource = handler.getResource(slot);
                long amount = handler.getAmountAsLong(slot);
                if (!resource.isEmpty() && amount > 0 && filter.test(resource)) {
                    counts.merge(resource, amount, Long::sum);
                }
            }
            return new Contents(handler, counts);
        }

        /** Whether these are the same items that the other container shows, and not just equal ones. */
        boolean isPartOf(Contents other) {
            for (Map.Entry<ItemResource, Long> entry : this.counts.entrySet()) {
                if (entry.getValue() > other.counts.getOrDefault(entry.getKey(), 0L)) {
                    return false;
                }
            }
            // Take one item out, see whether the other container notices, and undo it.
            for (ItemResource item : this.counts.keySet()) {
                try (Transaction transaction = Transaction.openRoot()) {
                    if (this.handler.extract(item, 1, transaction) == 1) {
                        return of(other.handler, item::equals).counts.getOrDefault(item, 0L) < other.counts.get(item);
                    }
                }
            }
            return false;
        }
    }

    /**
     * The contents of all containers that hold something, leaving out any that are only another view of the same
     * items. Storage controllers of other mods show what is in the containers around them, and the halves of a large
     * chest may each show all of it, so counting every container would count those items twice.
     */
    private static List<Contents> distinct(List<ResourceHandler<ItemResource>> handlers, Predicate<ItemResource> filter) {
        List<Contents> distinct = new ArrayList<>();
        for (ResourceHandler<ItemResource> handler : handlers) {
            Contents contents = Contents.of(handler, filter);
            if (contents.counts().isEmpty() || distinct.stream().anyMatch(contents::isPartOf)) {
                continue;
            }
            distinct.removeIf(other -> other.isPartOf(contents));
            distinct.add(contents);
        }
        return distinct;
    }

    /** Every stored variant of an item, such as swords with different damage, outside the container at {@code except}. */
    public Set<ItemResource> find(Level level, Item item, BlockPos except) {
        Set<ItemResource> found = new LinkedHashSet<>();
        for (ResourceHandler<ItemResource> handler : this.handlers(level, except)) {
            for (int slot = 0; slot < handler.size(); slot++) {
                ItemResource resource = handler.getResource(slot);
                if (resource.is(item) && handler.getAmountAsLong(slot) > 0) {
                    found.add(resource);
                }
            }
        }
        return found;
    }

    private List<Container> containersExcept(Level level, @Nullable BlockPos except) {
        if (except == null) {
            return this.containers;
        }
        BlockPos excluded = canonicalPos(level, except);
        return this.containers.stream().filter(container -> !canonicalPos(level, container.pos()).equals(excluded)).toList();
    }

    private static boolean isStorage(Level level, BlockPos connector, Direction side) {
        return level.getBlockState(connector).getBlock() instanceof NetworkNode node
                && node.connectorSides(level.getBlockState(connector)).contains(side)
                && level.getBlockEntity(connector) instanceof ConnectorBlockEntity entity && entity.type(side) == ConnectorType.STORAGE;
    }

    private List<ResourceHandler<ItemResource>> handlers(Level level, @Nullable BlockPos except) {
        List<ResourceHandler<ItemResource>> handlers = new ArrayList<>();
        for (Container container : this.containersExcept(level, except)) {
            ResourceHandler<ItemResource> handler = handler(level, container);
            if (handler != null) {
                handlers.add(handler);
            }
        }
        return handlers;
    }

    private static @Nullable ResourceHandler<ItemResource> handler(Level level, Container container) {
        return level.getCapability(Capabilities.Item.BLOCK, container.pos(), container.side());
    }

    private static boolean contains(ResourceHandler<ItemResource> handler, ItemResource resource) {
        for (int slot = 0; slot < handler.size(); slot++) {
            if (handler.getAmountAsLong(slot) > 0 && handler.getResource(slot).equals(resource)) {
                return true;
            }
        }
        return false;
    }

    private static void addContainer(Level level, BlockPos connector, Direction side, Set<BlockPos> seen, List<Container> containers) {
        BlockPos pos = connector.relative(side.getOpposite());
        if (level.isLoaded(pos)
                && level.getCapability(Capabilities.Item.BLOCK, pos, side) != null
                && seen.add(canonicalPos(level, pos))) {
            containers.add(new Container(pos, side, connector));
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
