package com.vanillanetwork.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Per-player preferences, stored on their own computer. */
public final class ClientConfig {
    public enum SortOrder {
        NAME, AMOUNT
    }

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.EnumValue<SortOrder> SORT_ORDER = BUILDER
            .comment("How the terminal sorts items. Changed with the button in the terminal.")
            .defineEnum("sortOrder", SortOrder.NAME);

    static final ModConfigSpec SPEC = BUILDER.build();

    private ClientConfig() {}
}
