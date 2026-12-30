package com.vanillanetwork.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.vanillanetwork.block.ConnectorType;
import com.vanillanetwork.block.entity.ConnectorBlockEntity;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;

/**
 * The panel on one side of a connector block, which looks different for each type of connector. The types are
 * in the block entity, since a block state for every combination would mean tens of thousands of them.
 */
public class ConnectorPanelModel implements DynamicBlockStateModel {
    private final Direction side;
    private final Map<ConnectorType, BlockStateModel> models;

    private ConnectorPanelModel(Direction side, Map<ConnectorType, BlockStateModel> models) {
        this.side = side;
        this.models = models;
    }

    private BlockStateModel select(BlockAndTintGetter level, BlockPos pos) {
        Map<Direction, ConnectorType> types = level.getModelData(pos).get(ConnectorBlockEntity.TYPES);
        return this.models.get(types == null ? ConnectorType.STORAGE : types.getOrDefault(this.side, ConnectorType.STORAGE));
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        this.select(level, pos).collectParts(level, pos, state, random, parts);
    }

    @Override
    public Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        return this.select(level, pos).createGeometryKey(level, pos, state, random);
    }

    @Override
    public Material.Baked particleMaterial() {
        return this.models.get(ConnectorType.STORAGE).particleMaterial();
    }

    @Override
    public @BakedQuad.MaterialFlags int materialFlags() {
        return this.models.get(ConnectorType.STORAGE).materialFlags();
    }

    public record Unbaked(Direction side, Map<ConnectorType, BlockStateModel.Unbaked> models) implements CustomUnbakedBlockStateModel {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Direction.CODEC.fieldOf("side").forGetter(Unbaked::side),
                Codec.unboundedMap(ConnectorType.CODEC, BlockStateModel.Unbaked.CODEC).fieldOf("models").forGetter(Unbaked::models))
                .apply(instance, Unbaked::new));

        @Override
        public BlockStateModel bake(ModelBaker baker) {
            Map<ConnectorType, BlockStateModel> baked = new EnumMap<>(ConnectorType.class);
            for (ConnectorType type : ConnectorType.values()) {
                BlockStateModel.Unbaked model = this.models.getOrDefault(type, this.models.get(ConnectorType.STORAGE));
                baked.put(type, model.bake(baker));
            }
            return new ConnectorPanelModel(this.side, baked);
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
            this.models.values().forEach(model -> model.resolveDependencies(resolver));
        }

        @Override
        public MapCodec<Unbaked> codec() {
            return MAP_CODEC;
        }
    }
}
