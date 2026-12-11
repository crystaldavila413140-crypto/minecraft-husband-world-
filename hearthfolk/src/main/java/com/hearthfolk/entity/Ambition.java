package com.hearthfolk.entity;

/** A life goal every villager works towards. Fulfilling one is celebrated, and they then set a new one. */
public enum Ambition {
	MASTER("Master of the trade", "become a true master of their work"),
	FAMILY("A big, happy family", "raise a family of their own"),
	FRIENDS("Friends for life", "make three best friends"),
	SOCIALITE("Heart of the village", "chat with their neighbours twenty-five times"),
	HOBBYIST("A life well spent", "enjoy their hobby fifteen times"),
	SWEETHEART("True love", "find someone to love");

	public final String title;
	public final String text;

	Ambition(String title, String text) {
		this.title = title;
		this.text = text;
	}

	public static Ambition byIndex(int i) {
		Ambition[] v = values();
		return v[Math.floorMod(i, v.length)];
	}
}
