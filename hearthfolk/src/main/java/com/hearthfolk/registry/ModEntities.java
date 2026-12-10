package com.hearthfolk.registry;

import com.hearthfolk.HearthfolkMod;
import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.MarauderEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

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

	public static void init() {
		FabricDefaultAttributeRegistry.register(HEARTHMAN, HearthmanEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(MARAUDER, MarauderEntity.createAttributes());
	}

	private ModEntities() {}
}
