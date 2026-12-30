package com.vanillanetwork.menu;

import com.vanillanetwork.block.ConnectorType;
import com.vanillanetwork.block.entity.ConnectorSettings;
import com.vanillanetwork.block.entity.ConnectorSettings.Mode;
import com.vanillanetwork.registry.ModMenus;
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

/** Settings of a connector. The filter slots only copy items; the player always keeps the real ones. */
public class ConnectorMenu extends AbstractContainerMenu {
    public static final int BUTTON_MODE = 0;
    public static final int BUTTON_LOWER = 1;
    public static final int BUTTON_RAISE = 2;
    /** Menus number the buttons differently from the mouse: left is 0 and right is 1. */
    private static final int RIGHT_CLICK = 1;
    private static final int FILTER_SIZE = ConnectorSettings.FILTER_SIZE;

    private final ConnectorType type;
    private final Container filter;
    private final ContainerData settings;

    /** Client side. */
    public ConnectorMenu(int containerId, Inventory inventory, ConnectorType type) {
        this(containerId, inventory, type, new SimpleContainer(FILTER_SIZE), new SimpleContainerData(2));
    }

    public ConnectorMenu(int containerId, Inventory inventory, ConnectorType type, Container filter, ContainerData settings) {
        super(ModMenus.CONNECTOR.get(), containerId);
        this.type = type;
        this.filter = filter;
        this.settings = settings;
        for (int slot = 0; slot < FILTER_SIZE; slot++) {
            this.addSlot(new FilterSlot(filter, slot, 8 + slot * 18, 20));
        }
        this.addStandardInventorySlots(inventory, 8, 90);
        this.addDataSlots(settings);
    }

    public ConnectorType type() {
        return this.type;
    }

    public Mode mode() {
        return Mode.byIndex(this.settings.get(0));
    }

    public int priority() {
        return this.settings.get(1);
    }

    public boolean isFilterEmpty() {
        return this.filter.isEmpty();
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        // The other types have fewer buttons.
        if (this.type == ConnectorType.EXPORT || this.type == ConnectorType.IMPORT && buttonId != BUTTON_MODE) {
            return false;
        }
        switch (buttonId) {
            case BUTTON_MODE -> this.settings.set(0, this.nextMode().ordinal());
            case BUTTON_LOWER -> this.settings.set(1, Math.max(this.priority() - 1, -ConnectorSettings.MAX_PRIORITY));
            case BUTTON_RAISE -> this.settings.set(1, Math.min(this.priority() + 1, ConnectorSettings.MAX_PRIORITY));
            default -> {
                return false;
            }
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
     * Clicking a filter slot lists the held item, or clears the slot with an empty cursor. For an export connector
     * the amount counts too: a left click copies the whole stack, and right clicks change it by one.
     */
    @Override
    public void clicked(int slotIndex, int buttonNum, ContainerInput input, Player player) {
        if (slotIndex >= 0 && slotIndex < FILTER_SIZE) {
            if (input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE) {
                Slot slot = this.slots.get(slotIndex);
                slot.set(this.type == ConnectorType.EXPORT ? this.stackToKeep(slot.getItem(), buttonNum) : this.getCarried().copyWithCount(1));
            }
            // Every other kind of click would treat the copy as a real item.
            return;
        }
        super.clicked(slotIndex, buttonNum, input, player);
    }

    private ItemStack stackToKeep(ItemStack listed, int buttonNum) {
        ItemStack carried = this.getCarried();
        if (buttonNum != RIGHT_CLICK) {
            return carried.copy();
        }
        if (carried.isEmpty()) {
            return listed.copyWithCount(listed.getCount() - 1);
        }
        boolean same = carried.is(listed.getItem());
        return carried.copyWithCount(same ? Math.min(listed.getCount() + 1, carried.getMaxStackSize()) : 1);
    }

    /** Shift-click lists the item without moving it. */
    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        ItemStack stack = this.slots.get(slotIndex).getItem();
        if (slotIndex >= FILTER_SIZE && !stack.isEmpty() && !this.filter.hasAnyMatching(listed -> listed.is(stack.getItem()))) {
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
        FilterSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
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
