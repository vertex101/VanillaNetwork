package com.vanillanetwork.block;

import com.vanillanetwork.VanillaNetwork;
import com.vanillanetwork.block.entity.ConnectorBlockEntity;
import com.vanillanetwork.network.NetworkNode;
import com.vanillanetwork.registry.ModBlocks;
import com.vanillanetwork.registry.ModItems;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jspecify.annotations.Nullable;

/**
 * One block with a connector on one or more of its sides, and cable on the others. Each connector is a flat
 * panel against the container on its side. The cable part only shows once there is something to join.
 */
public class ConnectorBlock extends Block implements EntityBlock, NetworkNode {
    public static final Map<Direction, EnumProperty<ConnectorSide>> SIDES = sideProperties();
    /** Whether a cable was here first. It is given back once the connectors are gone. */
    public static final BooleanProperty CABLE = BooleanProperty.create("cable");

    private static final Identifier CONNECTOR_DROPS = Identifier.fromNamespaceAndPath(VanillaNetwork.MOD_ID, "connectors");
    private static final double PANEL_THICKNESS = 2.0 / 16.0;
    private static final double PANEL_RADIUS = 6.0 / 16.0;
    private static final double CABLE_RADIUS = 2.0 / 16.0;
    /** Hits land exactly on surfaces, so leave room for rounding. */
    private static final double TOLERANCE = 1.0E-3;

    private final Function<BlockState, VoxelShape> shapes;

    public ConnectorBlock(BlockBehaviour.Properties properties) {
        super(properties);
        BlockState state = this.defaultBlockState().setValue(CABLE, false);
        for (EnumProperty<ConnectorSide> property : SIDES.values()) {
            state = state.setValue(property, ConnectorSide.NONE);
        }
        this.registerDefaultState(state.setValue(SIDES.get(Direction.DOWN), ConnectorSide.CONNECTOR));
        this.shapes = this.makeShapes();
    }

    private static Map<Direction, EnumProperty<ConnectorSide>> sideProperties() {
        Map<Direction, EnumProperty<ConnectorSide>> properties = new EnumMap<>(Direction.class);
        for (Direction side : Direction.values()) {
            properties.put(side, EnumProperty.create(side.getSerializedName(), ConnectorSide.class));
        }
        return properties;
    }

    /** A single connector, with its panel on the given side. */
    public BlockState attachedTo(Direction side) {
        return this.defaultBlockState()
                .setValue(SIDES.get(Direction.DOWN), ConnectorSide.NONE)
                .setValue(SIDES.get(side), ConnectorSide.CONNECTOR);
    }

    @Override
    public List<Direction> connectorSides(BlockState state) {
        return Arrays.stream(Direction.values()).filter(side -> hasConnector(state, side)).toList();
    }

    public static boolean hasConnector(BlockState state, Direction side) {
        return state.getValue(SIDES.get(side)) == ConnectorSide.CONNECTOR;
    }

    @Override
    public boolean canConnect(BlockState state, Direction side) {
        return !hasConnector(state, side);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ConnectorBlockEntity(pos, state);
    }

    /** Keeps the settings when a connector from an older version is converted. */
    @Override
    protected boolean shouldChangedStateKeepBlockEntity(BlockState oldState) {
        return oldState.is(ModBlocks.LEGACY_CONNECTOR.get());
    }

    // Links

    /** Sets every side without a connector to match the current neighbours. */
    BlockState withLinks(BlockState state, BlockGetter level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            state = this.withLink(state, side, level.getBlockState(pos.relative(side)));
        }
        return state;
    }

    private BlockState withLink(BlockState state, Direction side, BlockState neighbour) {
        if (hasConnector(state, side)) {
            return state;
        }
        return state.setValue(SIDES.get(side), NetworkNode.accepts(neighbour, side.getOpposite()) ? ConnectorSide.CABLE : ConnectorSide.NONE);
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

    // Placing

    /** Adds the connector to the cable or connectors already here, if any. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction side = sideForPlacement(context);
        if (side == null) {
            return null;
        }
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState existing = level.getBlockState(pos);
        BlockState state = existing.is(this)
                ? existing.setValue(SIDES.get(side), ConnectorSide.CONNECTOR)
                : this.attachedTo(side).setValue(CABLE, existing.getBlock() instanceof CableBlock);
        return this.withLinks(state, level, pos);
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return canAddConnector(context);
    }

    /** Whether the player is placing a connector that fits into the cable or connectors at the clicked position. */
    static boolean canAddConnector(BlockPlaceContext context) {
        return context.getItemInHand().getItem() instanceof ConnectorItem && sideForPlacement(context) != null;
    }

    /** The side a new connector goes on, or null if there is no sensible one. */
    private static @Nullable Direction sideForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        Direction face = context.getClickedFace();

        // Clicking a container, or any other ordinary block, always means that block.
        Direction clicked = face.getOpposite();
        if (!context.replacingClickedOnBlock() && !isNode(level, pos.relative(clicked))) {
            return isFree(state, clicked) ? clicked : null;
        }

        // Clicking the cable itself: take the container closest to where the player pointed.
        Vec3 offset = context.getClickLocation().subtract(Vec3.atCenterOf(pos));
        Direction best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (Direction side : Direction.values()) {
            double score = offset.dot(side.getUnitVec3()) + (side == face ? 0.01 : 0.0);
            if (score > bestScore && isFree(state, side)
                    && level.getCapability(Capabilities.Item.BLOCK, pos.relative(side), side.getOpposite()) != null) {
                best = side;
                bestScore = score;
            }
        }
        if (best != null) {
            return best;
        }
        return isFree(state, face) && !isNode(level, pos.relative(face)) ? face : null;
    }

    private static boolean isFree(BlockState state, Direction side) {
        return !(state.getBlock() instanceof ConnectorBlock) || !hasConnector(state, side);
    }

    private static boolean isNode(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof NetworkNode;
    }

    // Using and breaking single connectors

    /** Lets players build onto a connector without sneaking, and upgrade one. */
    @Override
    protected InteractionResult useItemOn(
            ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (stack.is(ModItems.REDSTONE_UPGRADE.get())) {
            Direction side = this.clickedConnector(state, pos, hitResult);
            if (side != null && level.getBlockEntity(pos) instanceof ConnectorBlockEntity connector && connector.upgrade(side)) {
                stack.consume(1, player);
                SoundEvents.COPPER.placeSound().ifPresent(sound -> level.playSound(player, pos, sound, SoundSource.BLOCKS));
                return InteractionResult.SUCCESS;
            }
        }
        return stack.getItem() instanceof BlockItem item && item.getBlock() instanceof NetworkNode
                ? InteractionResult.PASS
                : super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        Direction side = this.clickedConnector(state, pos, hitResult);
        if (side == null) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ConnectorBlockEntity connector) {
            connector.open(player, side);
        }
        return InteractionResult.SUCCESS;
    }

    /** The connector a click is meant for. With only one in the block, that is always the one. */
    private @Nullable Direction clickedConnector(BlockState state, BlockPos pos, BlockHitResult hitResult) {
        Direction side = this.connectorAt(state, hitResult.getLocation().subtract(Vec3.atLowerCornerOf(pos)));
        List<Direction> sides = this.connectorSides(state);
        return side == null && sides.size() == 1 ? sides.getFirst() : side;
    }

    /** The connector whose panel, or the piece of cable leading to it, is at this position within the block. */
    private @Nullable Direction connectorAt(BlockState state, Vec3 position) {
        Vec3 offset = position.subtract(0.5, 0.5, 0.5);
        for (Direction side : this.connectorSides(state)) {
            double towards = offset.dot(side.getUnitVec3());
            double sideways = 0.0;
            for (Direction.Axis axis : Direction.Axis.values()) {
                if (axis != side.getAxis()) {
                    sideways = Math.max(sideways, Math.abs(offset.get(axis)));
                }
            }
            boolean onPanel = towards >= 0.5 - PANEL_THICKNESS - TOLERANCE && sideways <= PANEL_RADIUS + TOLERANCE;
            boolean onStem = towards > CABLE_RADIUS + TOLERANCE && sideways <= CABLE_RADIUS + TOLERANCE;
            if (onPanel || onStem) {
                return side;
            }
        }
        return null;
    }

    /** Breaks only the connector the player looks at, if that leaves something. Otherwise everything goes. */
    @Override
    public boolean onDestroyedByPlayer(
            BlockState state, Level level, BlockPos pos, Player player, ItemStack toolStack, boolean willHarvest, FluidState fluid) {
        Direction side = this.targetedConnector(state, pos, player);
        boolean isLast = this.connectorSides(state).size() == 1;
        if (side == null || isLast && !state.getValue(CABLE)) {
            return super.onDestroyedByPlayer(state, level, pos, player, toolStack, willHarvest, fluid);
        }

        BlockState remaining = isLast
                ? ModBlocks.CABLE.get().withLinks(ModBlocks.CABLE.get().defaultBlockState(), level, pos)
                : this.withLinks(state.setValue(SIDES.get(side), ConnectorSide.NONE), level, pos);
        List<ItemStack> drops = dropsAt(level.getBlockEntity(pos), side);
        if (level.getBlockEntity(pos) instanceof ConnectorBlockEntity connector) {
            connector.forget(side);
        }
        level.setBlock(pos, remaining, Block.UPDATE_ALL_IMMEDIATE);
        if (willHarvest) {
            drops.forEach(drop -> popResource(level, pos, drop));
        }
        // The block itself is still there, so the usual drops must not happen.
        return false;
    }

    private @Nullable Direction targetedConnector(BlockState state, BlockPos pos, Player player) {
        HitResult hit = player.pick(player.blockInteractionRange() + 1.0, 1.0F, false);
        return hit instanceof BlockHitResult blockHit && blockHit.getType() == HitResult.Type.BLOCK && blockHit.getBlockPos().equals(pos)
                ? this.connectorAt(state, hit.getLocation().subtract(Vec3.atLowerCornerOf(pos)))
                : null;
    }

    private static List<ItemStack> dropsAt(@Nullable BlockEntity blockEntity, Direction side) {
        return blockEntity instanceof ConnectorBlockEntity connector ? connector.drops(side) : List.of(new ItemStack(ConnectorType.STORAGE.item()));
    }

    private static ConnectorType typeAt(@Nullable BlockEntity blockEntity, Direction side) {
        return blockEntity instanceof ConnectorBlockEntity connector ? connector.type(side) : ConnectorType.STORAGE;
    }

    /** The loot table asks for the connectors, because only the block entity knows their types. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        BlockEntity blockEntity = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        return super.getDrops(state, params.withDynamicDrop(CONNECTOR_DROPS,
                output -> this.connectorSides(state).forEach(side -> dropsAt(blockEntity, side).forEach(output))));
    }

    /** Picking the block gives the connector the player looks at. */
    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData, Player player) {
        Direction side = this.targetedConnector(state, pos, player);
        if (side == null && this.connectorSides(state).size() == 1) {
            side = this.connectorSides(state).getFirst();
        }
        return side == null ? new ItemStack(this) : new ItemStack(typeAt(level.getBlockEntity(pos), side).item());
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlocks.CONNECTOR_ENTITY.get()) {
            return null;
        }
        return (tickingLevel, pos, tickingState, blockEntity) ->
                ConnectorBlockEntity.serverTick(tickingLevel, pos, tickingState, (ConnectorBlockEntity) blockEntity);
    }

    // Shape

    /** The middle piece of cable: always there with a cable, else only when it joins at least two sides. */
    private static boolean hasMiddle(BlockState state) {
        return state.getValue(CABLE) || SIDES.values().stream().filter(side -> state.getValue(side) != ConnectorSide.NONE).count() > 1;
    }

    private Function<BlockState, VoxelShape> makeShapes() {
        Map<Direction, VoxelShape> panels = Shapes.rotateAll(Block.boxZ(12.0, 0.0, 2.0));
        Map<Direction, VoxelShape> arms = Shapes.rotateAll(Block.boxZ(LinkingBlock.CABLE_SIZE, 0.0, 6.0));
        VoxelShape middle = Block.cube(LinkingBlock.CABLE_SIZE);
        return this.getShapeForEachState(state -> {
            boolean hasMiddle = hasMiddle(state);
            VoxelShape shape = hasMiddle ? middle : Shapes.empty();
            for (Direction side : Direction.values()) {
                ConnectorSide content = state.getValue(SIDES.get(side));
                if (content == ConnectorSide.CONNECTOR) {
                    shape = Shapes.or(shape, panels.get(side));
                }
                if (content != ConnectorSide.NONE && hasMiddle) {
                    shape = Shapes.or(shape, arms.get(side));
                }
            }
            return shape;
        });
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shapes.apply(state);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    // State

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return moveSides(state, rotation::rotate);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return moveSides(state, mirror::mirror);
    }

    private static BlockState moveSides(BlockState state, Function<Direction, Direction> move) {
        BlockState moved = state;
        for (Direction side : Direction.values()) {
            moved = moved.setValue(SIDES.get(move.apply(side)), state.getValue(SIDES.get(side)));
        }
        return moved;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        SIDES.values().forEach(builder::add);
        builder.add(CABLE);
    }
}
