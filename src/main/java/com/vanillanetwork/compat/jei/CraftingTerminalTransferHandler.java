package com.vanillanetwork.compat.jei;

import com.vanillanetwork.menu.CraftingTerminalMenu;
import com.vanillanetwork.menu.FillGridPayload;
import com.vanillanetwork.menu.GridPlan;
import com.vanillanetwork.registry.ModMenus;
import java.util.List;
import java.util.Map;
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
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/** Makes JEI's + button fill the crafting grid from the network and the player's inventory. */
class CraftingTerminalTransferHandler implements IRecipeTransferHandler<CraftingTerminalMenu, RecipeHolder<CraftingRecipe>> {
    private final IRecipeTransferHandlerHelper helper;

    CraftingTerminalTransferHandler(IRecipeTransferHandlerHelper helper) {
        this.helper = helper;
    }

    @Override
    public Class<? extends CraftingTerminalMenu> getContainerClass() {
        return CraftingTerminalMenu.class;
    }

    @Override
    public Optional<MenuType<CraftingTerminalMenu>> getMenuType() {
        return Optional.of(ModMenus.CRAFTING_TERMINAL.get());
    }

    @Override
    public IRecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() {
        return RecipeTypes.CRAFTING;
    }

    @Override
    public @Nullable IRecipeTransferError transferRecipe(
            IRecipeTransferContext<RecipeHolder<CraftingRecipe>, CraftingTerminalMenu> context, boolean doTransfer) {
        IRecipeTransferError error = this.transfer(context.getContainer(), context.getRecipeSlots(), context.isMaxTransfer(), doTransfer);
        if (doTransfer) {
            context.completeRecipeTransfer(error == null ? RecipeTransferResult.SUCCESS : RecipeTransferResult.REJECTED);
        }
        return error;
    }

    // JEI still requires this older form, though it calls the one above.
    @Override
    @SuppressWarnings("removal")
    public @Nullable IRecipeTransferError transferRecipe(CraftingTerminalMenu menu, RecipeHolder<CraftingRecipe> recipe,
            IRecipeSlotsView recipeSlots, Player player, boolean maxTransfer, boolean doTransfer) {
        return this.transfer(menu, recipeSlots, maxTransfer, doTransfer);
    }

    private @Nullable IRecipeTransferError transfer(CraftingTerminalMenu menu, IRecipeSlotsView recipeSlots, boolean max, boolean doTransfer) {
        List<IRecipeSlotView> inputs = recipeSlots.getSlotViews(RecipeIngredientRole.INPUT);
        if (inputs.size() > CraftingTerminalMenu.GRID_SLOTS) {
            return this.helper.createInternalError();
        }
        List<List<ItemResource>> options = inputs.stream()
                .map(slot -> slot.getItemStacks().map(ItemResource::of).filter(item -> !item.isEmpty()).distinct().toList())
                .toList();
        Map<ItemResource, Long> available = menu.availableItems();
        GridPlan plan = GridPlan.of(options, available);
        if (!plan.missing().isEmpty()) {
            return this.helper.createUserErrorForMissingSlots(
                    Component.translatable("jei.tooltip.error.recipe.transfer.missing"), plan.missing().stream().map(inputs::get).toList());
        }
        if (doTransfer) {
            // Only mention items that are there, which keeps recipes accepting hundreds of items small to send.
            List<List<ItemResource>> usable = options.stream()
                    .map(slot -> slot.stream().filter(available::containsKey).limit(FillGridPayload.MAX_OPTIONS).toList())
                    .toList();
            ClientPacketDistributor.sendToServer(new FillGridPayload(menu.containerId, usable, max));
        }
        return null;
    }
}
