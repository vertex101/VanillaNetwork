package com.vanillanetwork.block.entity;

import com.vanillanetwork.block.ConnectorType;
import com.vanillanetwork.block.LegacyConnectorBlock;
import com.vanillanetwork.network.CrafterFeeder;
import com.vanillanetwork.network.ItemMover;
import com.vanillanetwork.network.NetworkNode;
import com.vanillanetwork.network.ProcessFeeder;
import com.vanillanetwork.network.StorageNetwork;
import com.vanillanetwork.registry.ModBlocks;
import com.vanillanetwork.registry.ModItems;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;
import org.jspecify.annotations.Nullable;

/** Remembers the type and settings of every connector in the block, and moves items for those that need it. */
public class ConnectorBlockEntity extends BlockEntity {
    /** Tells the block's model what the connector on each side looks like. */
    public static final ModelProperty<Map<Direction, String>> LOOKS = new ModelProperty<>();
    /** The same as a hopper. */
    private static final int MOVE_TICKS = 8;
    /** How long to wait when there was nothing to move, and how long a scanned network is used. */
    private static final int IDLE_TICKS = 20;

    private final Map<Direction, ConnectorSettings> settings = new EnumMap<>(Direction.class);
    private final Map<Direction, Integer> cooldowns = new EnumMap<>(Direction.class);
    private @Nullable StorageNetwork network;
    private long networkTime;

    public ConnectorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.CONNECTOR_ENTITY.get(), pos, state);
    }

    /** The settings of the connector on the given side. */
    public ConnectorSettings settings(Direction side) {
        return this.settings.computeIfAbsent(side, this::createSettings);
    }

    private ConnectorSettings createSettings(Direction side) {
        // Forgotten settings are no longer in the map, which closes them for anyone who has them open.
        return new ConnectorSettings(this::setChanged,
                player -> this.settings.containsKey(side) && Container.stillValidBlockEntity(this, player),
                () -> this.network().countItems(this.level));
    }

    public ConnectorType type(Direction side) {
        ConnectorSettings settings = this.settings.get(side);
        return settings == null ? ConnectorType.STORAGE : settings.type();
    }

    public void setType(Direction side, ConnectorType type) {
        this.settings(side).setType(type);
        this.typesChanged();
    }

    /** Whether a crafter connector on this side describes what a machine does, since it is not on a Crafter. */
    public boolean isProcessing(Direction side) {
        return this.type(side) == ConnectorType.CRAFTER && this.level != null
                && !(this.level.getBlockState(this.worldPosition.relative(side)).getBlock() instanceof CrafterBlock);
    }

    /** Lets a crafter connector trigger its Crafter. Returns false if there is nothing to upgrade. */
    public boolean upgrade(Direction side) {
        ConnectorSettings settings = this.settings(side);
        if (settings.type() != ConnectorType.CRAFTER || settings.isUpgraded() || this.isProcessing(side)) {
            return false;
        }
        settings.setUpgraded(true);
        this.typesChanged();
        return true;
    }

    /** Everything a player gets back for the connector on this side. */
    public List<ItemStack> drops(Direction side) {
        ItemStack connector = new ItemStack(this.type(side).item());
        return this.settings(side).isUpgraded() ? List.of(connector, new ItemStack(ModItems.REDSTONE_UPGRADE.get())) : List.of(connector);
    }

    /** Called when the connector on this side is removed. */
    public void forget(Direction side) {
        this.settings.remove(side);
        this.cooldowns.remove(side);
        this.typesChanged();
    }

    private void typesChanged() {
        this.setChanged();
        this.updateModel();
    }

    /** On the server this sends the types to players; on the client it draws the block again. */
    private void updateModel() {
        if (this.level != null) {
            this.requestModelDataUpdate();
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public void open(Player player, Direction side) {
        ConnectorType type = this.type(side);
        boolean processing = this.isProcessing(side);
        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, user) -> this.settings(side).createMenu(containerId, inventory, processing),
                Component.translatable(type.translationKey() + (processing ? ".processing" : ""))) {
            @Override
            public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
                buffer.writeEnum(type);
                buffer.writeBoolean(processing);
            }
        });
    }

    // Moving items

    public static void serverTick(Level level, BlockPos pos, BlockState state, ConnectorBlockEntity connector) {
        connector.settings.forEach((side, settings) -> {
            if (settings.type() == ConnectorType.STORAGE) {
                return;
            }
            int cooldown = connector.cooldowns.getOrDefault(side, 0) - 1;
            if (cooldown <= 0) {
                cooldown = switch (settings.type()) {
                    case IMPORT -> ItemMover.importItem(level, pos, side, settings, connector::network) ? MOVE_TICKS : IDLE_TICKS;
                    case EXPORT -> ItemMover.exportItem(level, pos, side, settings, connector::network) ? MOVE_TICKS : IDLE_TICKS;
                    case CRAFTER -> {
                        CrafterStatus status = connector.isProcessing(side)
                                ? ProcessFeeder.run(level, pos, side, settings, connector::network)
                                : CrafterFeeder.run((ServerLevel) level, pos, side, settings, connector::network);
                        settings.setStatus(status);
                        // The Crafter is done by the next move. A redstone clock should not be kept waiting either.
                        yield switch (status) {
                            case CRAFTING, NEEDS_REDSTONE, PROCESSING -> MOVE_TICKS;
                            default -> IDLE_TICKS;
                        };
                    }
                    case STORAGE -> IDLE_TICKS;
                };
            }
            connector.cooldowns.put(side, cooldown);
        });
    }

    /** The network around this block. It may be up to a second old, because large networks take time to scan. */
    private StorageNetwork network() {
        long now = this.level.getGameTime();
        if (this.network == null || now - this.networkTime >= IDLE_TICKS) {
            this.network = StorageNetwork.scan(this.level, this.worldPosition);
            this.networkTime = now;
        }
        return this.network;
    }

    // Saving and syncing

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null && !this.level.isClientSide() && this.getBlockState().getBlock() instanceof LegacyConnectorBlock block) {
            this.level.scheduleTick(this.worldPosition, block, 1);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.settings.forEach((side, settings) -> settings.save(output.child(side.getSerializedName())));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.settings.clear();
        for (Direction side : Direction.values()) {
            input.child(side.getSerializedName()).ifPresent(child -> this.settings(side).load(child));
        }
        // Versions 0.1.x had one connector per block, and saved its settings directly.
        if (this.getBlockState().getBlock() instanceof LegacyConnectorBlock && input.getInt("mode").isPresent()) {
            this.settings(this.getBlockState().getValue(LegacyConnectorBlock.FACING).getOpposite()).load(input);
        }
    }

    /** Players only need the types, to draw the block. The rest is sent when they open the settings. */
    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        CompoundTag tag = new CompoundTag();
        if (this.getBlockState().getBlock() instanceof NetworkNode node) {
            for (Direction side : node.connectorSides(this.getBlockState())) {
                CompoundTag child = new CompoundTag();
                child.putString("type", this.type(side).getSerializedName());
                child.putBoolean("upgraded", this.settings(side).isUpgraded());
                tag.put(side.getSerializedName(), child);
            }
        }
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ValueInput input) {
        super.onDataPacket(connection, input);
        this.updateModel();
    }

    @Override
    public ModelData getModelData() {
        Map<Direction, String> looks = new EnumMap<>(Direction.class);
        this.settings.forEach((side, settings) -> looks.put(side, settings.type().getSerializedName() + (settings.isUpgraded() ? "_upgraded" : "")));
        return ModelData.of(LOOKS, looks);
    }
}
