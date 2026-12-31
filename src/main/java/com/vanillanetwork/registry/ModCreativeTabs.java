package com.vanillanetwork.registry;

import com.vanillanetwork.VanillaNetwork;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, VanillaNetwork.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.vanillanetwork"))
            .icon(() -> new ItemStack(ModBlocks.TERMINAL.get()))
            .displayItems((parameters, output) -> {
                output.accept(ModBlocks.TERMINAL.get());
                output.accept(ModBlocks.CRAFTING_TERMINAL.get());
                output.accept(ModBlocks.CONNECTOR.get());
                output.accept(ModBlocks.IMPORT_CONNECTOR.get());
                output.accept(ModBlocks.EXPORT_CONNECTOR.get());
                output.accept(ModBlocks.CRAFTER_CONNECTOR.get());
                output.accept(ModItems.REDSTONE_UPGRADE.get());
                output.accept(ModBlocks.CABLE.get());
                output.accept(ModBlocks.FACADE_CABLE.get());
                output.accept(ModItems.BINDER_MIX.get());
                output.accept(ModItems.BINDER.get());
            }).build());

    private ModCreativeTabs() {}

    public static void register(IEventBus modEventBus) {
        TABS.register(modEventBus);
    }
}
