package com.vanillanetwork.block.entity;

import com.vanillanetwork.block.LegacyConnectorBlock;
import com.vanillanetwork.registry.ModBlocks;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Remembers the settings of every connector in the block. */
public class ConnectorBlockEntity extends BlockEntity {
    private final Map<Direction, ConnectorSettings> settings = new EnumMap<>(Direction.class);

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
                player -> this.settings.containsKey(side) && Container.stillValidBlockEntity(this, player));
    }

    /** Called when the connector on this side is removed. */
    public void forget(Direction side) {
        this.settings.remove(side);
        this.setChanged();
    }

    public void open(Player player, Direction side) {
        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, user) -> this.settings(side).createMenu(containerId, inventory),
                Component.translatable("container.vanillanetwork.connector")));
    }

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
}
