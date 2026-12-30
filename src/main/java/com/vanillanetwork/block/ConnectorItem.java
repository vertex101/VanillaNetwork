package com.vanillanetwork.block;

import com.vanillanetwork.block.entity.ConnectorBlockEntity;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Places a connector of one type. All types share a block, so that they fit around the same cable. */
public class ConnectorItem extends BlockItem {
    private final ConnectorType type;

    public ConnectorItem(ConnectorBlock block, ConnectorType type, Item.Properties properties) {
        super(block, properties);
        this.type = type;
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState placementState) {
        BlockPos pos = context.getClickedPos();
        BlockState before = context.getLevel().getBlockState(pos);
        if (!super.placeBlock(context, placementState)) {
            return false;
        }
        if (context.getLevel().getBlockEntity(pos) instanceof ConnectorBlockEntity connector) {
            for (Direction side : Direction.values()) {
                boolean isNew = !before.is(this.getBlock()) || !ConnectorBlock.hasConnector(before, side);
                if (isNew && ConnectorBlock.hasConnector(placementState, side)) {
                    connector.setType(side, this.type);
                }
            }
        }
        return true;
    }

    /** Only the normal connector stands for the block as a whole. */
    @Override
    public void registerBlocks(Map<Block, Item> map, Item item) {
        if (this.type == ConnectorType.STORAGE) {
            super.registerBlocks(map, item);
        }
    }
}
