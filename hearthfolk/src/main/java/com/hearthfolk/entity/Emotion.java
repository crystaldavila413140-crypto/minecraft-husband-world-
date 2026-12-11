package com.hearthfolk.entity;

import net.minecraft.ChatFormatting;

/** What a villager is feeling right now: shown beside their name and in the talk box, and it drives their thoughts. */
public enum Emotion {
	CONTENT("Content", ChatFormatting.GRAY, new String[]{"Nothing wrong with a quiet day.", "All is well, I think.", "Simple pleasures."}),
	HAPPY("Happy", ChatFormatting.YELLOW, new String[]{"What a lovely day!", "I feel like singing.", "Life is good."}),
	INSPIRED("Inspired", ChatFormatting.AQUA, new String[]{"I could do anything today!", "I feel so proud.", "Look how far I've come."}),
	FLIRTY("Flirty", ChatFormatting.LIGHT_PURPLE, new String[]{"I wonder if they noticed me...", "Is my hair alright?", "Just one more smile..."}),
	BORED("Bored", ChatFormatting.DARK_GRAY, new String[]{"Nothing ever happens here.", "I need something to do.", "Is it dinner yet?"}),
	HUNGRY("Hungry", ChatFormatting.GOLD, new String[]{"My stomach is growling.", "I could eat a whole stew.", "When is dinner?"}),
	GRUBBY("Grubby", ChatFormatting.DARK_AQUA, new String[]{"I could really use a wash.", "Is that mud on my sleeve?"}),
	SAD("Sad", ChatFormatting.BLUE, new String[]{"It's been a hard few days.", "I miss how things were.", "I just want a kind word."}),
	ANGRY("Angry", ChatFormatting.RED, new String[]{"I can't believe what they said.", "Hmph. Don't talk to me.", "I'm so cross!"}),
	JEALOUS("Jealous", ChatFormatting.DARK_GREEN, new String[]{"Why do they look at them like that?", "I saw the two of them together...", "It isn't fair."}),
	RESTLESS("Restless", ChatFormatting.DARK_PURPLE, new String[]{"Is this really what I'm meant to do?", "Maybe it's time for a change.", "This job doesn't suit me."});

	public final String label;
	public final ChatFormatting colour;
	public final String[] thoughts;

	Emotion(String label, ChatFormatting colour, String[] thoughts) {
		this.label = label;
		this.colour = colour;
		this.thoughts = thoughts;
	}

	public static Emotion byIndex(int i) {
		Emotion[] v = values();
		return v[Math.floorMod(i, v.length)];
	}
}
