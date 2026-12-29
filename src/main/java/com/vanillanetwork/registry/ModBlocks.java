package com.vanillanetwork.registry;

import com.vanillanetwork.VanillaNetwork;
import com.vanillanetwork.block.CableBlock;
import com.vanillanetwork.block.ConnectorBlock;
import com.vanillanetwork.block.CraftingTerminalBlock;
import com.vanillanetwork.block.LegacyConnectorBlock;
import com.vanillanetwork.block.TerminalBlock;
import com.vanillanetwork.block.entity.ConnectorBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(VanillaNetwork.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(VanillaNetwork.MOD_ID);

    public static final DeferredBlock<CableBlock> CABLE = BLOCKS.registerBlock("cable", CableBlock::new,
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(0.5F).sound(SoundType.COPPER).noOcclusion());
    public static final DeferredBlock<ConnectorBlock> CONNECTOR = BLOCKS.registerBlock("connectors", ConnectorBlock::new,
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(1.0F).sound(SoundType.COPPER).noOcclusion());
    /** Keeps the original name, so that connectors in worlds from 0.1.x are still recognized. */
    public static final DeferredBlock<LegacyConnectorBlock> LEGACY_CONNECTOR = BLOCKS.registerBlock("connector", LegacyConnectorBlock::new,
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(1.0F).sound(SoundType.COPPER).noOcclusion());
    public static final DeferredBlock<TerminalBlock> TERMINAL = BLOCKS.registerBlock("terminal", TerminalBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(2.5F).sound(SoundType.WOOD).ignitedByLava());

    public static final DeferredBlock<CraftingTerminalBlock> CRAFTING_TERMINAL = BLOCKS.registerBlock("crafting_terminal", CraftingTerminalBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(2.5F).sound(SoundType.WOOD).ignitedByLava());

    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, VanillaNetwork.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ConnectorBlockEntity>> CONNECTOR_ENTITY =
            BLOCK_ENTITIES.register("connector", () -> new BlockEntityType<>(ConnectorBlockEntity::new, CONNECTOR.get(), LEGACY_CONNECTOR.get()));

    static {
        ITEMS.registerSimpleBlockItem(CABLE);
        ITEMS.registerSimpleBlockItem("connector", CONNECTOR);
        ITEMS.registerSimpleBlockItem(TERMINAL);
        ITEMS.registerSimpleBlockItem(CRAFTING_TERMINAL);
    }

    private ModBlocks() {}

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
    }
}
