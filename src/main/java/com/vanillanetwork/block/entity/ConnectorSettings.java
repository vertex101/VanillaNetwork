package com.vanillanetwork.block.entity;

import com.vanillanetwork.menu.ConnectorMenu;
import java.util.function.Predicate;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** Which items may be stored through one connector. Taking items out is never restricted. */
public final class ConnectorSettings {
    public static final int FILTER_SIZE = 9;
    public static final int MAX_PRIORITY = 9;

    public enum Mode {
        /** Only listed items; anything if nothing is listed. */
        ONLY,
        /** Anything except listed items. */
        EXCEPT,
        /** Nothing can be stored. */
        NOTHING;

        /** Tolerates unknown values, which an edited or newer world could contain. */
        public static Mode byIndex(int index) {
            return values()[Mth.clamp(index, 0, values().length - 1)];
        }
    }

    private final Runnable onChange;
    private final Predicate<Player> stillValid;
    /** Holds copies that only show which items are listed. They are never given to anyone. */
    private final SimpleContainer filter = new SimpleContainer(FILTER_SIZE) {
        @Override
        public void setChanged() {
            super.setChanged();
            ConnectorSettings.this.onChange.run();
        }

        @Override
        public boolean stillValid(Player player) {
            return ConnectorSettings.this.stillValid.test(player);
        }
    };
    private Mode mode = Mode.ONLY;
    private int priority;

    /** Mode and priority, kept in step with the screen of whoever has it open. */
    private final ContainerData settings = new ContainerData() {
        @Override
        public int get(int index) {
            return index == 0 ? ConnectorSettings.this.mode.ordinal() : ConnectorSettings.this.priority;
        }

        @Override
        public void set(int index, int value) {
            if (index == 0) {
                ConnectorSettings.this.mode = Mode.byIndex(value);
            } else {
                ConnectorSettings.this.priority = Mth.clamp(value, -MAX_PRIORITY, MAX_PRIORITY);
            }
            ConnectorSettings.this.onChange.run();
        }

        @Override
        public int getCount() {
            return 2;
        }
    };

    /**
     * @param onChange   called after every change, to save it
     * @param stillValid whether a player may keep the settings open
     */
    ConnectorSettings(Runnable onChange, Predicate<Player> stillValid) {
        this.onChange = onChange;
        this.stillValid = stillValid;
    }

    /** Containers with a higher priority are filled first. */
    public int priority() {
        return this.priority;
    }

    public boolean mayStore(ItemResource item) {
        return switch (this.mode) {
            case ONLY -> this.filter.isEmpty() || this.lists(item);
            case EXCEPT -> !this.lists(item);
            case NOTHING -> false;
        };
    }

    /** Whether this connector was set up specifically for the item. */
    public boolean isMeantFor(ItemResource item) {
        return this.mode == Mode.ONLY && this.lists(item);
    }

    /** Ignores damage, names and enchantments, so listing a sword covers every sword of that kind. */
    private boolean lists(ItemResource item) {
        return this.filter.hasAnyMatching(stack -> !stack.isEmpty() && item.is(stack.getItem()));
    }

    public ConnectorMenu createMenu(int containerId, Inventory inventory) {
        return new ConnectorMenu(containerId, inventory, this.filter, this.settings);
    }

    void save(ValueOutput output) {
        ContainerHelper.saveAllItems(output, this.filter.getItems());
        output.putInt("mode", this.mode.ordinal());
        output.putInt("priority", this.priority);
    }

    void load(ValueInput input) {
        this.filter.getItems().clear();
        ContainerHelper.loadAllItems(input, this.filter.getItems());
        this.mode = Mode.byIndex(input.getIntOr("mode", 0));
        this.priority = Mth.clamp(input.getIntOr("priority", 0), -MAX_PRIORITY, MAX_PRIORITY);
    }
}
