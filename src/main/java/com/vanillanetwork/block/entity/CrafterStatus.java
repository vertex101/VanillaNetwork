package com.vanillanetwork.block.entity;

import java.util.Locale;
import net.minecraft.util.Mth;

/** What a crafter connector is doing, or what keeps it from working. Shown in its settings. */
public enum CrafterStatus {
    NO_RECIPE,
    /** Not attached to a Crafter or to anything else that takes items. */
    NO_MACHINE,
    /** The Crafter has no container in front, so results would end up on the ground. */
    NO_OUTPUT,
    OUTPUT_FULL,
    /** Something other than the recipe is in the Crafter. */
    IN_USE,
    MISSING_ITEMS,
    IN_STOCK,
    /** Loaded, and waiting for a pulse. */
    NEEDS_REDSTONE,
    CRAFTING,
    /** The machine has ingredients to work on. */
    PROCESSING,
    /** The machine is full, or does not take the ingredients from this side. */
    DOES_NOT_FIT;

    public static CrafterStatus byIndex(int index) {
        return values()[Mth.clamp(index, 0, values().length - 1)];
    }

    public String translationKey() {
        return "container.vanillanetwork.crafter_connector.status." + this.name().toLowerCase(Locale.ROOT);
    }
}
