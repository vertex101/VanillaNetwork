package com.vanillanetwork.block;

import com.vanillanetwork.block.entity.FacadeBlockEntity;
import com.vanillanetwork.network.NetworkNode;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** A cable in the shape of a full block, which can take on the look of another block to hide in a wall. */
public class FacadeCableBlock extends Block implements EntityBlock, NetworkNode {
    public FacadeCableBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public boolean canConnect(BlockState state, Direction side) {
        return true;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FacadeBlockEntity(pos, state);
    }

    /** Copies the look of the held block. Once it has a look, blocks can be placed against it like anywhere else. */
    @Override
    protected InteractionResult useItemOn(
            ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (player.mayBuild() && level.getBlockEntity(pos) instanceof FacadeBlockEntity facade && facade.look() == null) {
            BlockState look = lookOf(stack, level, player, hand, hitResult);
            if (look != null) {
                facade.setLook(look);
                BlockSoundSet sounds = look.getSounds(level);
                sounds.placeSound().ifPresent(sound ->
                        level.playSound(player, pos, sound, SoundSource.BLOCKS, (sounds.volume() + 1.0F) / 2.0F, sounds.pitch() * 0.8F));
                return InteractionResult.SUCCESS;
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    /** What the held block would look like if placed here, or null if it cannot be used. */
    private static @Nullable BlockState lookOf(ItemStack stack, Level level, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (!(stack.getItem() instanceof BlockItem item) || item.getBlock() instanceof NetworkNode) {
            return null;
        }
        BlockState look = item.getBlock().getStateForPlacement(new BlockPlaceContext(level, player, hand, stack, hitResult));
        if (look == null) {
            look = item.getBlock().defaultBlockState();
        }
        // This block hides the sides of its neighbours, so anything with gaps would show holes in the world.
        return look.isSolidRender() && look.getRenderShape() == RenderShape.MODEL ? look : null;
    }

    /** Sneaking with empty hands removes the look. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (player.isSecondaryUseActive() && player.mayBuild() && player.getMainHandItem().isEmpty()
                && level.getBlockEntity(pos) instanceof FacadeBlockEntity facade && facade.look() != null) {
            facade.setLook(null);
            SoundEvents.COPPER.hitSound().ifPresent(sound -> level.playSound(player, pos, sound, SoundSource.BLOCKS));
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public Optional<ResourceKey<BlockSoundSet>> getSounds(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        return level.getBlockEntity(pos) instanceof FacadeBlockEntity facade && facade.look() != null
                ? facade.look().getSounds() : super.getSounds(state, level, pos, entity);
    }

    /** Lets connected textures of other mods treat this as the block it looks like. */
    @Override
    public BlockState getAppearance(BlockState state, BlockAndLightGetter level, BlockPos pos, Direction side,
            @Nullable BlockState queryState, @Nullable BlockPos queryPos) {
        BlockState look = level.getModelData(pos).get(FacadeBlockEntity.LOOK);
        return look == null ? state : look;
    }
}
