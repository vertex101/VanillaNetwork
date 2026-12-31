package com.vanillanetwork.block.entity;

import com.vanillanetwork.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;
import org.jspecify.annotations.Nullable;

/** Remembers which block a facade cable looks like. */
public class FacadeBlockEntity extends BlockEntity {
    /** Tells the block's model what to look like. */
    public static final ModelProperty<BlockState> LOOK = new ModelProperty<>();

    private @Nullable BlockState look;

    public FacadeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.FACADE_ENTITY.get(), pos, state);
    }

    public @Nullable BlockState look() {
        return this.look;
    }

    /** @param look the block to look like, or null for the plain facade */
    public void setLook(@Nullable BlockState look) {
        this.look = look;
        this.setChanged();
        this.updateModel();
    }

    /** On the server this sends the look to players; on the client it draws the block again. */
    private void updateModel() {
        if (this.level != null) {
            this.requestModelDataUpdate();
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("look", BlockState.CODEC, this.look);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        // The block may come from a mod that has been removed.
        this.look = input.read("look", BlockState.CODEC).filter(state -> !state.isAir()).orElse(null);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveCustomOnly(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ValueInput input) {
        super.onDataPacket(connection, input);
        this.updateModel();
    }

    @Override
    public ModelData getModelData() {
        return this.look == null ? ModelData.EMPTY : ModelData.of(LOOK, this.look);
    }
}
