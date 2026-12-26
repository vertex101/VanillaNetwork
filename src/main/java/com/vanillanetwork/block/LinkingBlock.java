package com.vanillanetwork.block;

import com.vanillanetwork.network.NetworkNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** A network block that grows a cable arm towards each neighbour it is linked to. */
public abstract class LinkingBlock extends PipeBlock implements NetworkNode {
    protected static final float CABLE_SIZE = 4.0F;

    protected LinkingBlock(BlockBehaviour.Properties properties) {
        super(CABLE_SIZE, properties);
        BlockState state = this.defaultBlockState();
        for (BooleanProperty property : PROPERTY_BY_DIRECTION.values()) {
            state = state.setValue(property, false);
        }
        this.registerDefaultState(state);
    }

    /** Sets every arm to match the current neighbours. */
    protected BlockState withLinks(BlockState state, BlockGetter level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            state = this.withLink(state, direction, level.getBlockState(pos.relative(direction)));
        }
        return state;
    }

    private BlockState withLink(BlockState state, Direction direction, BlockState neighbour) {
        boolean linked = this.canConnect(state, direction) && NetworkNode.accepts(neighbour, direction.getOpposite());
        return state.setValue(PROPERTY_BY_DIRECTION.get(direction), linked);
    }

    @Override
    protected BlockState updateShape(
            BlockState state,
            LevelReader level,
            ScheduledTickAccess ticks,
            BlockPos pos,
            Direction directionToNeighbour,
            BlockPos neighbourPos,
            BlockState neighbourState,
            RandomSource random) {
        return this.withLink(state, directionToNeighbour, neighbourState);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN);
    }
}
