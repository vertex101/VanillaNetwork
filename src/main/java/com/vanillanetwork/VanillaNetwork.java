package com.vanillanetwork;

import com.vanillanetwork.registry.ModBlocks;
import com.vanillanetwork.registry.ModCreativeTabs;
import com.vanillanetwork.registry.ModItems;
import com.vanillanetwork.registry.ModMenus;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(VanillaNetwork.MOD_ID)
public class VanillaNetwork {
    // Must match mod_id in gradle.properties.
    public static final String MOD_ID = "vanillanetwork";

    public VanillaNetwork(IEventBus modEventBus) {
        ModBlocks.register(modEventBus);
        ModItems.register(modEventBus);
        ModMenus.register(modEventBus);
        ModCreativeTabs.register(modEventBus);
    }
}
