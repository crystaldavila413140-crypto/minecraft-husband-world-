package com.hearthfolk.registry;

import com.hearthfolk.HearthfolkMod;
import net.fabricmc.fabric.api.registry.CompostingChanceRegistry;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.material.MapColor;

import java.util.Optional;

public final class ModBlocks {
	/** The tree a Maple Sapling grows into (data/hearthfolk/worldgen/configured_feature/maple_round.json). */
	public static final ResourceKey<ConfiguredFeature<?, ?>> MAPLE_TREE_KEY =
			ResourceKey.create(Registries.CONFIGURED_FEATURE, HearthfolkMod.id("maple_round"));
	public static final TreeGrower MAPLE_GROWER =
			new TreeGrower("maple", Optional.empty(), Optional.of(MAPLE_TREE_KEY), Optional.empty());

	public static final Block MAPLE_LOG = register("maple_log",
			new RotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LOG).mapColor(MapColor.COLOR_ORANGE)));
	public static final Block MAPLE_PLANKS = register("maple_planks",
			new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS).mapColor(MapColor.COLOR_ORANGE)));
	public static final Block MAPLE_STAIRS = register("maple_stairs",
			new StairBlock(MAPLE_PLANKS.defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(MAPLE_PLANKS)));
	public static final Block MAPLE_SLAB = register("maple_slab",
			new SlabBlock(BlockBehaviour.Properties.ofFullCopy(MAPLE_PLANKS)));
	public static final Block MAPLE_FENCE = register("maple_fence",
			new FenceBlock(BlockBehaviour.Properties.ofFullCopy(MAPLE_PLANKS)));
	public static final Block MAPLE_FENCE_GATE = register("maple_fence_gate",
			new FenceGateBlock(WoodType.OAK, BlockBehaviour.Properties.ofFullCopy(MAPLE_PLANKS)));
	public static final Block MAPLE_LEAVES = register("maple_leaves",
			new MapleLeavesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LEAVES).mapColor(MapColor.COLOR_PINK)));
	public static final Block FROST_MAPLE_LEAVES = register("frost_maple_leaves",
			new FrostLeavesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LEAVES).mapColor(MapColor.SNOW)));
	public static final Block MAPLE_SAPLING = register("maple_sapling",
			new SaplingBlock(MAPLE_GROWER, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SAPLING)));

	public static final Block CRIB = register("crib",
			new CribBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS).noOcclusion().strength(1.5f)));

	private static Block register(String name, Block block) {
		ResourceLocation id = HearthfolkMod.id(name);
		Block registered = Registry.register(BuiltInRegistries.BLOCK, id, block);
		Registry.register(BuiltInRegistries.ITEM, id, new BlockItem(registered, new Item.Properties()));
		return registered;
	}

	public static void init() {
		FlammableBlockRegistry flammable = FlammableBlockRegistry.getDefaultInstance();
		flammable.add(MAPLE_LOG, 5, 5);
		flammable.add(MAPLE_PLANKS, 5, 20);
		flammable.add(MAPLE_STAIRS, 5, 20);
		flammable.add(MAPLE_SLAB, 5, 20);
		flammable.add(MAPLE_FENCE, 5, 20);
		flammable.add(MAPLE_FENCE_GATE, 5, 20);
		flammable.add(CRIB, 5, 20);
		flammable.add(MAPLE_LEAVES, 30, 60);
		flammable.add(FROST_MAPLE_LEAVES, 30, 60);
		CompostingChanceRegistry.INSTANCE.add(MAPLE_LEAVES, 0.3f);
		CompostingChanceRegistry.INSTANCE.add(MAPLE_SAPLING, 0.3f);
	}

	private ModBlocks() {}
}
