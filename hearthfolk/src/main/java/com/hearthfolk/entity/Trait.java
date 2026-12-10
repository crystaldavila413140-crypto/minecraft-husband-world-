package com.hearthfolk.entity;

/** A villager's personality: it flavours how they react, forgive and ask for attention. */
public enum Trait {
	CHEERFUL("Cheerful", "sunny and quick to forgive", 1),
	SHY("Shy", "quiet, takes time to open up", 2),
	ADVENTUROUS("Adventurous", "restless, always up for something", 2),
	HOMEBODY("Homebody", "happiest by the hearth", 2),
	GRUMPY("Grumpy", "prickly, but loyal once won over", 4),
	ROMANTIC("Romantic", "loves flowers and grand gestures", 3);

	public final String title;
	public final String blurb;
	/** In-game days a hurt heart takes to heal without help. */
	public final int forgiveDays;

	Trait(String title, String blurb, int forgiveDays) {
		this.title = title;
		this.blurb = blurb;
		this.forgiveDays = forgiveDays;
	}

	public static Trait byIndex(int i) {
		Trait[] v = values();
		return v[Math.floorMod(i, v.length)];
	}
}
