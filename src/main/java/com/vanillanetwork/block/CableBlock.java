package com.vanillanetwork.block;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** Links connectors and terminals. */
public class CableBlock extends LinkingBlock {
    public CableBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public boolean canConnect(BlockState state, Direction side) {
        return true;
    }

    /** A connector can be added to a cable that is already placed. */
    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return ConnectorBlock.canAddConnector(context) || super.canBeReplaced(state, context);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.withLinks(this.defaultBlockState(), context.getLevel(), context.getClickedPos());
    }
}
