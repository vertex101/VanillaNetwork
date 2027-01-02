package com.vanillanetwork.registry;

import com.vanillanetwork.VanillaNetwork;
import com.vanillanetwork.block.ConnectorType;
import com.vanillanetwork.menu.ConnectorMenu;
import com.vanillanetwork.menu.CraftingTerminalMenu;
import com.vanillanetwork.menu.FillGridPayload;
import com.vanillanetwork.menu.ProcessRecipePayload;
import com.vanillanetwork.menu.TerminalClickPayload;
import com.vanillanetwork.menu.TerminalContentsPayload;
import com.vanillanetwork.menu.TerminalMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

public final class ModMenus {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, VanillaNetwork.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<TerminalMenu>> TERMINAL =
            MENUS.register("terminal", () -> new MenuType<>(TerminalMenu::new, FeatureFlags.VANILLA_SET));

    public static final DeferredHolder<MenuType<?>, MenuType<CraftingTerminalMenu>> CRAFTING_TERMINAL =
            MENUS.register("crafting_terminal", () -> new MenuType<>(CraftingTerminalMenu::new, FeatureFlags.VANILLA_SET));

    public static final DeferredHolder<MenuType<?>, MenuType<ConnectorMenu>> CONNECTOR =
            MENUS.register("connector", () -> IMenuTypeExtension.create((containerId, inventory, buffer) ->
                    new ConnectorMenu(containerId, inventory, buffer.readEnum(ConnectorType.class), buffer.readBoolean())));

    private ModMenus() {}

    public static void register(IEventBus modEventBus) {
        MENUS.register(modEventBus);
        modEventBus.addListener(ModMenus::registerPayloads);
    }

    // The client side handler is registered in VanillaNetworkClient.
    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("2")
                .playToClient(TerminalContentsPayload.TYPE, TerminalContentsPayload.STREAM_CODEC)
                .playToServer(TerminalClickPayload.TYPE, TerminalClickPayload.STREAM_CODEC, (payload, context) -> {
                    TerminalMenu menu = usableMenu(TerminalMenu.class, context.player(), payload.containerId());
                    if (menu != null) {
                        menu.handleClick(payload.action(), payload.item().orElse(null));
                    }
                })
                .playToServer(FillGridPayload.TYPE, FillGridPayload.STREAM_CODEC, (payload, context) -> {
                    CraftingTerminalMenu menu = usableMenu(CraftingTerminalMenu.class, context.player(), payload.containerId());
                    if (menu != null) {
                        menu.fillGrid(payload.options(), payload.max());
                    }
                    ConnectorMenu connector = usableMenu(ConnectorMenu.class, context.player(), payload.containerId());
                    if (connector != null) {
                        connector.setRecipe(payload.options());
                    }
                })
                .playToServer(ProcessRecipePayload.TYPE, ProcessRecipePayload.STREAM_CODEC, (payload, context) -> {
                    ConnectorMenu menu = usableMenu(ConnectorMenu.class, context.player(), payload.containerId());
                    if (menu != null) {
                        menu.setProcess(payload.options(), payload.amounts(), payload.result());
                    }
                });
    }

    /** The player's open menu if a request may use it, or null. The request may be late, or from a modified client. */
    private static <T extends AbstractContainerMenu> @Nullable T usableMenu(Class<T> type, Player player, int containerId) {
        AbstractContainerMenu menu = player.containerMenu;
        return type.isInstance(menu) && menu.containerId == containerId && !player.isSpectator() && menu.stillValid(player)
                ? type.cast(menu) : null;
    }
}
