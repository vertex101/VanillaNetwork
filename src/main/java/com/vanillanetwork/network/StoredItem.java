package com.vanillanetwork.network;

import java.util.Locale;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** One kind of item and how many of it the whole network holds. */
public record StoredItem(ItemResource resource, long count) {
    public static final StreamCodec<RegistryFriendlyByteBuf, StoredItem> STREAM_CODEC = StreamCodec.composite(
            ItemResource.STREAM_CODEC, StoredItem::resource,
            ByteBufCodecs.VAR_LONG, StoredItem::count,
            StoredItem::new);

    /** Shortens a count to fit in a slot: 999, 1.2K, 12K, 3.4M. Always rounds down. */
    public static String shorten(long count) {
        if (count < 1000) {
            return Long.toString(count);
        }
        String units = "KMBT";
        int unit = 0;
        long divisor = 1000;
        while (count / divisor >= 1000 && unit < units.length() - 1) {
            divisor *= 1000;
            unit++;
        }
        long whole = count / divisor;
        long tenth = count % divisor / (divisor / 10);
        return whole < 10 && tenth > 0
                ? String.format(Locale.ROOT, "%d.%d%c", whole, tenth, units.charAt(unit))
                : "" + whole + units.charAt(unit);
    }
}
