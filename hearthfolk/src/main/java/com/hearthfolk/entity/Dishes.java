package com.hearthfolk.entity;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Hand-made dishes: ordinary foods with a name and better food values. The same list is written as
 * crafting recipes in the data pack, so players and village cooks make exactly the same dishes.
 */
public final class Dishes {
	public record Dish(String name, ChatFormatting colour, String[] ingredients, String base, int nutrition, float saturation) {
		public Item item(String id) {
			return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
		}

		public ItemStack create() {
			ItemStack s = new ItemStack(item(base));
			s.set(DataComponents.CUSTOM_NAME, Component.literal(name).withStyle(colour).withStyle(st -> st.withItalic(false)));
			s.set(DataComponents.FOOD, new FoodProperties.Builder()
					.nutrition(nutrition).saturationModifier(saturation / (2.0f * nutrition)).build());
			return s;
		}
	}

	public static final Dish[] ALL = {
		new Dish("Honey-Glazed Pork", ChatFormatting.GOLD, new String[]{"minecraft:cooked_porkchop", "minecraft:sugar"}, "minecraft:cooked_porkchop", 10, 12.0f),
		new Dish("Maple-Glazed Pork", ChatFormatting.GOLD, new String[]{"minecraft:cooked_porkchop", "hearthfolk:maple_syrup"}, "minecraft:cooked_porkchop", 11, 13.0f),
		new Dish("Candied Apple", ChatFormatting.RED, new String[]{"minecraft:apple", "minecraft:sugar"}, "minecraft:apple", 6, 5.0f),
		new Dish("Berry Jam Toast", ChatFormatting.LIGHT_PURPLE, new String[]{"minecraft:bread", "minecraft:sweet_berries", "minecraft:sugar"}, "minecraft:bread", 8, 8.0f),
		new Dish("Maple Bread", ChatFormatting.GOLD, new String[]{"minecraft:bread", "hearthfolk:maple_syrup"}, "minecraft:bread", 8, 8.5f),
		new Dish("Apple Crumble", ChatFormatting.YELLOW, new String[]{"minecraft:apple", "minecraft:wheat", "minecraft:sugar"}, "minecraft:cookie", 7, 7.0f),
		new Dish("Chicken Pot Pie", ChatFormatting.YELLOW, new String[]{"minecraft:cooked_chicken", "minecraft:baked_potato", "minecraft:wheat", "minecraft:wheat"}, "minecraft:pumpkin_pie", 11, 12.0f),
		new Dish("Beef and Vegetable Stew", ChatFormatting.GOLD, new String[]{"minecraft:bowl", "minecraft:cooked_beef", "minecraft:carrot", "minecraft:baked_potato"}, "minecraft:rabbit_stew", 12, 13.0f),
		new Dish("Pumpkin Soup", ChatFormatting.GOLD, new String[]{"minecraft:bowl", "minecraft:pumpkin", "minecraft:milk_bucket"}, "minecraft:mushroom_stew", 8, 9.0f),
		new Dish("Fisherman's Platter", ChatFormatting.AQUA, new String[]{"minecraft:cooked_salmon", "minecraft:cooked_cod", "minecraft:baked_potato"}, "minecraft:cooked_salmon", 12, 13.0f),
		new Dish("Honey-Glazed Carrots", ChatFormatting.GOLD, new String[]{"minecraft:carrot", "minecraft:honey_bottle"}, "minecraft:carrot", 7, 7.0f),
		new Dish("Berry Pie", ChatFormatting.LIGHT_PURPLE, new String[]{"minecraft:sweet_berries", "minecraft:sweet_berries", "minecraft:sugar", "minecraft:wheat"}, "minecraft:pumpkin_pie", 8, 8.0f),
		new Dish("Sunday Lamb Roast", ChatFormatting.GOLD, new String[]{"minecraft:cooked_mutton", "minecraft:carrot", "minecraft:baked_potato"}, "minecraft:cooked_mutton", 12, 13.0f)
	};

	private Dishes() {}
}
