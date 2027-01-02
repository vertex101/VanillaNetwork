package com.vanillanetwork.compat.jei;

import com.vanillanetwork.VanillaNetwork;
import com.vanillanetwork.client.TerminalScreen;
import com.vanillanetwork.registry.ModBlocks;
import java.util.Optional;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.builder.IClickableIngredientFactory;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.runtime.IClickableIngredient;
import net.minecraft.resources.Identifier;

/** Only loaded by JEI itself, so the mod also works without it. */
@JeiPlugin
public class VanillaNetworkJeiPlugin implements IModPlugin {
    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(VanillaNetwork.MOD_ID, "jei");
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new CraftingTerminalTransferHandler(registration.getTransferHelper()), RecipeTypes.CRAFTING);
        registration.addUniversalRecipeTransferHandler(new ProcessTransferHandler(registration.getTransferHelper()));
        registration.addRecipeTransferHandler(new CrafterConnectorTransferHandler(registration.getTransferHelper()), RecipeTypes.CRAFTING);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(RecipeTypes.CRAFTING, ModBlocks.CRAFTING_TERMINAL.get());
    }

    /** Lets JEI's recipe and usage keys work on the network's items, which are not real slots. */
    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGenericGuiContainerHandler(TerminalScreen.class, new IGuiContainerHandler<TerminalScreen<?>>() {
            @Override
            public Optional<? extends IClickableIngredient<?>> getClickableIngredientUnderMouse(
                    IClickableIngredientFactory builder, TerminalScreen<?> screen, double mouseX, double mouseY) {
                return screen.itemAt(mouseX, mouseY)
                        .flatMap(item -> builder.createBuilder(item.stack()).buildWithArea(item.x(), item.y(), 16, 16));
            }
        });
    }
}
