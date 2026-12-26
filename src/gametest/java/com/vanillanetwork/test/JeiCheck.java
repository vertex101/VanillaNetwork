package com.vanillanetwork.test;

import com.vanillanetwork.VanillaNetwork;
import java.util.Optional;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.Identifier;

/** Presses JEI's + button for the visual check. Must only be used when JEI is installed. */
@JeiPlugin
public class JeiCheck implements IModPlugin {
    private static IJeiRuntime runtime;

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(VanillaNetwork.MOD_ID, "visual_check");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
    }

    /** Shift-clicks the + button of a vanilla crafting recipe, and returns the reason if JEI refuses. */
    static Optional<IRecipeTransferError> transfer(Minecraft minecraft, String recipeName) {
        var recipes = runtime.getRecipeManager();
        var recipe = recipes.createRecipeLookup(RecipeTypes.CRAFTING).get()
                .filter(holder -> holder.id().identifier().equals(Identifier.withDefaultNamespace(recipeName))).findFirst().orElseThrow();
        var layout = recipes.createRecipeLayoutDrawable(recipes.getRecipeCategory(RecipeTypes.CRAFTING), recipe,
                runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup()).orElseThrow();
        return runtime.getRecipeTransferManager().transferRecipe(
                (AbstractContainerScreen<?>) minecraft.gui.screen(), layout, minecraft.player, true, true);
    }
}
