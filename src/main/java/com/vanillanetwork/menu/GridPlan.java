package com.vanillanetwork.menu;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * Decides which item to use for each slot of a recipe, given what is available.
 *
 * @param slots   the item chosen for each slot; empty if the slot stays empty or nothing suitable is left
 * @param missing indexes of the slots that need an item but got none
 * @param sets    how many times the whole recipe can be laid out, limited by stack sizes
 */
public record GridPlan(List<Optional<ItemResource>> slots, List<Integer> missing, int sets) {
    /** @param options the acceptable items for each slot; an empty list means the slot stays empty */
    public static GridPlan of(List<List<ItemResource>> options, Map<ItemResource, Long> available) {
        Map<ItemResource, Long> remaining = new HashMap<>(available);
        Map<ItemResource, Integer> uses = new HashMap<>();
        List<Optional<ItemResource>> slots = new ArrayList<>();
        options.forEach(ignored -> slots.add(Optional.empty()));
        List<Integer> missing = new ArrayList<>();

        // Fill the pickiest slots first, so a flexible slot cannot take the only item they accept.
        List<Integer> order = IntStream.range(0, options.size()).boxed()
                .sorted(Comparator.comparingInt(slot -> options.get(slot).size())).toList();
        for (int slot : order) {
            if (options.get(slot).isEmpty()) {
                continue;
            }
            // Stay with an item that is already in use, so a chest is not made from mixed planks. Otherwise use the most plentiful.
            Optional<ItemResource> choice = options.get(slot).stream()
                    .filter(item -> remaining.getOrDefault(item, 0L) > 0)
                    .max(Comparator.comparing((ItemResource item) -> uses.containsKey(item)).thenComparing(remaining::get));
            slots.set(slot, choice);
            if (choice.isPresent()) {
                remaining.merge(choice.get(), -1L, Long::sum);
                uses.merge(choice.get(), 1, Integer::sum);
            } else {
                missing.add(slot);
            }
        }

        long sets = uses.isEmpty() ? 0 : Long.MAX_VALUE;
        for (Map.Entry<ItemResource, Integer> use : uses.entrySet()) {
            ItemResource item = use.getKey();
            sets = Math.min(sets, Math.min(available.get(item) / use.getValue(), item.getMaxStackSize()));
        }
        return new GridPlan(slots, missing.stream().sorted().toList(), (int) sets);
    }
}
