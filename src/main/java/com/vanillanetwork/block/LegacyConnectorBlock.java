package com.vanillanetwork.block;

import com.vanillanetwork.block.entity.ConnectorBlockEntity;
import com.vanillanetwork.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * The connector of versions 0.1.x, which had room for only one panel. It exists only in worlds from those
 * versions, and turns into a {@link ConnectorBlock} soon after its chunk loads. FACING points away from the container.
 */
public class LegacyConnectorBlock extends LinkingBlock implements EntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;

    public LegacyConnectorBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(FACING, Direction.UP));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ConnectorBlockEntity(pos, state);
    }

    @Override
    public boolean canConnect(BlockState state, Direction side) {
        return side != state.getValue(FACING).getOpposite();
    }

    @Override
    public List<Direction> connectorSides(BlockState state) {
        return List.of(state.getValue(FACING).getOpposite());
    }

    /** Scheduled by the block entity. The new block keeps that block entity, and with it the settings. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        ConnectorBlock connector = ModBlocks.CONNECTOR.get();
        level.setBlockAndUpdate(pos, connector.withLinks(connector.attachedTo(state.getValue(FACING).getOpposite()), level, pos));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING);
    }
}
