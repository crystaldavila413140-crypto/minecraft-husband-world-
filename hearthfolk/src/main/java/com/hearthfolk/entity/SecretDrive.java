package com.hearthfolk.entity;

/** A hidden need that quietly shapes what a villager does. Only a heartfelt deep talk will bring it out. */
public enum SecretDrive {
	WANDERLUST("Dreams of travelling far beyond the hills", "I sometimes look at the road and wonder where it goes..."),
	ARTIST("Writes poems and songs in secret", "I write little verses at night. Please don't laugh."),
	ROMANTIC("Is a hopeless romantic who falls hard", "I fall in love far too easily. Every smile is a poem to me."),
	GOSSIP("Lives for gossip and secrets", "I can't help it, I love hearing everyone's business."),
	KIND("Quietly looks after anyone in need", "If I see someone hungry, I just can't walk past.");

	public final String title;
	public final String confession;

	SecretDrive(String title, String confession) {
		this.title = title;
		this.confession = confession;
	}

	public static SecretDrive byIndex(int i) {
		SecretDrive[] v = values();
		return v[Math.floorMod(i, v.length)];
	}
}
