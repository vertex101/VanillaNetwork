package com.vanillanetwork.menu;

import com.vanillanetwork.VanillaNetwork;
import com.vanillanetwork.block.entity.ConnectorSettings;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * Asks the server to set what a crafter connector on a machine sends, and what the machine makes of it.
 *
 * @param options the acceptable items for each ingredient
 * @param amounts how many of each ingredient are needed
 */
public record ProcessRecipePayload(int containerId, List<List<ItemResource>> options, List<Integer> amounts, ItemStack result)
        implements CustomPacketPayload {
    public static final Type<ProcessRecipePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(VanillaNetwork.MOD_ID, "process_recipe"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ProcessRecipePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ProcessRecipePayload::containerId,
            ItemResource.STREAM_CODEC.apply(ByteBufCodecs.list(FillGridPayload.MAX_OPTIONS)).apply(ByteBufCodecs.list(ConnectorSettings.FILTER_SIZE)),
            ProcessRecipePayload::options,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(ConnectorSettings.FILTER_SIZE)), ProcessRecipePayload::amounts,
            ItemStack.STREAM_CODEC, ProcessRecipePayload::result,
            ProcessRecipePayload::new);

    @Override
    public Type<ProcessRecipePayload> type() {
        return TYPE;
    }
}
