package com.vanillanetwork.network;

import com.vanillanetwork.block.entity.ConnectorSettings;
import com.vanillanetwork.block.entity.CrafterStatus;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

/**
 * Keeps a vanilla Crafter supplied with one recipe. It loads exactly one set at a time, and all of it at once, so a
 * redstone pulse can never craft from half a recipe. The Crafter does the crafting itself.
 */
public final class CrafterFeeder {
    /** The delay between a redstone pulse and crafting in vanilla. */
    private static final int PULSE_DELAY = 4;

    private CrafterFeeder() {}

    /** Does whatever is next, and returns what that was or why nothing could be done. */
    public static CrafterStatus run(ServerLevel level, BlockPos connector, Direction side, ConnectorSettings settings, Supplier<StorageNetwork> networks) {
        List<ItemStack> recipe = settings.recipe();
        CraftingInput input = CraftingInput.of(3, 3, recipe);
        Optional<RecipeHolder<CraftingRecipe>> found = CrafterBlock.getPotentialResults(level, input);
        ItemStack result = found.map(holder -> holder.value().assemble(input)).orElse(ItemStack.EMPTY);
        if (result.isEmpty()) {
            return CrafterStatus.NO_RECIPE;
        }

        BlockPos pos = connector.relative(side);
        BlockState state = level.getBlockState(pos);
        ResourceHandler<ItemResource> grid = level.getCapability(Capabilities.Item.BLOCK, pos, side.getOpposite());
        if (!(state.getBlock() instanceof CrafterBlock) || !(level.getBlockEntity(pos) instanceof CrafterBlockEntity crafter) || grid == null) {
            return CrafterStatus.NO_MACHINE;
        }

        Direction front = state.getValue(BlockStateProperties.ORIENTATION).front();
        BlockPos outputPos = pos.relative(front);
        ResourceHandler<ItemResource> output = level.isLoaded(outputPos)
                ? level.getCapability(Capabilities.Item.BLOCK, outputPos, front.getOpposite()) : null;
        if (output == null) {
            return CrafterStatus.NO_OUTPUT;
        }

        boolean loaded = holdsRecipe(crafter, recipe);
        if (!loaded && !crafter.isEmpty()) {
            return CrafterStatus.IN_USE;
        }
        StorageNetwork network = networks.get();
        // Results that still wait in front of the Crafter to be imported count as well.
        if (network.count(level, ItemResource.of(result), output) >= settings.stock()) {
            return CrafterStatus.IN_STOCK;
        }
        if (!hasRoom(output, result, found.get().value().getRemainingItems(input))) {
            return CrafterStatus.OUTPUT_FULL;
        }
        if (!loaded && !load(level, network, pos, crafter, grid, recipe)) {
            return CrafterStatus.MISSING_ITEMS;
        }
        if (!settings.isUpgraded()) {
            return CrafterStatus.NEEDS_REDSTONE;
        }
        level.scheduleTick(pos, state.getBlock(), PULSE_DELAY);
        return CrafterStatus.CRAFTING;
    }

    private static boolean holdsRecipe(CrafterBlockEntity crafter, List<ItemStack> recipe) {
        for (int slot = 0; slot < recipe.size(); slot++) {
            if (!ItemStack.isSameItemSameComponents(crafter.getItem(slot), recipe.get(slot))) {
                return false;
            }
        }
        return true;
    }

    /** Whether a Crafter puts its results into the container at this position. */
    public static boolean isOutput(Level level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            BlockPos crafter = pos.relative(direction);
            if (level.isLoaded(crafter)) {
                BlockState state = level.getBlockState(crafter);
                if (state.getBlock() instanceof CrafterBlock && state.getValue(BlockStateProperties.ORIENTATION).front() == direction.getOpposite()) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Tries it without keeping the change. */
    private static boolean hasRoom(ResourceHandler<ItemResource> output, ItemStack result, List<ItemStack> leftovers) {
        try (Transaction transaction = Transaction.openRoot()) {
            if (output.insert(ItemResource.of(result), result.getCount(), transaction) != result.getCount()) {
                return false;
            }
            for (ItemStack stack : leftovers) {
                if (!stack.isEmpty() && output.insert(ItemResource.of(stack), stack.getCount(), transaction) != stack.getCount()) {
                    return false;
                }
            }
            return true;
        }
    }

    private static boolean load(ServerLevel level, StorageNetwork network, BlockPos pos, CrafterBlockEntity crafter,
            ResourceHandler<ItemResource> grid, List<ItemStack> recipe) {
        try (Transaction transaction = Transaction.openRoot()) {
            for (int slot = 0; slot < recipe.size(); slot++) {
                if (recipe.get(slot).isEmpty()) {
                    continue;
                }
                // Players may have turned off slots for an earlier recipe.
                if (crafter.isSlotDisabled(slot)) {
                    crafter.setSlotState(slot, true);
                }
                // Only exact matches, so that named or enchanted items are never used up by surprise.
                ItemResource item = ItemResource.of(recipe.get(slot));
                if (network.extract(level, item, 1, pos, transaction) != 1 || grid.insert(slot, item, 1, transaction) != 1) {
                    return false;
                }
            }
            transaction.commit();
            return true;
        }
    }

    /** What the recipe makes, or nothing if there is no such recipe. */
    public static ItemStack result(@Nullable ServerLevel level, List<ItemStack> recipe) {
        if (level == null) {
            return ItemStack.EMPTY;
        }
        CraftingInput input = CraftingInput.of(3, 3, recipe);
        return CrafterBlock.getPotentialResults(level, input).map(holder -> holder.value().assemble(input)).orElse(ItemStack.EMPTY);
    }
}
