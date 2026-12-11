package com.hearthfolk.world;

import com.hearthfolk.HearthfolkMod;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import terrablender.api.Region;
import terrablender.api.RegionType;

import java.util.function.Consumer;

/** Tells TerraBlender: "in some parts of the world, a Forest is really a Maple Hollow." */
public class MapleRegion extends Region {
	public static final ResourceKey<Biome> MAPLE_HOLLOW =
			ResourceKey.create(Registries.BIOME, HearthfolkMod.id("maple_hollow"));

	public static final ResourceKey<Biome> MAPLE_COAST =
			ResourceKey.create(Registries.BIOME, HearthfolkMod.id("maple_coast"));
	public static final ResourceKey<Biome> FROSTBLOOM_HOLLOW =
			ResourceKey.create(Registries.BIOME, HearthfolkMod.id("frostbloom_hollow"));

	public static final ResourceKey<Biome> FAIRY_GLEN =
			ResourceKey.create(Registries.BIOME, HearthfolkMod.id("fairy_glen"));

	public MapleRegion(ResourceLocation name, int weight) {
		super(name, RegionType.OVERWORLD, weight);
	}

	@Override
	public void addBiomes(Registry<Biome> registry, Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> mapper) {
		this.addModifiedVanillaOverworldBiomes(mapper, builder -> {
			builder.replaceBiome(Biomes.FOREST, MAPLE_HOLLOW);
			builder.replaceBiome(Biomes.BEACH, MAPLE_COAST);
			builder.replaceBiome(Biomes.SNOWY_TAIGA, FROSTBLOOM_HOLLOW);
			builder.replaceBiome(Biomes.SNOWY_PLAINS, FROSTBLOOM_HOLLOW);
			builder.replaceBiome(Biomes.FLOWER_FOREST, FAIRY_GLEN);
			builder.replaceBiome(Biomes.DARK_FOREST, FAIRY_GLEN);
		});
	}
}
