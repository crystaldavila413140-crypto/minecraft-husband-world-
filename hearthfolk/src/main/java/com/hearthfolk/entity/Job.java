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
	NOBLE("noble", "Noble"),
	/** Maple Coast only: fishes the harbour and brings the catch to the great hall. Never picked at random. */
	FISHERMAN("fisherman", "Fisherman"),
	/** Frostbloom Hollow only: keeps the campfires burning and brews warm syrup. Never picked at random. */
	LODGEKEEPER("lodgekeeper", "Lodge Keeper"),
	/** Walks the roads between villages, carrying news. Never picked at random, never marries. */
	TRAVELER("traveler", "Traveller"),
	/** Heals the hurt (villagers and the player) and sells healing draughts. Never picked at random. */
	HEALER("healer", "Healer"),
	/** Keeps the village chapel: gives blessings and prays for peace. Never picked at random, never marries. */
	PRIEST("priest", "Priest"),
	/** Copper villagers: carry full stacks between chests and keep the storage sorted. Never picked at random. */
	SORTER("sorter", "Copper Sorter"),
	/** Quit (or lost) their job: spends the whole day socialising, until something new comes along. */
	UNEMPLOYED("unemployed", "Unemployed"),
	/** The village's one schoolteacher: teaches the toddlers from the bright morning until midday. */
	TEACHER("teacher", "Teacher");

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
