package com.vanillanetwork.network;

import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** A block that can be part of a storage network. Two neighbours are linked only if both allow it. */
public interface NetworkNode {
    /** Whether this block accepts a link on the given side. */
    boolean canConnect(BlockState state, Direction side);

    /** The sides on which this block has a connector, and so may link a container to the network. */
    default List<Direction> connectorSides(BlockState state) {
        return List.of();
    }

    /** Whether {@code state}, seen from a neighbour, accepts a link on {@code side}. */
    static boolean accepts(BlockState state, Direction side) {
        return state.getBlock() instanceof NetworkNode node && node.canConnect(state, side);
    }
}
