package com.hearthfolk.entity;

import net.minecraft.util.Mth;

/** The "types" of Hearthman. KID is a child who grows up into one of the four working jobs. */
public enum Job {
	WOODCUTTER("woodcutter", "Woodcutter"),
	FARMER("farmer", "Gardener"),
	HUNTER("hunter", "Hunter"),
	COOK("cook", "Cook"),
	KID("kid", "Little One");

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
