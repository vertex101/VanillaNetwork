package com.vanillanetwork.menu;

import com.vanillanetwork.block.entity.ConnectorBlockEntity;
import com.vanillanetwork.block.entity.ConnectorBlockEntity.Mode;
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
    private static final int FILTER_SIZE = ConnectorBlockEntity.FILTER_SIZE;

    private final Container filter;
    private final ContainerData settings;

    /** Client side. */
    public ConnectorMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, new SimpleContainer(FILTER_SIZE), new SimpleContainerData(2));
    }

    public ConnectorMenu(int containerId, Inventory inventory, Container filter, ContainerData settings) {
        super(ModMenus.CONNECTOR.get(), containerId);
        this.filter = filter;
        this.settings = settings;
        for (int slot = 0; slot < FILTER_SIZE; slot++) {
            this.addSlot(new FilterSlot(filter, slot, 8 + slot * 18, 20));
        }
        this.addStandardInventorySlots(inventory, 8, 90);
        this.addDataSlots(settings);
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
        switch (buttonId) {
            case BUTTON_MODE -> this.settings.set(0, this.nextMode().ordinal());
            case BUTTON_LOWER -> this.settings.set(1, Math.max(this.priority() - 1, -ConnectorBlockEntity.MAX_PRIORITY));
            case BUTTON_RAISE -> this.settings.set(1, Math.min(this.priority() + 1, ConnectorBlockEntity.MAX_PRIORITY));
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

    /** Clicking a filter slot lists the held item, or clears the slot with an empty cursor. */
    @Override
    public void clicked(int slotIndex, int buttonNum, ContainerInput input, Player player) {
        if (slotIndex >= 0 && slotIndex < FILTER_SIZE) {
            if (input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE) {
                this.slots.get(slotIndex).set(this.getCarried().copyWithCount(1));
            }
            // Every other kind of click would treat the copy as a real item.
            return;
        }
        super.clicked(slotIndex, buttonNum, input, player);
    }

    /** Shift-click lists the item without moving it. */
    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        ItemStack stack = this.slots.get(slotIndex).getItem();
        if (slotIndex >= FILTER_SIZE && !stack.isEmpty() && !this.filter.hasAnyMatching(listed -> listed.is(stack.getItem()))) {
            for (int slot = 0; slot < FILTER_SIZE; slot++) {
                if (this.filter.getItem(slot).isEmpty()) {
                    this.filter.setItem(slot, stack.copyWithCount(1));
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
