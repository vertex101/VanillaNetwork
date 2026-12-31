package com.vanillanetwork.client;

import com.vanillanetwork.VanillaNetwork;
import com.vanillanetwork.menu.CraftingTerminalMenu;
import com.vanillanetwork.menu.TerminalContentsPayload;
import com.vanillanetwork.menu.TerminalMenu;
import com.vanillanetwork.registry.ModBlocks;
import com.vanillanetwork.registry.ModMenus;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.RegisterBlockStateModels;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

@Mod(value = VanillaNetwork.MOD_ID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = VanillaNetwork.MOD_ID, value = Dist.CLIENT)
public final class VanillaNetworkClient {
    public VanillaNetworkClient(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
    }

    @SubscribeEvent
    static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.TERMINAL.get(), TerminalScreen<TerminalMenu>::new);
        event.register(ModMenus.CRAFTING_TERMINAL.get(), TerminalScreen<CraftingTerminalMenu>::new);
        event.register(ModMenus.CONNECTOR.get(), ConnectorScreen::new);
    }

    @SubscribeEvent
    static void registerModels(RegisterBlockStateModels event) {
        event.registerModel(Identifier.fromNamespaceAndPath(VanillaNetwork.MOD_ID, "connector_panel"), ConnectorPanelModel.Unbaked.MAP_CODEC);
        event.registerModel(Identifier.fromNamespaceAndPath(VanillaNetwork.MOD_ID, "facade"), FacadeModel.Unbaked.MAP_CODEC);
    }

    @SubscribeEvent
    static void registerColors(RegisterColorHandlersEvent.BlockTintSources event) {
        event.register(FacadeModel.tintSources(), ModBlocks.FACADE_CABLE.get());
    }

    @SubscribeEvent
    static void registerPayloadHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(TerminalContentsPayload.TYPE, (payload, context) -> {
            // The player may have closed the terminal while this was on its way.
            if (context.player().containerMenu instanceof TerminalMenu menu && menu.containerId == payload.containerId()) {
                menu.setContents(payload);
            }
        });
    }
}
