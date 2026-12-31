package com.vanillanetwork.network;

import com.vanillanetwork.block.entity.ConnectorSettings;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Moves items for import and export connectors. Each move happens completely or not at all. The network is
 * only asked for once there is something to move, because finding it takes time.
 */
public final class ItemMover {
    private ItemMover() {}

    /** How many results an import connector takes at once from the container in front of a Crafter, to keep up with it. */
    private static final int CRAFTED_AMOUNT = 64;

    /** Moves an item from the container on this side of the connector into the network. */
    public static boolean importItem(Level level, BlockPos connector, Direction side, ConnectorSettings settings, Supplier<StorageNetwork> network) {
        BlockPos container = connector.relative(side);
        ResourceHandler<ItemResource> source = level.getCapability(Capabilities.Item.BLOCK, container, side.getOpposite());
        if (source == null) {
            return false;
        }
        int limit = CrafterFeeder.isOutput(level, container) ? CRAFTED_AMOUNT : 1;
        Set<ItemResource> tried = new HashSet<>();
        for (int slot = 0; slot < source.size(); slot++) {
            ItemResource item = source.getResource(slot);
            if (item.isEmpty() || source.getAmountAsLong(slot) <= 0 || !settings.allows(item) || tried.contains(item)) {
                continue;
            }
            int amount = limit;
            while (amount > 0) {
                try (Transaction transaction = Transaction.openRoot()) {
                    int extracted = source.extract(slot, item, amount, transaction);
                    // Some slots, such as a furnace's fuel, may refuse.
                    if (extracted == 0) {
                        break;
                    }
                    int inserted = network.get().insert(level, item, extracted, container, transaction);
                    if (inserted == extracted) {
                        transaction.commit();
                        return true;
                    }
                    if (inserted == 0) {
                        // There is no room for this item, whichever slot it comes from.
                        tried.add(item);
                    }
                    // Undo it, and try again with only as many as there is room for.
                    amount = inserted;
                }
            }
        }
        return false;
    }

    /** Moves one item from the network into the container on this side, if it holds less than the settings ask for. */
    public static boolean exportItem(Level level, BlockPos connector, Direction side, ConnectorSettings settings, Supplier<StorageNetwork> network) {
        BlockPos container = connector.relative(side);
        ResourceHandler<ItemResource> target = level.getCapability(Capabilities.Item.BLOCK, container, side.getOpposite());
        if (target == null) {
            return false;
        }
        Map<Item, Integer> wanted = new LinkedHashMap<>();
        settings.listed().forEach(stack -> wanted.merge(stack.getItem(), stack.getCount(), Integer::sum));
        for (Map.Entry<Item, Integer> entry : wanted.entrySet()) {
            if (count(target, entry.getKey()) >= entry.getValue()) {
                continue;
            }
            for (ItemResource item : network.get().find(level, entry.getKey(), container)) {
                try (Transaction transaction = Transaction.openRoot()) {
                    if (target.insert(item, 1, transaction) == 1 && network.get().extract(level, item, 1, container, transaction) == 1) {
                        transaction.commit();
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static long count(ResourceHandler<ItemResource> handler, Item item) {
        long count = 0;
        for (int slot = 0; slot < handler.size(); slot++) {
            if (handler.getResource(slot).is(item)) {
                count += handler.getAmountAsLong(slot);
            }
        }
        return count;
    }
}
