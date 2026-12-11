package com.hearthfolk.registry;

import com.hearthfolk.HearthfolkMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;

public final class ModItems {
	/** Give one to a Hearthman who likes you (5 hearts) to propose. */
	public static final Item WEDDING_RING = register("wedding_ring",
			new Item(new Item.Properties().stacksTo(16)));

	public static final Item MAPLE_SYRUP = register("maple_syrup",
			new Item(new Item.Properties().food(new FoodProperties.Builder()
					.nutrition(5).saturationModifier(0.6f).build())));

	public static final Item MAPLE_SAP = register("maple_sap",
			new Item(new Item.Properties().food(new FoodProperties.Builder()
					.nutrition(1).saturationModifier(0.1f).build())));

	public static final Item HEARTH_STEW = register("hearth_stew",
			new Item(new Item.Properties().stacksTo(1).food(new FoodProperties.Builder()
					.nutrition(10).saturationModifier(0.9f)
					.effect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0), 1.0f)
					.usingConvertsTo(net.minecraft.world.item.Items.BOWL)
					.build())));

	public static final Item HEALING_DRAUGHT = register("healing_draught",
			new Item(new Item.Properties().stacksTo(8).food(new FoodProperties.Builder()
					.nutrition(0).saturationModifier(0.0f).alwaysEdible()
					.effect(new MobEffectInstance(MobEffects.HEAL, 1, 1), 1.0f)
					.effect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0), 1.0f)
					.usingConvertsTo(net.minecraft.world.item.Items.GLASS_BOTTLE)
					.build())));

	public static final Item BANDIT_SPAWN_EGG = register("bandit_spawn_egg",
			new SpawnEggItem(ModEntities.BANDIT, 0x35402A, 0x8A6A3A, new Item.Properties()));

	public static final Item HEARTHMAN_SPAWN_EGG = register("hearthman_spawn_egg",
			new SpawnEggItem(ModEntities.HEARTHMAN, 0xB8672E, 0xE8D3A0, new Item.Properties()));

	public static final Item MARAUDER_SPAWN_EGG = register("marauder_spawn_egg",
			new SpawnEggItem(ModEntities.MARAUDER, 0x5A1E1E, 0x7A7A82, new Item.Properties()));

	public static final Item STALKER_SPAWN_EGG = register("stalker_spawn_egg",
			new StalkerSpawnItem(new Item.Properties()));

	private static Item register(String name, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, HearthfolkMod.id(name), item);
	}

	public static void init() {}

	private ModItems() {}
}
