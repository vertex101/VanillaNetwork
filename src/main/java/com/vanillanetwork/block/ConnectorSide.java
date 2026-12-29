package com.vanillanetwork.block;

import net.minecraft.util.StringRepresentable;

/** What a {@link ConnectorBlock} has on one of its sides. */
public enum ConnectorSide implements StringRepresentable {
    NONE("none"),
    CABLE("cable"),
    CONNECTOR("connector");

    private final String name;

    ConnectorSide(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }
}
