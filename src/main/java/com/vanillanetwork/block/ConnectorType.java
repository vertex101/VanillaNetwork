package com.vanillanetwork.block;

import com.vanillanetwork.registry.ModBlocks;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;

/** What a connector does with the container behind it. */
public enum ConnectorType implements StringRepresentable {
    /** Makes the container part of the network's storage. */
    STORAGE("storage"),
    /** Moves items out of the container, into the network. */
    IMPORT("import"),
    /** Keeps the container stocked from the network. */
    EXPORT("export"),
    /** Keeps a Crafter supplied with the ingredients of a recipe. */
    CRAFTER("crafter");

    public static final EnumCodec<ConnectorType> CODEC = StringRepresentable.fromEnum(ConnectorType::values);

    private final String name;

    ConnectorType(String name) {
        this.name = name;
    }

    public Item item() {
        return switch (this) {
            case STORAGE -> ModBlocks.CONNECTOR_ITEM.get();
            case IMPORT -> ModBlocks.IMPORT_CONNECTOR.get();
            case EXPORT -> ModBlocks.EXPORT_CONNECTOR.get();
            case CRAFTER -> ModBlocks.CRAFTER_CONNECTOR.get();
        };
    }

    /** Start of the translation keys for this type's settings. */
    public String translationKey() {
        return "container.vanillanetwork." + (this == STORAGE ? "" : this.name + "_") + "connector";
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }
}
