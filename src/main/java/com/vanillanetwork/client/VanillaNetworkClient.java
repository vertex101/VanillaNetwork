package com.vanillanetwork.client;

import com.vanillanetwork.VanillaNetwork;
import com.vanillanetwork.menu.TerminalContentsPayload;
import com.vanillanetwork.menu.TerminalMenu;
import com.vanillanetwork.registry.ModMenus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

@EventBusSubscriber(modid = VanillaNetwork.MOD_ID, value = Dist.CLIENT)
public final class VanillaNetworkClient {
    private VanillaNetworkClient() {}

    @SubscribeEvent
    static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.TERMINAL.get(), TerminalScreen::new);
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
