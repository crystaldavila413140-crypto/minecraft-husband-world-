package com.hearthfolk.registry;

import com.hearthfolk.HearthfolkMod;
import com.hearthfolk.entity.ButterflyEntity;
import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.MarauderEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.level.levelgen.Heightmap;

public final class ModEntities {
	public static final EntityType<HearthmanEntity> HEARTHMAN = Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			HearthfolkMod.id("hearthman"),
			EntityType.Builder.of(HearthmanEntity::new, MobCategory.CREATURE)
					.sized(0.6f, 1.98f)
					.clientTrackingRange(10)
					.build("hearthman"));

	public static final EntityType<MarauderEntity> MARAUDER = Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			HearthfolkMod.id("marauder"),
			EntityType.Builder.of(MarauderEntity::new, MobCategory.MONSTER)
					.sized(0.6f, 1.95f)
					.clientTrackingRange(10)
					.build("marauder"));

	public static final EntityType<com.hearthfolk.entity.BanditEntity> BANDIT = Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			HearthfolkMod.id("bandit"),
			EntityType.Builder.of(com.hearthfolk.entity.BanditEntity::new, MobCategory.MONSTER)
					.sized(0.6f, 1.95f)
					.clientTrackingRange(10)
					.build("bandit"));

	public static final EntityType<ButterflyEntity> BUTTERFLY = Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			HearthfolkMod.id("butterfly"),
			EntityType.Builder.of(ButterflyEntity::new, MobCategory.AMBIENT)
					.sized(0.5f, 0.9f)
					.clientTrackingRange(5)
					.build("butterfly"));

	public static void init() {
		FabricDefaultAttributeRegistry.register(BUTTERFLY, Bat.createAttributes());
		SpawnPlacements.register(BUTTERFLY, SpawnPlacementTypes.NO_RESTRICTIONS, Heightmap.Types.MOTION_BLOCKING,
				(type, level, reason, pos, random) -> level.canSeeSky(pos) && level.getRawBrightness(pos, 0) > 8);
		FabricDefaultAttributeRegistry.register(HEARTHMAN, HearthmanEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(MARAUDER, MarauderEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(BANDIT, com.hearthfolk.entity.BanditEntity.createAttributes());
	}

	private ModEntities() {}
}
