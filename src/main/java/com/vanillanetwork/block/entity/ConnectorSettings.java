package com.vanillanetwork.block.entity;

import com.vanillanetwork.block.ConnectorType;
import com.vanillanetwork.menu.ConnectorMenu;
import com.vanillanetwork.network.StoredItem;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** The type of one connector, and which items it handles. The terminals can always take everything. */
public final class ConnectorSettings {
    public static final int FILTER_SIZE = 9;
    public static final int MAX_PRIORITY = 9;
    public static final int MAX_STOCK = 9999;
    public static final int DATA_MODE = 0;
    public static final int DATA_PRIORITY = 1;
    public static final int DATA_STOCK = 2;
    public static final int DATA_STATUS = 3;
    public static final int DATA_UPGRADED = 4;
    public static final int DATA_SIZE = 5;

    public enum Mode {
        /** Only listed items; anything if nothing is listed. */
        ONLY,
        /** Anything except listed items. */
        EXCEPT,
        /** Nothing at all. */
        NOTHING;

        /** Tolerates unknown values, which an edited or newer world could contain. */
        public static Mode byIndex(int index) {
            return values()[Mth.clamp(index, 0, values().length - 1)];
        }
    }

    private final Runnable onChange;
    private final Predicate<Player> stillValid;
    private final Supplier<List<StoredItem>> storedItems;
    /** Holds copies that only show which items are listed. They are never given to anyone. */
    private final SimpleContainer filter = this.copies(FILTER_SIZE);
    /** What a machine makes of the listed items, for a crafter connector that is not on a Crafter. Also a copy. */
    private final SimpleContainer result = this.copies(1);
    private ConnectorType type = ConnectorType.STORAGE;
    private Mode mode = Mode.ONLY;
    private int priority;

    private int stock = 16;
    private boolean upgraded;
    private CrafterStatus status = CrafterStatus.NO_RECIPE;

    /** Everything but the filter, kept in step with the screen of whoever has it open. */
    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_MODE -> ConnectorSettings.this.mode.ordinal();
                case DATA_PRIORITY -> ConnectorSettings.this.priority;
                case DATA_STOCK -> ConnectorSettings.this.stock;
                case DATA_STATUS -> ConnectorSettings.this.status.ordinal();
                case DATA_UPGRADED -> ConnectorSettings.this.upgraded ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case DATA_MODE -> ConnectorSettings.this.mode = Mode.byIndex(value);
                case DATA_PRIORITY -> ConnectorSettings.this.priority = Mth.clamp(value, -MAX_PRIORITY, MAX_PRIORITY);
                case DATA_STOCK -> ConnectorSettings.this.stock = Mth.clamp(value, 0, MAX_STOCK);
                default -> {}
            }
            ConnectorSettings.this.onChange.run();
        }

        @Override
        public int getCount() {
            return DATA_SIZE;
        }
    };

    /**
     * @param onChange   called after every change, to save it
     * @param stillValid whether a player may keep the settings open
     * @param storedItems everything in the network
     */
    ConnectorSettings(Runnable onChange, Predicate<Player> stillValid, Supplier<List<StoredItem>> storedItems) {
        this.onChange = onChange;
        this.stillValid = stillValid;
        this.storedItems = storedItems;
    }

    private SimpleContainer copies(int size) {
        return new SimpleContainer(size) {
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
    }

    public ConnectorType type() {
        return this.type;
    }

    void setType(ConnectorType type) {
        this.type = type;
    }

    /** Containers with a higher priority are filled first. */
    public int priority() {
        return this.priority;
    }

    /** Whether items of this kind may go through, into the container or out of it for an import connector. */
    public boolean allows(ItemResource item) {
        return switch (this.mode) {
            case ONLY -> this.filter.isEmpty() || this.lists(item);
            case EXCEPT -> !this.lists(item);
            case NOTHING -> false;
        };
    }

    /** The listed items. For an export connector, the size of each stack is how many to keep in the container. */
    public List<ItemStack> listed() {
        return this.filter.getItems().stream().filter(stack -> !stack.isEmpty()).toList();
    }

    /** The nine slots of a crafter connector's recipe, empty ones included. */
    public List<ItemStack> recipe() {
        return List.copyOf(this.filter.getItems());
    }

    /** How many of its result a crafter connector keeps. */
    public int stock() {
        return this.stock;
    }

    /** Whether a crafter connector triggers the Crafter itself, instead of waiting for redstone. */
    public boolean isUpgraded() {
        return this.upgraded;
    }

    void setUpgraded(boolean upgraded) {
        this.upgraded = upgraded;
    }

    void setStatus(CrafterStatus status) {
        this.status = status;
    }

    public List<StoredItem> storedItems() {
        return this.storedItems.get();
    }

    /** What a machine makes of the listed items. */
    public Container result() {
        return this.result;
    }

    public Container filter() {
        return this.filter;
    }

    public ContainerData data() {
        return this.data;
    }

    /** Whether this connector was set up specifically for the item. */
    public boolean isMeantFor(ItemResource item) {
        return this.mode == Mode.ONLY && this.lists(item);
    }

    /** Ignores damage, names and enchantments, so listing a sword covers every sword of that kind. */
    private boolean lists(ItemResource item) {
        return this.filter.hasAnyMatching(stack -> !stack.isEmpty() && item.is(stack.getItem()));
    }

    public ConnectorMenu createMenu(int containerId, Inventory inventory, boolean processing) {
        return new ConnectorMenu(containerId, inventory, this, processing);
    }

    void save(ValueOutput output) {
        output.putString("type", this.type.getSerializedName());
        ContainerHelper.saveAllItems(output, this.filter.getItems());
        output.putInt("mode", this.mode.ordinal());
        output.putInt("priority", this.priority);
        output.putInt("stock", this.stock);
        output.putBoolean("upgraded", this.upgraded);
        ItemStack result = this.result.getItem(0);
        output.storeNullable("result", ItemStack.CODEC, result.isEmpty() ? null : result);
    }

    void load(ValueInput input) {
        // Missing in versions before 0.3.0, which had only one type.
        this.type = ConnectorType.CODEC.byName(input.getStringOr("type", ""), ConnectorType.STORAGE);
        this.filter.getItems().clear();
        ContainerHelper.loadAllItems(input, this.filter.getItems());
        this.mode = Mode.byIndex(input.getIntOr("mode", 0));
        this.priority = Mth.clamp(input.getIntOr("priority", 0), -MAX_PRIORITY, MAX_PRIORITY);
        this.stock = Mth.clamp(input.getIntOr("stock", 16), 0, MAX_STOCK);
        this.upgraded = input.getBooleanOr("upgraded", false);
        this.result.getItems().set(0, input.read("result", ItemStack.CODEC).orElse(ItemStack.EMPTY));
    }
}
