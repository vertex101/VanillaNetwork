package com.vanillanetwork.registry;

import com.vanillanetwork.VanillaNetwork;
import com.vanillanetwork.block.CableBlock;
import com.vanillanetwork.block.ConnectorBlock;
import com.vanillanetwork.block.ConnectorItem;
import com.vanillanetwork.block.ConnectorType;
import com.vanillanetwork.block.CraftingTerminalBlock;
import com.vanillanetwork.block.FacadeCableBlock;
import com.vanillanetwork.block.LegacyConnectorBlock;
import com.vanillanetwork.block.TerminalBlock;
import com.vanillanetwork.block.entity.ConnectorBlockEntity;
import com.vanillanetwork.block.entity.FacadeBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(VanillaNetwork.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(VanillaNetwork.MOD_ID);

    public static final DeferredBlock<CableBlock> CABLE = BLOCKS.registerBlock("cable", CableBlock::new,
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(0.5F).sound(BlockSoundSets.COPPER).noOcclusion());
    public static final DeferredBlock<FacadeCableBlock> FACADE_CABLE = BLOCKS.registerBlock("facade_cable", FacadeCableBlock::new,
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(1.0F).sound(BlockSoundSets.COPPER));
    public static final DeferredBlock<ConnectorBlock> CONNECTOR = BLOCKS.registerBlock("connectors", ConnectorBlock::new,
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(1.0F).sound(BlockSoundSets.COPPER).noOcclusion());
    /** Keeps the original name, so that connectors in worlds from 0.1.x are still recognized. */
    public static final DeferredBlock<LegacyConnectorBlock> LEGACY_CONNECTOR = BLOCKS.registerBlock("connector", LegacyConnectorBlock::new,
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(1.0F).sound(BlockSoundSets.COPPER).noOcclusion());
    public static final DeferredBlock<TerminalBlock> TERMINAL = BLOCKS.registerBlock("terminal", TerminalBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(2.5F).sound(BlockSoundSets.WOOD).ignitedByLava());

    public static final DeferredBlock<CraftingTerminalBlock> CRAFTING_TERMINAL = BLOCKS.registerBlock("crafting_terminal", CraftingTerminalBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(2.5F).sound(BlockSoundSets.WOOD).ignitedByLava());

    public static final DeferredItem<ConnectorItem> CONNECTOR_ITEM = ITEMS.registerItem("connector",
            p -> new ConnectorItem(CONNECTOR.get(), ConnectorType.STORAGE, p.useBlockDescriptionPrefix()));
    public static final DeferredItem<ConnectorItem> IMPORT_CONNECTOR = ITEMS.registerItem("import_connector",
            p -> new ConnectorItem(CONNECTOR.get(), ConnectorType.IMPORT, p));
    public static final DeferredItem<ConnectorItem> EXPORT_CONNECTOR = ITEMS.registerItem("export_connector",
            p -> new ConnectorItem(CONNECTOR.get(), ConnectorType.EXPORT, p));

    public static final DeferredItem<ConnectorItem> CRAFTER_CONNECTOR = ITEMS.registerItem("crafter_connector",
            p -> new ConnectorItem(CONNECTOR.get(), ConnectorType.CRAFTER, p));

    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, VanillaNetwork.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ConnectorBlockEntity>> CONNECTOR_ENTITY =
            BLOCK_ENTITIES.register("connector", () -> new BlockEntityType<>(ConnectorBlockEntity::new, CONNECTOR.get(), LEGACY_CONNECTOR.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FacadeBlockEntity>> FACADE_ENTITY =
            BLOCK_ENTITIES.register("facade_cable", () -> new BlockEntityType<>(FacadeBlockEntity::new, FACADE_CABLE.get()));

    static {
        ITEMS.registerSimpleBlockItem(CABLE);
        ITEMS.registerSimpleBlockItem(FACADE_CABLE);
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
