package com.vanillanetwork.registry;

import com.vanillanetwork.VanillaNetwork;
import com.vanillanetwork.menu.TerminalClickPayload;
import com.vanillanetwork.menu.TerminalContentsPayload;
import com.vanillanetwork.menu.TerminalMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, VanillaNetwork.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<TerminalMenu>> TERMINAL =
            MENUS.register("terminal", () -> new MenuType<>(TerminalMenu::new, FeatureFlags.VANILLA_SET));

    private ModMenus() {}

    public static void register(IEventBus modEventBus) {
        MENUS.register(modEventBus);
        modEventBus.addListener(ModMenus::registerPayloads);
    }

    // The client side handler is registered in VanillaNetworkClient.
    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToClient(TerminalContentsPayload.TYPE, TerminalContentsPayload.STREAM_CODEC)
                .playToServer(TerminalClickPayload.TYPE, TerminalClickPayload.STREAM_CODEC, (payload, context) -> {
                    Player player = context.player();
                    if (player.containerMenu instanceof TerminalMenu menu && menu.containerId == payload.containerId()
                            && !player.isSpectator() && menu.stillValid(player)) {
                        menu.handleClick(payload.action(), payload.item().orElse(null));
                    }
                });
    }
}
