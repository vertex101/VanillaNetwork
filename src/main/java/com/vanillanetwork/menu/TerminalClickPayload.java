package com.vanillanetwork.menu;

import com.vanillanetwork.VanillaNetwork;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** Sent when a player clicks the network's item list. It is only a request: the server decides what moves. */
public record TerminalClickPayload(int containerId, Action action, Optional<ItemResource> item) implements CustomPacketPayload {
    public enum Action {
        /** Take up to a full stack of the item onto the cursor. */
        TAKE_STACK,
        /** Take half a stack of the item onto the cursor. */
        TAKE_HALF,
        /** Move up to a full stack of the item into the player's inventory. */
        TAKE_TO_INVENTORY,
        /** Store everything on the cursor. */
        PUT_ALL,
        /** Store one item from the cursor. */
        PUT_ONE,
        /** Store everything in the crafting grid. */
        CLEAR_GRID
    }

    public static final Type<TerminalClickPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(VanillaNetwork.MOD_ID, "terminal_click"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalClickPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TerminalClickPayload::containerId,
            NeoForgeStreamCodecs.enumCodec(Action.class), TerminalClickPayload::action,
            ByteBufCodecs.optional(ItemResource.STREAM_CODEC), TerminalClickPayload::item,
            TerminalClickPayload::new);

    @Override
    public Type<TerminalClickPayload> type() {
        return TYPE;
    }
}
