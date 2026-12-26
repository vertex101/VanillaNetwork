package com.vanillanetwork.block.entity;

import com.vanillanetwork.menu.ConnectorMenu;
import com.vanillanetwork.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** Remembers which items may be stored through a connector. Taking items out is never restricted. */
public class ConnectorBlockEntity extends BlockEntity implements MenuProvider {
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

    /** Holds copies that only show which items are listed. They are never given to anyone. */
    private final SimpleContainer filter = new SimpleContainer(FILTER_SIZE) {
        @Override
        public void setChanged() {
            super.setChanged();
            ConnectorBlockEntity.this.setChanged();
        }

        @Override
        public boolean stillValid(Player player) {
            return Container.stillValidBlockEntity(ConnectorBlockEntity.this, player);
        }
    };
    private Mode mode = Mode.ONLY;
    private int priority;

    /** Mode and priority, kept in step with the screen of whoever has it open. */
    private final ContainerData settings = new ContainerData() {
        @Override
        public int get(int index) {
            return index == 0 ? ConnectorBlockEntity.this.mode.ordinal() : ConnectorBlockEntity.this.priority;
        }

        @Override
        public void set(int index, int value) {
            if (index == 0) {
                ConnectorBlockEntity.this.mode = Mode.byIndex(value);
            } else {
                ConnectorBlockEntity.this.priority = Mth.clamp(value, -MAX_PRIORITY, MAX_PRIORITY);
            }
            ConnectorBlockEntity.this.setChanged();
        }

        @Override
        public int getCount() {
            return 2;
        }
    };

    public ConnectorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.CONNECTOR_ENTITY.get(), pos, state);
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

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.filter.getItems());
        output.putInt("mode", this.mode.ordinal());
        output.putInt("priority", this.priority);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.filter.getItems().clear();
        ContainerHelper.loadAllItems(input, this.filter.getItems());
        this.mode = Mode.byIndex(input.getIntOr("mode", 0));
        this.priority = Mth.clamp(input.getIntOr("priority", 0), -MAX_PRIORITY, MAX_PRIORITY);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.vanillanetwork.connector");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new ConnectorMenu(containerId, inventory, this.filter, this.settings);
    }
}
