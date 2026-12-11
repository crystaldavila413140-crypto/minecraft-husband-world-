package com.hearthfolk.entity;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.UUID;

/** What a villager likes to do with their free afternoon. Each villager keeps the same hobby for life. */
public enum Hobby {
	READING("Reading", Items.BOOK, ParticleTypes.ENCHANT, new String[]{"Just one more chapter...", "What a story!"}),
	GARDENING("Flower gardening", Items.POPPY, ParticleTypes.HAPPY_VILLAGER, new String[]{"These are coming up nicely.", "A little water, a little love."}),
	WHITTLING("Whittling", Items.STICK, ParticleTypes.CRIT, new String[]{"Almost a little duck.", "Shavings everywhere!"}),
	SINGING("Singing", Items.NOTE_BLOCK, ParticleTypes.NOTE, new String[]{"♪ La la laaa ♪", "♪ Maple Hollow, my home ♪"}),
	BIRDWATCHING("Birdwatching", Items.SPYGLASS, ParticleTypes.CLOUD, new String[]{"Shh... a robin!", "Is that a finch?"});

	public final String title;
	public final Item item;
	public final ParticleOptions particle;
	public final String[] lines;

	Hobby(String title, Item item, ParticleOptions particle, String[] lines) {
		this.title = title;
		this.item = item;
		this.particle = particle;
		this.lines = lines;
	}

	public static Hobby of(UUID id) {
		Hobby[] all = values();
		return all[Math.floorMod(id.hashCode(), all.length)];
	}
}
