package com.vanillanetwork.menu;

import com.vanillanetwork.VanillaNetwork;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * Asks the server to lay out a recipe in the crafting grid.
 *
 * @param options the acceptable items for each grid slot; an empty list means the slot stays empty
 * @param max     whether to lay out as many sets as possible instead of one
 */
public record FillGridPayload(int containerId, List<List<ItemResource>> options, boolean max) implements CustomPacketPayload {
    /** Sending more than this many alternatives for one slot is refused, so requests stay small. */
    public static final int MAX_OPTIONS = 64;
    public static final Type<FillGridPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(VanillaNetwork.MOD_ID, "fill_grid"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FillGridPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FillGridPayload::containerId,
            ItemResource.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_OPTIONS)).apply(ByteBufCodecs.list(CraftingTerminalMenu.GRID_SLOTS)), FillGridPayload::options,
            ByteBufCodecs.BOOL, FillGridPayload::max,
            FillGridPayload::new);

    @Override
    public Type<FillGridPayload> type() {
        return TYPE;
    }
}
