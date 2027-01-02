package com.vanillanetwork.menu;

import com.vanillanetwork.block.ConnectorType;
import com.vanillanetwork.block.entity.ConnectorSettings;
import com.vanillanetwork.block.entity.ConnectorSettings.Mode;
import com.vanillanetwork.block.entity.CrafterStatus;
import com.vanillanetwork.network.CrafterFeeder;
import com.vanillanetwork.registry.ModMenus;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * Settings of a connector. The filter slots only copy items; the player always keeps the real ones.
 * For a crafter connector they form the crafting grid of its recipe or, if it is not on a Crafter, they are what goes
 * into the machine, and the player also sets what comes out.
 */
public class ConnectorMenu extends AbstractContainerMenu {
    public static final int BUTTON_MODE = 0;
    public static final int BUTTON_LOWER = 1;
    public static final int BUTTON_RAISE = 2;
    /** With shift held; only for the stock of a crafter connector. */
    public static final int BUTTON_LOWER_MORE = 3;
    public static final int BUTTON_RAISE_MORE = 4;
    private static final int MORE = 16;
    /** Menus number the buttons differently from the mouse: left is 0 and right is 1. */
    private static final int RIGHT_CLICK = 1;
    private static final int FILTER_SIZE = ConnectorSettings.FILTER_SIZE;

    private final ConnectorType type;
    private final Player player;
    private final @Nullable ConnectorSettings connector;
    private final Container filter;
    private final ContainerData data;
    private final Container result;
    private final boolean processing;

    /** Client side. */
    public ConnectorMenu(int containerId, Inventory inventory, ConnectorType type, boolean processing) {
        this(containerId, inventory, type, processing, null, new SimpleContainer(1), new SimpleContainer(FILTER_SIZE), new SimpleContainerData(ConnectorSettings.DATA_SIZE));
    }

    /** Server side. */
    public ConnectorMenu(int containerId, Inventory inventory, ConnectorSettings connector, boolean processing) {
        this(containerId, inventory, connector.type(), processing, connector, processing ? connector.result() : new SimpleContainer(1),
                connector.filter(), connector.data());
    }

    private ConnectorMenu(int containerId, Inventory inventory, ConnectorType type, boolean processing, @Nullable ConnectorSettings connector,
            Container result, Container filter, ContainerData data) {
        super(ModMenus.CONNECTOR.get(), containerId);
        this.type = type;
        this.processing = processing;
        this.result = result;
        this.player = inventory.player;
        this.connector = connector;
        this.filter = filter;
        this.data = data;
        for (int slot = 0; slot < FILTER_SIZE; slot++) {
            this.addSlot(type == ConnectorType.CRAFTER
                    ? new FilterSlot(filter, slot, 8 + slot % 3 * 18, 18 + slot / 3 * 18, Slot.Section.INPUT)
                    : new FilterSlot(filter, slot, 8 + slot * 18, 20, Slot.Section.CONTAINER));
        }
        this.addStandardInventorySlots(inventory, 8, 90);
        if (type == ConnectorType.CRAFTER) {
            this.addSlot(new FilterSlot(this.result, 0, 98, 18, Slot.Section.RESULT));
        }
        this.addDataSlots(data);
    }

    public ConnectorType type() {
        return this.type;
    }

    public Mode mode() {
        return Mode.byIndex(this.data.get(ConnectorSettings.DATA_MODE));
    }

    public int priority() {
        return this.data.get(ConnectorSettings.DATA_PRIORITY);
    }

    /** How many of its result a crafter connector keeps. */
    public int stock() {
        return this.data.get(ConnectorSettings.DATA_STOCK);
    }

    public CrafterStatus status() {
        return CrafterStatus.byIndex(this.data.get(ConnectorSettings.DATA_STATUS));
    }

    public boolean isUpgraded() {
        return this.data.get(ConnectorSettings.DATA_UPGRADED) != 0;
    }

    /** Whether this is a crafter connector on a machine other than a Crafter. */
    public boolean isProcessing() {
        return this.processing;
    }

    public ItemStack result() {
        return this.result.getItem(0);
    }

    public boolean isFilterEmpty() {
        return this.filter.isEmpty();
    }

    @Override
    public void broadcastChanges() {
        if (this.type == ConnectorType.CRAFTER && !this.processing && this.connector != null && this.player.level() instanceof ServerLevel level) {
            this.result.setItem(0, CrafterFeeder.result(level, this.connector.recipe()));
        }
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        int change = switch (buttonId) {
            case BUTTON_LOWER -> -1;
            case BUTTON_RAISE -> 1;
            case BUTTON_LOWER_MORE -> -MORE;
            case BUTTON_RAISE_MORE -> MORE;
            default -> 0;
        };
        boolean single = Math.abs(change) == 1;
        // Not every type has every button. The settings keep the values within their limits.
        if (buttonId == BUTTON_MODE && (this.type == ConnectorType.STORAGE || this.type == ConnectorType.IMPORT)) {
            this.data.set(ConnectorSettings.DATA_MODE, this.nextMode().ordinal());
        } else if (single && this.type == ConnectorType.STORAGE) {
            this.data.set(ConnectorSettings.DATA_PRIORITY, this.priority() + change);
        } else if (change != 0 && this.type == ConnectorType.CRAFTER) {
            this.data.set(ConnectorSettings.DATA_STOCK, this.stock() + change);
        } else {
            return false;
        }
        return true;
    }

    private Mode nextMode() {
        return switch (this.mode()) {
            // With nothing listed, EXCEPT would mean the same as ONLY, so skip it.
            case ONLY -> this.isFilterEmpty() ? Mode.NOTHING : Mode.EXCEPT;
            case EXCEPT -> Mode.NOTHING;
            case NOTHING -> Mode.ONLY;
        };
    }

    /**
     * Sets a crafter connector's recipe.
     *
     * @param options the acceptable items for each grid slot, of which the most plentiful is used
     */
    public void setRecipe(List<List<ItemResource>> options) {
        if (this.type == ConnectorType.CRAFTER && !this.processing) {
            this.list(options, List.of());
        }
    }

    /**
     * Sets what a crafter connector sends to its machine, and what it gets back.
     *
     * @param options the acceptable items for each ingredient, of which the most plentiful is used
     * @param amounts how many of each ingredient are needed
     */
    public void setProcess(List<List<ItemResource>> options, List<Integer> amounts, ItemStack result) {
        if (this.processing && options.size() == amounts.size()) {
            this.result.setItem(0, result.copyWithCount(Math.min(result.getCount(), result.getMaxStackSize())));
            this.list(options, amounts);
        }
    }

    private void list(List<List<ItemResource>> options, List<Integer> amounts) {
        if (this.connector == null) {
            return;
        }
        // A recipe may be set up before there is anything to craft it with, so count every option as available.
        Map<ItemResource, Long> available = new HashMap<>();
        options.forEach(slot -> slot.forEach(item -> available.put(item, (long) FILTER_SIZE)));
        this.connector.storedItems().forEach(stored -> available.computeIfPresent(stored.resource(), (item, count) -> count + stored.count()));
        GridPlan plan = GridPlan.of(options, available);
        for (int slot = 0; slot < FILTER_SIZE; slot++) {
            ItemResource item = slot < plan.slots().size() ? plan.slots().get(slot).orElse(ItemResource.EMPTY) : ItemResource.EMPTY;
            int amount = slot < amounts.size() ? Math.clamp(amounts.get(slot), 1, item.getMaxStackSize()) : 1;
            this.filter.setItem(slot, item.isEmpty() ? ItemStack.EMPTY : item.toStack(amount));
        }
        this.broadcastChanges();
    }

    /**
     * Clicking a filter slot lists the held item, or clears the slot with an empty cursor. For an export connector
     * the amount counts too: a left click copies the whole stack, and right clicks change it by one. The same goes for
     * processing, except that a left click starts with one.
     */
    @Override
    public void clicked(int slotIndex, int buttonNum, ContainerInput input, Player player) {
        if (slotIndex >= 0 && slotIndex < this.slots.size() && this.slots.get(slotIndex) instanceof FilterSlot slot) {
            boolean editable = slot.container == this.filter || this.processing;
            if (editable && (input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE)) {
                slot.set(this.type == ConnectorType.EXPORT || this.processing ? this.stackToKeep(slot.getItem(), buttonNum) : this.getCarried().copyWithCount(1));
            }
            // Every other kind of click would treat the copy as a real item.
            return;
        }
        super.clicked(slotIndex, buttonNum, input, player);
    }

    private ItemStack stackToKeep(ItemStack listed, int buttonNum) {
        ItemStack carried = this.getCarried();
        if (buttonNum != RIGHT_CLICK) {
            return this.processing ? carried.copyWithCount(1) : carried.copy();
        }
        if (carried.isEmpty()) {
            return listed.copyWithCount(listed.getCount() - 1);
        }
        boolean same = carried.is(listed.getItem());
        return carried.copyWithCount(same ? Math.min(listed.getCount() + 1, carried.getMaxStackSize()) : 1);
    }

    /** Shift-click lists the item without moving it. A recipe may need the same item more than once. */
    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        ItemStack stack = this.slots.get(slotIndex).getItem();
        boolean isInventory = !(this.slots.get(slotIndex) instanceof FilterSlot);
        if (isInventory && !stack.isEmpty()
                && (this.type == ConnectorType.CRAFTER && !this.processing || !this.filter.hasAnyMatching(listed -> listed.is(stack.getItem())))) {
            for (int slot = 0; slot < FILTER_SIZE; slot++) {
                if (this.filter.getItem(slot).isEmpty()) {
                    this.filter.setItem(slot, this.type == ConnectorType.EXPORT ? stack.copy() : stack.copyWithCount(1));
                    break;
                }
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return !(slot instanceof FilterSlot);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack carried, Slot target) {
        return !(target instanceof FilterSlot);
    }

    @Override
    public boolean stillValid(Player player) {
        return this.filter.stillValid(player);
    }

    private static class FilterSlot extends Slot {
        FilterSlot(Container container, int slot, int x, int y, Slot.Section section) {
            super(container, slot, x, y, section);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }

        @Override
        public boolean isFake() {
            return true;
        }
    }
}
