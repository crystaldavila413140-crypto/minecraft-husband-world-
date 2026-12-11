package com.hearthfolk.registry;

import com.hearthfolk.HearthfolkMod;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

public final class ModTabs {
	public static final CreativeModeTab MAIN = FabricItemGroup.builder()
			.title(Component.translatable("itemGroup.hearthfolk"))
			.icon(() -> new ItemStack(ModItems.WEDDING_RING))
			.displayItems((params, output) -> {
				output.accept(ModItems.HEARTHMAN_SPAWN_EGG);
				output.accept(ModItems.STALKER_SPAWN_EGG);
				output.accept(ModItems.MARAUDER_SPAWN_EGG);
				output.accept(ModItems.BANDIT_SPAWN_EGG);
				output.accept(com.hearthfolk.registry.Handbook.create());
				output.accept(ModItems.WEDDING_RING);
				output.accept(ModItems.MAPLE_SAP);
				output.accept(ModItems.MAPLE_SYRUP);
				output.accept(ModItems.HEARTH_STEW);
				output.accept(ModItems.HEALING_DRAUGHT);
				output.accept(ModBlocks.MAPLE_LOG);
				output.accept(ModBlocks.MAPLE_PLANKS);
				output.accept(ModBlocks.CRIB);
				output.accept(ModBlocks.MAPLE_STAIRS);
				output.accept(ModBlocks.MAPLE_SLAB);
				output.accept(ModBlocks.MAPLE_FENCE);
				output.accept(ModBlocks.MAPLE_FENCE_GATE);
				output.accept(ModBlocks.MAPLE_LEAVES);
				output.accept(ModBlocks.FROST_MAPLE_LEAVES);
				output.accept(ModBlocks.MAPLE_SAPLING);
			})
			.build();

	public static void init() {
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, HearthfolkMod.id("main"), MAIN);
	}

	private ModTabs() {}
}
