package com.vanillanetwork.network;

import com.vanillanetwork.block.entity.ConnectorSettings;
import com.vanillanetwork.block.entity.CrafterStatus;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Supplies a furnace or any other machine with the ingredients of a recipe that the player described: what goes in,
 * and what comes out. The machine does the work, and other connectors bring fuel and collect the results.
 */
public final class ProcessFeeder {
    /** One set being worked on and one waiting, so that the machine never has to stop. */
    private static final int MAX_WAITING_SETS = 2;

    private ProcessFeeder() {}

    /** Sends the next set of ingredients if it is needed, and returns what was done or why nothing could be. */
    public static CrafterStatus run(Level level, BlockPos connector, Direction side, ConnectorSettings settings, Supplier<StorageNetwork> networks) {
        Map<ItemResource, Integer> ingredients = new LinkedHashMap<>();
        settings.listed().forEach(stack -> ingredients.merge(ItemResource.of(stack), stack.getCount(), Integer::sum));
        ItemStack result = settings.result().getItem(0);
        if (ingredients.isEmpty() || result.isEmpty()) {
            return CrafterStatus.NO_RECIPE;
        }

        BlockPos pos = connector.relative(side);
        ResourceHandler<ItemResource> machine = level.isLoaded(pos) ? level.getCapability(Capabilities.Item.BLOCK, pos, side.getOpposite()) : null;
        if (machine == null) {
            return CrafterStatus.NO_MACHINE;
        }

        // Only what this side shows, since a furnace could be burning the same item as fuel.
        long waiting = ingredients.entrySet().stream().mapToLong(entry -> count(machine, entry.getKey()) / entry.getValue()).max().orElse(0);
        if (waiting >= MAX_WAITING_SETS) {
            return CrafterStatus.PROCESSING;
        }
        // Results are often on another side. Not every machine can be looked at as a whole.
        ResourceHandler<ItemResource> whole = level.getCapability(Capabilities.Item.BLOCK, pos, null);
        StorageNetwork network = networks.get();
        long stock = network.count(level, ItemResource.of(result), whole == null ? machine : whole);
        if (stock >= settings.stock()) {
            return CrafterStatus.IN_STOCK;
        }
        if (stock + waiting * result.getCount() >= settings.stock()) {
            return CrafterStatus.PROCESSING;
        }

        try (Transaction transaction = Transaction.openRoot()) {
            // Only exact matches, so that named or enchanted items are never used up by surprise.
            for (Map.Entry<ItemResource, Integer> entry : ingredients.entrySet()) {
                if (network.extract(level, entry.getKey(), entry.getValue(), pos, transaction) != entry.getValue()) {
                    return waiting > 0 ? CrafterStatus.PROCESSING : CrafterStatus.MISSING_ITEMS;
                }
            }
            for (Map.Entry<ItemResource, Integer> entry : ingredients.entrySet()) {
                if (machine.insert(entry.getKey(), entry.getValue(), transaction) != entry.getValue()) {
                    return waiting > 0 ? CrafterStatus.PROCESSING : CrafterStatus.DOES_NOT_FIT;
                }
            }
            transaction.commit();
            return CrafterStatus.PROCESSING;
        }
    }

    private static long count(ResourceHandler<ItemResource> handler, ItemResource item) {
        long count = 0;
        for (int slot = 0; slot < handler.size(); slot++) {
            if (handler.getResource(slot).equals(item)) {
                count += handler.getAmountAsLong(slot);
            }
        }
        return count;
    }
}
