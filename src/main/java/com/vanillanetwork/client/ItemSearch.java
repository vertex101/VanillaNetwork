package com.vanillanetwork.client;

import java.util.Locale;

/** Matches items against the terminal's search box. */
public final class ItemSearch {
    private ItemSearch() {}

    /**
     * Every word must match: a plain word is looked for in the item's name, and a word starting with
     * {@code @} in the id of the mod that adds the item.
     */
    public static boolean matches(String query, String itemName, String modId) {
        String name = itemName.toLowerCase(Locale.ROOT);
        for (String word : query.toLowerCase(Locale.ROOT).trim().split("\\s+")) {
            boolean found = word.startsWith("@") ? modId.contains(word.substring(1)) : name.contains(word);
            if (!found) {
                return false;
            }
        }
        return true;
    }
}
