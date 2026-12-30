package com.vanillanetwork.registry;

import com.vanillanetwork.VanillaNetwork;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Items that are not blocks. Block items are registered in {@link ModBlocks}. */
public final class ModItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(VanillaNetwork.MOD_ID);

    /** Crafted from clay, gravel, sand and dirt, then smelted into {@link #BINDER}. */
    public static final DeferredItem<Item> BINDER_MIX = ITEMS.registerSimpleItem("binder_mix");
    public static final DeferredItem<Item> BINDER = ITEMS.registerSimpleItem("binder");

    /** Used on a crafter connector, so that it needs no redstone. */
    public static final DeferredItem<Item> REDSTONE_UPGRADE = ITEMS.registerSimpleItem("redstone_upgrade");

    private ModItems() {}

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}
