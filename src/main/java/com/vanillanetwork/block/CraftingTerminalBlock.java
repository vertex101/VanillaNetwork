package com.vanillanetwork.block;

import com.vanillanetwork.menu.CraftingTerminalMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** A terminal that can also craft with the network's items. */
public class CraftingTerminalBlock extends TerminalBlock {
    private static final Component TITLE = Component.translatable("container.vanillanetwork.crafting_terminal");

    public CraftingTerminalBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        return new SimpleMenuProvider(
                (containerId, inventory, player) -> new CraftingTerminalMenu(containerId, inventory, ContainerLevelAccess.create(level, pos)), TITLE);
    }
}
