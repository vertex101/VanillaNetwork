package com.vanillanetwork.menu;

import com.vanillanetwork.network.StorageNetwork;
import com.vanillanetwork.network.StoredItem;
import com.vanillanetwork.registry.ModBlocks;
import com.vanillanetwork.registry.ModMenus;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * The network's items are not slots: the server sends them as a list, and only the player's
 * own inventory uses real slots.
 */
public class TerminalMenu extends AbstractContainerMenu {
    public static final int COLUMNS = 9;
    public static final int ROWS = 6;
    /** The player's own slots come first; subclasses add theirs after. */
    protected static final int PLAYER_SLOTS = 36;
    private static final int REFRESH_TICKS = 10;

    protected final Player player;
    protected final ContainerLevelAccess access;
    private int ticksUntilRefresh;
    private @Nullable TerminalContentsPayload contents;

    /** Client side. */
    public TerminalMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, ContainerLevelAccess.NULL);
    }

    public TerminalMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
        this(ModMenus.TERMINAL.get(), containerId, inventory, access);
    }

    protected TerminalMenu(MenuType<?> type, int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(type, containerId);
        this.player = inventory.player;
        this.access = access;
        this.addStandardInventorySlots(inventory, 8, 140);
    }

    /** The block that must still be there for the screen to stay open. */
    protected Block block() {
        return ModBlocks.TERMINAL.get();
    }

    /** The latest contents, or null if the server has not sent any yet. */
    public @Nullable TerminalContentsPayload contents() {
        return this.contents;
    }

    public void setContents(TerminalContentsPayload contents) {
        this.contents = contents;
    }

    /** Reads the network again, and returns whether anything changed. */
    public boolean refresh() {
        TerminalContentsPayload latest = this.access.evaluate((level, pos) -> {
            StorageNetwork network = StorageNetwork.scan(level, pos);
            List<StoredItem> items = network.countItems(level);
            return new TerminalContentsPayload(this.containerId, network.containers().size(), items);
        }).orElse(this.contents);
        boolean changed = latest != null && !latest.equals(this.contents);
        this.contents = latest;
        return changed;
    }

    // Called every tick while the menu is open. Reading every container is not free, so do it twice a second.
    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (this.player instanceof ServerPlayer serverPlayer && --this.ticksUntilRefresh <= 0) {
            this.ticksUntilRefresh = REFRESH_TICKS;
            if (this.refresh()) {
                PacketDistributor.sendToPlayer(serverPlayer, this.contents);
            }
        }
    }

    /** Server side: carries out a click on the network's item list. */
    public void handleClick(TerminalClickPayload.Action action, @Nullable ItemResource item) {
        this.access.execute((level, pos) -> {
            StorageNetwork network = StorageNetwork.scan(level, pos);
            switch (action) {
                case TAKE_STACK, TAKE_HALF -> this.takeToCursor(level, network, item, action == TerminalClickPayload.Action.TAKE_HALF);
                case TAKE_TO_INVENTORY -> this.takeToInventory(level, network, item);
                case PUT_ALL -> store(level, network, this.getCarried(), this.getCarried().getCount());
                case PUT_ONE -> store(level, network, this.getCarried(), 1);
                case CLEAR_GRID -> this.clearGrid(level, network);
            }
        });
        this.refreshSoon();
        this.broadcastChanges();
    }

    /** Stores whatever is in the crafting grid. A plain terminal has none. */
    protected void clearGrid(Level level, StorageNetwork network) {}

    private void takeToCursor(Level level, StorageNetwork network, @Nullable ItemResource item, boolean half) {
        if (item == null || item.isEmpty() || !this.getCarried().isEmpty()) {
            return;
        }
        int amount = item.getMaxStackSize();
        if (half) {
            // Like vanilla: half of what a slot would hold, rounded up.
            long available = network.countItems(level).stream()
                    .filter(stored -> stored.resource().equals(item)).mapToLong(StoredItem::count).findFirst().orElse(0);
            amount = (int) (Math.min(available, amount) + 1) / 2;
        }
        int taken = network.extract(level, item, amount);
        if (taken > 0) {
            this.setCarried(item.toStack(taken));
        }
    }

    private void takeToInventory(Level level, StorageNetwork network, @Nullable ItemResource item) {
        if (item == null || item.isEmpty()) {
            return;
        }
        // Only take what fits, so nothing has to be put back.
        int amount = Math.min(item.getMaxStackSize(), this.roomFor(item));
        int taken = network.extract(level, item, amount);
        if (taken > 0) {
            ItemStack stack = item.toStack(taken);
            this.moveItemStackTo(stack, 0, PLAYER_SLOTS, true);
            if (!stack.isEmpty()) {
                this.player.drop(stack, false, Prediction.SERVER_ONLY);
            }
        }
    }

    /** How many more of an item the player's inventory can hold. */
    protected int roomFor(ItemResource item) {
        int room = 0;
        for (Slot slot : this.slots.subList(0, PLAYER_SLOTS)) {
            ItemStack stack = slot.getItem();
            if (stack.isEmpty()) {
                room += item.getMaxStackSize();
            } else if (item.matches(stack)) {
                room += Math.max(0, item.getMaxStackSize() - stack.getCount());
            }
        }
        return room;
    }

    /** Moves up to {@code amount} from the stack into the network, shrinking the stack by what was stored. */
    protected static void store(Level level, StorageNetwork network, ItemStack stack, int amount) {
        if (!stack.isEmpty()) {
            stack.shrink(network.insert(level, ItemResource.of(stack), Math.min(amount, stack.getCount())));
        }
    }

    protected void refreshSoon() {
        this.ticksUntilRefresh = 0;
    }

    /** Shift-click stores the stack in the network. The client waits for the server's answer. */
    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot slot = this.slots.get(slotIndex);
        if (slot.hasItem()) {
            this.access.execute((level, pos) -> {
                ItemStack stack = slot.getItem().copy();
                store(level, StorageNetwork.scan(level, pos), stack, stack.getCount());
                slot.setByPlayer(stack);
            });
            this.refreshSoon();
        }
        // Everything that fits has already moved, so there is nothing to repeat.
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(this.access, player, this.block());
    }
}
