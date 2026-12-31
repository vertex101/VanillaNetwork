package com.vanillanetwork.client;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.vanillanetwork.block.entity.FacadeBlockEntity;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import org.jspecify.annotations.Nullable;

/** Draws a facade cable as the block it looks like, or as itself if it has no look. */
public class FacadeModel implements DynamicBlockStateModel {
    /** More than any block in the game uses. */
    private static final int TINT_LAYERS = 8;

    private final BlockStateModel plain;

    private FacadeModel(BlockStateModel plain) {
        this.plain = plain;
    }

    private static @Nullable BlockState look(BlockAndTintGetter level, BlockPos pos) {
        return level.getModelData(pos).get(FacadeBlockEntity.LOOK);
    }

    private BlockStateModel select(@Nullable BlockState look) {
        return look == null ? this.plain : Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(look);
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        BlockState look = look(level, pos);
        this.select(look).collectParts(level, pos, look == null ? state : look, random, parts);
    }

    @Override
    public @Nullable Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        BlockState look = look(level, pos);
        return this.select(look).createGeometryKey(level, pos, look == null ? state : look, random);
    }

    @Override
    public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        BlockState look = look(level, pos);
        return this.select(look).particleMaterial(level, pos, look == null ? state : look);
    }

    @Override
    public @BakedQuad.MaterialFlags int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        BlockState look = look(level, pos);
        return this.select(look).materialFlags(level, pos, look == null ? state : look);
    }

    @Override
    public Material.Baked particleMaterial() {
        return this.plain.particleMaterial();
    }

    @Override
    public @BakedQuad.MaterialFlags int materialFlags() {
        return this.plain.materialFlags();
    }

    /** Colors such as those of grass, which depend on the block it looks like. */
    static List<BlockTintSource> tintSources() {
        return IntStream.range(0, TINT_LAYERS).<BlockTintSource>mapToObj(LookTint::new).toList();
    }

    private record LookTint(int layer) implements BlockTintSource {
        private static final int NONE = -1;

        @Override
        public int color(BlockState state) {
            return NONE;
        }

        @Override
        public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
            BlockState look = look(level, pos);
            BlockTintSource source = this.source(look);
            return source == null ? NONE : source.colorInWorld(look, level, pos);
        }

        @Override
        public int colorAsTerrainParticle(BlockState state, BlockAndTintGetter level, BlockPos pos) {
            BlockState look = look(level, pos);
            BlockTintSource source = this.source(look);
            return source == null ? NONE : source.colorAsTerrainParticle(look, level, pos);
        }

        private @Nullable BlockTintSource source(@Nullable BlockState look) {
            return look == null ? null : Minecraft.getInstance().getBlockColors().getTintSource(look, this.layer);
        }
    }

    public record Unbaked(BlockStateModel.Unbaked plain) implements CustomUnbakedBlockStateModel {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                BlockStateModel.Unbaked.CODEC.fieldOf("plain").forGetter(Unbaked::plain)).apply(instance, Unbaked::new));

        @Override
        public BlockStateModel bake(ModelBaker baker) {
            return new FacadeModel(this.plain.bake(baker));
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
            this.plain.resolveDependencies(resolver);
        }

        @Override
        public MapCodec<Unbaked> codec() {
            return MAP_CODEC;
        }
    }
}
