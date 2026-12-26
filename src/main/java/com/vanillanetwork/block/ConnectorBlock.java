package com.vanillanetwork.block;

import com.vanillanetwork.block.entity.ConnectorBlockEntity;
import com.vanillanetwork.network.NetworkNode;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Flat panel that sits against a container, with room for the cable in the same block. FACING points
 * away from the container. The cable part only shows once something is linked, and links on every
 * side except the container's.
 */
public class ConnectorBlock extends LinkingBlock implements EntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;

    private final Function<BlockState, VoxelShape> shapes = this.makeShapes();

    public ConnectorBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(FACING, Direction.UP));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ConnectorBlockEntity(pos, state);
    }

    /** Lets players build onto a connector without sneaking. */
    @Override
    protected InteractionResult useItemOn(
            ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        return stack.getItem() instanceof BlockItem item && item.getBlock() instanceof NetworkNode
                ? InteractionResult.PASS
                : super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ConnectorBlockEntity connector) {
            player.openMenu(connector);
        }
        return InteractionResult.SUCCESS;
    }

    private Function<BlockState, VoxelShape> makeShapes() {
        Map<Direction, VoxelShape> panels = Shapes.rotateAll(Block.boxZ(12.0, 14.0, 16.0));
        Map<Direction, VoxelShape> stems = Shapes.rotateAll(Block.boxZ(CABLE_SIZE, 6.0, 14.0));
        Map<Direction, VoxelShape> arms = Shapes.rotateAll(Block.boxZ(CABLE_SIZE, 0.0, 6.0));
        return this.getShapeForEachState(state -> {
            VoxelShape shape = panels.get(state.getValue(FACING));
            for (Direction direction : Direction.values()) {
                if (state.getValue(PROPERTY_BY_DIRECTION.get(direction))) {
                    shape = Shapes.or(shape, stems.get(state.getValue(FACING)), arms.get(direction));
                }
            }
            return shape;
        });
    }

    @Override
    public boolean canConnect(BlockState state, Direction side) {
        return side != state.getValue(FACING).getOpposite();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shapes.apply(state);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = this.defaultBlockState().setValue(FACING, context.getClickedFace());
        return this.withLinks(state, context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING);
    }
}
