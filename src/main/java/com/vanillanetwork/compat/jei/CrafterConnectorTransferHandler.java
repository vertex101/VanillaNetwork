package com.vanillanetwork.compat.jei;

import com.vanillanetwork.block.ConnectorType;
import com.vanillanetwork.block.entity.ConnectorSettings;
import com.vanillanetwork.menu.ConnectorMenu;
import com.vanillanetwork.menu.FillGridPayload;
import com.vanillanetwork.registry.ModMenus;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferContext;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.transfer.RecipeTransferResult;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/** Makes JEI's + button set the recipe of a crafter connector. No items are needed for that. */
class CrafterConnectorTransferHandler implements IRecipeTransferHandler<ConnectorMenu, RecipeHolder<CraftingRecipe>> {
    private final IRecipeTransferHandlerHelper helper;

    CrafterConnectorTransferHandler(IRecipeTransferHandlerHelper helper) {
        this.helper = helper;
    }

    @Override
    public Class<? extends ConnectorMenu> getContainerClass() {
        return ConnectorMenu.class;
    }

    @Override
    public Optional<MenuType<ConnectorMenu>> getMenuType() {
        return Optional.of(ModMenus.CONNECTOR.get());
    }

    @Override
    public IRecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() {
        return RecipeTypes.CRAFTING;
    }

    @Override
    public @Nullable IRecipeTransferError transferRecipe(
            IRecipeTransferContext<RecipeHolder<CraftingRecipe>, ConnectorMenu> context, boolean doTransfer) {
        IRecipeTransferError error = this.transfer(context.getContainer(), context.getRecipeSlots(), context.isMaxTransfer(), doTransfer);
        if (doTransfer) {
            context.completeRecipeTransfer(error == null ? RecipeTransferResult.SUCCESS : RecipeTransferResult.REJECTED);
        }
        return error;
    }

    // JEI still requires this older form, though it calls the one above.
    @Override
    @SuppressWarnings("removal")
    public @Nullable IRecipeTransferError transferRecipe(ConnectorMenu menu, RecipeHolder<CraftingRecipe> recipe,
            IRecipeSlotsView recipeSlots, Player player, boolean maxTransfer, boolean doTransfer) {
        return this.transfer(menu, recipeSlots, maxTransfer, doTransfer);
    }

    private @Nullable IRecipeTransferError transfer(ConnectorMenu menu, IRecipeSlotsView recipeSlots, boolean max, boolean doTransfer) {
        if (menu.isProcessing()) {
            return ProcessTransferHandler.transfer(this.helper, menu, recipeSlots, doTransfer);
        }
        List<IRecipeSlotView> inputs = recipeSlots.getSlotViews(RecipeIngredientRole.INPUT);
        if (inputs.size() > ConnectorSettings.FILTER_SIZE || menu.type() != ConnectorType.CRAFTER) {
            return this.helper.createInternalError();
        }
        if (doTransfer) {
            // The server picks whichever alternative the network has the most of.
            List<List<ItemResource>> options = inputs.stream()
                    .map(slot -> slot.getItemStacks().map(ItemResource::of).filter(item -> !item.isEmpty()).distinct().limit(FillGridPayload.MAX_OPTIONS).toList())
                    .toList();
            ClientPacketDistributor.sendToServer(new FillGridPayload(menu.containerId, options, false));
        }
        return null;
    }
}
