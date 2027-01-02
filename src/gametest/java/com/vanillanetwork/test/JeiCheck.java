package com.vanillanetwork.test;

import com.vanillanetwork.VanillaNetwork;
import java.util.Optional;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;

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

    static Optional<IRecipeTransferError> transferSmelting(Minecraft minecraft, String recipeName) {
        return transfer(minecraft, RecipeTypes.SMELTING, recipeName);
    }

    /** Shift-clicks the + button of a vanilla crafting recipe, and returns the reason if JEI refuses. */
    static Optional<IRecipeTransferError> transfer(Minecraft minecraft, String recipeName) {
        return transfer(minecraft, RecipeTypes.CRAFTING, recipeName);
    }

    static <R extends Recipe<?>> Optional<IRecipeTransferError> transfer(Minecraft minecraft, IRecipeType<RecipeHolder<R>> type, String recipeName) {
        var recipes = runtime.getRecipeManager();
        var recipe = recipes.createRecipeLookup(type).get()
                .filter(holder -> holder.id().identifier().equals(Identifier.withDefaultNamespace(recipeName))).findFirst().orElseThrow();
        var layout = recipes.createRecipeLayoutDrawable(recipes.getRecipeCategory(type), recipe,
                runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup()).orElseThrow();
        return runtime.getRecipeTransferManager().transferRecipe(
                (AbstractContainerScreen<?>) minecraft.gui.screen(), layout, minecraft.player, true, true);
    }
}
