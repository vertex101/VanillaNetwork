package com.vanillanetwork.compat.jei;

import com.vanillanetwork.block.entity.ConnectorSettings;
import com.vanillanetwork.menu.ConnectorMenu;
import com.vanillanetwork.menu.FillGridPayload;
import com.vanillanetwork.menu.ProcessRecipePayload;
import com.vanillanetwork.registry.ModMenus;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.transfer.IUniversalRecipeTransferHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/** Makes JEI's + button set what a crafter connector on a machine processes, for recipes of any kind and any mod. */
class ProcessTransferHandler implements IUniversalRecipeTransferHandler<ConnectorMenu> {
    private final IRecipeTransferHandlerHelper helper;

    ProcessTransferHandler(IRecipeTransferHandlerHelper helper) {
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
    public @Nullable IRecipeTransferError transferRecipe(
            ConnectorMenu menu, Object recipe, IRecipeSlotsView recipeSlots, Player player, boolean maxTransfer, boolean doTransfer) {
        return transfer(this.helper, menu, recipeSlots, doTransfer);
    }

    static @Nullable IRecipeTransferError transfer(IRecipeTransferHandlerHelper helper, ConnectorMenu menu, IRecipeSlotsView recipeSlots, boolean doTransfer) {
        // Slots without items hold something like a fluid, which the machine has to get in another way.
        List<List<ItemStack>> inputs = recipeSlots.getSlotViews(RecipeIngredientRole.INPUT).stream()
                .map(ProcessTransferHandler::items).filter(items -> !items.isEmpty()).toList();
        Optional<ItemStack> result = recipeSlots.getSlotViews(RecipeIngredientRole.OUTPUT).stream()
                .map(ProcessTransferHandler::items).filter(items -> !items.isEmpty()).map(List::getFirst).findFirst();
        if (!menu.isProcessing() || inputs.isEmpty() || inputs.size() > ConnectorSettings.FILTER_SIZE || result.isEmpty()
                || !fits(result.get()) || !inputs.stream().allMatch(items -> fits(items.getFirst()))) {
            return helper.createInternalError();
        }
        if (doTransfer) {
            ClientPacketDistributor.sendToServer(new ProcessRecipePayload(menu.containerId,
                    inputs.stream().map(items -> items.stream().map(ItemResource::of).distinct().limit(FillGridPayload.MAX_OPTIONS).toList()).toList(),
                    inputs.stream().map(items -> items.getFirst().getCount()).toList(),
                    result.get().copy()));
        }
        return null;
    }

    private static List<ItemStack> items(IRecipeSlotView slot) {
        return slot.getItemStacks().filter(stack -> !stack.isEmpty()).toList();
    }

    private static boolean fits(ItemStack stack) {
        return stack.getCount() <= stack.getMaxStackSize();
    }
}
