package com.vanillanetwork.menu;

import com.vanillanetwork.VanillaNetwork;
import com.vanillanetwork.network.StoredItem;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Sent to a player with an open terminal whenever the network's contents change. */
public record TerminalContentsPayload(int containerId, int containerCount, List<StoredItem> items) implements CustomPacketPayload {
    public static final Type<TerminalContentsPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(VanillaNetwork.MOD_ID, "terminal_contents"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalContentsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TerminalContentsPayload::containerId,
            ByteBufCodecs.VAR_INT, TerminalContentsPayload::containerCount,
            StoredItem.STREAM_CODEC.apply(ByteBufCodecs.list()), TerminalContentsPayload::items,
            TerminalContentsPayload::new);

    @Override
    public Type<TerminalContentsPayload> type() {
        return TYPE;
    }
}
