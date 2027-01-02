package com.vanillanetwork.block;

import com.vanillanetwork.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;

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

    /** Swaps the cable for the held facade cable, so that an existing network can be hidden without breaking it. */
    @Override
    protected InteractionResult useItemOn(
            ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        BlockState facade = ModBlocks.FACADE_CABLE.get().defaultBlockState();
        if (!stack.is(ModBlocks.FACADE_CABLE.asItem()) || !player.mayBuild()
                || !level.isUnobstructed(facade, pos, CollisionContext.of(player))) {
            return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
        }
        level.setBlock(pos, facade, Block.UPDATE_ALL_IMMEDIATE);
        SoundEvents.COPPER.placeSound().ifPresent(sound -> level.playSound(player, pos, sound, SoundSource.BLOCKS));
        if (!level.isClientSide() && !player.hasInfiniteMaterials()) {
            stack.shrink(1);
            player.getInventory().placeItemBackInInventory(new ItemStack(this), Prediction.SERVER_ONLY);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.withLinks(this.defaultBlockState(), context.getLevel(), context.getClickedPos());
    }
}
