package com.vanillanetwork.client;

import com.mojang.serialization.MapCodec;
import com.vanillanetwork.VanillaNetwork;
import com.vanillanetwork.menu.CraftingTerminalMenu;
import com.vanillanetwork.menu.TerminalContentsPayload;
import com.vanillanetwork.menu.TerminalMenu;
import com.vanillanetwork.registry.ModBlocks;
import com.vanillanetwork.registry.ModMenus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
import net.neoforged.neoforge.client.registries.NeoForgeClientRegistries;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(value = VanillaNetwork.MOD_ID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = VanillaNetwork.MOD_ID, value = Dist.CLIENT)
public final class VanillaNetworkClient {
    private static final DependentDeferredRegister.MenuScreen SCREENS = DependentDeferredRegister.createMenuScreens(VanillaNetwork.MOD_ID);
    private static final DeferredRegister<MapCodec<? extends CustomUnbakedBlockStateModel>> MODELS =
            DeferredRegister.create(NeoForgeClientRegistries.Keys.BLOCK_STATE_MODEL_TYPE, VanillaNetwork.MOD_ID);

    static {
        SCREENS.registerScreen(ModMenus.TERMINAL, TerminalScreen<TerminalMenu>::new);
        SCREENS.registerScreen(ModMenus.CRAFTING_TERMINAL, TerminalScreen<CraftingTerminalMenu>::new);
        SCREENS.registerScreen(ModMenus.CONNECTOR, ConnectorScreen::new);
        MODELS.register("connector_panel", () -> ConnectorPanelModel.Unbaked.MAP_CODEC);
        MODELS.register("facade", () -> FacadeModel.Unbaked.MAP_CODEC);
    }

    public VanillaNetworkClient(ModContainer container, IEventBus modEventBus) {
        SCREENS.register(modEventBus);
        MODELS.register(modEventBus);
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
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
