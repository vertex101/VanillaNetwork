package com.vanillanetwork.menu;

import com.vanillanetwork.network.StorageNetwork;
import com.vanillanetwork.network.StoredItem;
import com.vanillanetwork.registry.ModBlocks;
import com.vanillanetwork.registry.ModMenus;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/** A terminal with a crafting grid that refills itself from the network. */
public class CraftingTerminalMenu extends TerminalMenu {
    public static final int RESULT_SLOT = PLAYER_SLOTS;
    public static final int GRID_START = RESULT_SLOT + 1;
    private static final int GRID_SIZE = 3;
    public static final int GRID_SLOTS = GRID_SIZE * GRID_SIZE;

    private final CraftingContainer craftSlots = new TransientCraftingContainer(this, GRID_SIZE, GRID_SIZE);
    private final ResultContainer resultSlots = new ResultContainer();
    /** Set while the grid changes in several steps, so the recipe is only looked up once at the end. */
    private boolean changingGrid;
    /** Set while crafting many items at once, so the cables are only searched once. */
    private @Nullable StorageNetwork knownNetwork;

    /** Client side. */
    public CraftingTerminalMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, ContainerLevelAccess.NULL);
    }

    public CraftingTerminalMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(ModMenus.CRAFTING_TERMINAL.get(), containerId, inventory, access);
        // To the right of the inventory, so the item list keeps its full height.
        this.addSlot(new RefillingResultSlot(this.player, 224, 196));
        for (int slot = 0; slot < GRID_SLOTS; slot++) {
            this.addSlot(new Slot(this.craftSlots, slot, 206 + slot % GRID_SIZE * 18, 120 + slot / GRID_SIZE * 18, Slot.Section.INPUT));
        }
    }

    @Override
    protected Block block() {
        return ModBlocks.CRAFTING_TERMINAL.get();
    }

    @Override
    public void slotsChanged(Container container) {
        if (!this.changingGrid) {
            this.access.execute((level, pos) -> this.updateResult((ServerLevel) level));
        }
    }

    private void updateResult(ServerLevel level) {
        CraftingInput input = this.craftSlots.asCraftInput();
        ItemStack result = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level)
                // Also respects the game rule that only allows unlocked recipes.
                .filter(recipe -> !(this.player instanceof ServerPlayer serverPlayer) || this.resultSlots.setRecipeUsed(serverPlayer, recipe))
                .map(recipe -> recipe.value().assemble(input))
                .filter(stack -> stack.isItemEnabled(level.enabledFeatures()))
                .orElse(ItemStack.EMPTY);
        this.resultSlots.setItem(0, result);
    }

    /** Puts one of each used-up ingredient back in the grid, if the network has it. */
    private void refillGrid(List<ItemResource> before) {
        this.access.execute((level, pos) -> {
            StorageNetwork network = this.knownNetwork != null ? this.knownNetwork : StorageNetwork.scan(level, pos);
            for (int slot = 0; slot < before.size(); slot++) {
                ItemResource ingredient = before.get(slot);
                if (!ingredient.isEmpty() && this.craftSlots.getItem(slot).isEmpty() && network.extract(level, ingredient, 1) == 1) {
                    this.craftSlots.setItem(slot, ingredient.toStack());
                }
            }
        });
        this.refreshSoon();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex != RESULT_SLOT) {
            return super.quickMoveStack(player, slotIndex);
        }
        this.access.execute((level, pos) -> {
            this.knownNetwork = StorageNetwork.scan(level, pos);
            this.craftStack(player);
            this.knownNetwork = null;
        });
        return ItemStack.EMPTY;
    }

    /** Crafts until there is a full stack, the ingredients run out, or the inventory is full. */
    private void craftStack(Player player) {
        Slot resultSlot = this.slots.get(RESULT_SLOT);
        ItemResource item = ItemResource.of(resultSlot.getItem());
        int crafted = 0;
        while (!item.isEmpty() && item.matches(resultSlot.getItem())) {
            int count = resultSlot.getItem().getCount();
            if (crafted > 0 && crafted + count > item.getMaxStackSize() || this.roomFor(item) < count) {
                break;
            }
            ItemStack result = resultSlot.remove(count);
            resultSlot.onTake(player, result);
            this.moveItemStackTo(result, 0, PLAYER_SLOTS, true);
            if (!result.isEmpty()) {
                // Leftovers such as empty buckets may have taken the last space.
                player.drop(result, false, Prediction.SERVER_ONLY);
            }
            crafted += count;
        }
    }

    @Override
    protected void clearGrid(Level level, StorageNetwork network) {
        this.changingGrid = true;
        for (int slot = 0; slot < this.craftSlots.getContainerSize(); slot++) {
            ItemStack stack = this.craftSlots.getItem(slot).copy();
            store(level, network, stack, stack.getCount());
            this.craftSlots.setItem(slot, stack);
        }
        this.changingGrid = false;
        this.slotsChanged(this.craftSlots);
    }

    /** Everything a recipe could use: the network, the player's inventory, and what is already in the grid. */
    public Map<ItemResource, Long> availableItems() {
        return this.availableItems(this.contents() == null ? List.of() : this.contents().items());
    }

    private Map<ItemResource, Long> availableItems(List<StoredItem> networkItems) {
        Map<ItemResource, Long> available = new HashMap<>();
        networkItems.forEach(stored -> available.merge(stored.resource(), stored.count(), Long::sum));
        for (Slot slot : this.slots) {
            if (slot.index != RESULT_SLOT && slot.hasItem()) {
                available.merge(ItemResource.of(slot.getItem()), (long) slot.getItem().getCount(), Long::sum);
            }
        }
        return available;
    }

    /** Server side: replaces the grid's contents with a recipe, taking from the network first and then the player. */
    public void fillGrid(List<List<ItemResource>> options, boolean max) {
        this.access.execute((level, pos) -> {
            StorageNetwork network = StorageNetwork.scan(level, pos);
            this.clearGrid(level, network);
            this.changingGrid = true;
            if (this.moveGridToInventory()) {
                GridPlan plan = GridPlan.of(options, this.availableItems(network.countItems(level)));
                int amount = max ? plan.sets() : 1;
                for (int slot = 0; slot < Math.min(GRID_SLOTS, plan.slots().size()); slot++) {
                    ItemResource item = plan.slots().get(slot).orElse(ItemResource.EMPTY);
                    if (!item.isEmpty()) {
                        int taken = network.extract(level, item, amount);
                        taken += this.takeFromInventory(item, amount - taken);
                        this.craftSlots.setItem(slot, taken > 0 ? item.toStack(taken) : ItemStack.EMPTY);
                    }
                }
            }
            this.changingGrid = false;
            this.slotsChanged(this.craftSlots);
        });
        this.refreshSoon();
        this.broadcastChanges();
    }

    /** For when the network is full. Returns whether the grid is empty afterwards. */
    private boolean moveGridToInventory() {
        for (int slot = 0; slot < GRID_SLOTS; slot++) {
            ItemStack stack = this.craftSlots.getItem(slot).copy();
            if (!stack.isEmpty()) {
                this.moveItemStackTo(stack, 0, PLAYER_SLOTS, false);
                this.craftSlots.setItem(slot, stack);
            }
        }
        return this.craftSlots.isEmpty();
    }

    private int takeFromInventory(ItemResource item, int amount) {
        int taken = 0;
        for (Slot slot : this.slots.subList(0, PLAYER_SLOTS)) {
            if (taken < amount && item.matches(slot.getItem())) {
                taken += slot.remove(amount - taken).getCount();
            }
        }
        return taken;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack carried, Slot target) {
        return target.container != this.resultSlots && super.canTakeItemForPickAll(carried, target);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.access.execute((level, pos) -> this.clearContainer(player, this.craftSlots));
    }

    private class RefillingResultSlot extends ResultSlot {
        RefillingResultSlot(Player player, int x, int y) {
            super(player, CraftingTerminalMenu.this.craftSlots, CraftingTerminalMenu.this.resultSlots, 0, x, y);
        }

        @Override
        public void onTake(Player player, ItemStack carried) {
            CraftingTerminalMenu menu = CraftingTerminalMenu.this;
            List<ItemResource> before = menu.craftSlots.getItems().stream().map(ItemResource::of).toList();
            menu.changingGrid = true;
            super.onTake(player, carried);
            menu.refillGrid(before);
            menu.changingGrid = false;
            menu.slotsChanged(menu.craftSlots);
        }
    }
}
