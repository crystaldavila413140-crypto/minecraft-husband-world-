package com.hearthfolk.entity;

import net.minecraft.util.Mth;

/** The "types" of Hearthman. KID is a child who grows up into one of the four working jobs. */
public enum Job {
	WOODCUTTER("woodcutter", "Woodcutter"),
	FARMER("farmer", "Gardener"),
	HUNTER("hunter", "Hunter"),
	COOK("cook", "Cook"),
	KID("kid", "Little One"),
	/** Male only. Guards the hamlet against monsters (never hunts animals). Never picked at random. */
	KNIGHT("knight", "Knight"),
	/** Retired grandparent: no job, tells stories, chats, never marries. */
	ELDER("elder", "Elder"),
	/** Male only. Fixates on one player and follows them everywhere, like a dog. Never picked at random. */
	STALKER("stalker", "Stalker"),
	/** Works the forge by the anvil and mends tools for an iron ingot. Never picked at random. */
	BLACKSMITH("blacksmith", "Blacksmith"),
	/** Goes down the village mine in a group each day and brings ore back to the great hall. Never picked at random. */
	MINER("miner", "Miner"),
	/** Lives in a manor, has no trade, looks down on the working folk. Never picked at random. */
	NOBLE("noble", "Noble");

	public final String id;
	public final String title;

	Job(String id, String title) {
		this.id = id;
		this.title = title;
	}

	public static Job byIndex(int i) {
		Job[] v = values();
		return v[Mth.clamp(i, 0, v.length - 1)];
	}
}
