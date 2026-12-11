package com.hearthfolk.entity;

/** Little scripted conversations the villagers have with each other. {a} and {b} become the speakers' names. */
public final class SocialLife {
	public static final String[][] CHAT = {
			{"Morning, {b}! Have you eaten?", "Just finished, thanks. And you?", "Not yet. I'll head to the hall at dusk."},
			{"{b}, did you see the sky today?", "Beautiful, wasn't it?", "It makes the work go lighter."},
			{"How is the family, {b}?", "Well, thank you. Busy, but happy.", "That's all anyone can ask for."},
			{"{b}! Got a moment?", "For you, always.", "I just wanted to say hello. Hello!"},
			{"Quiet day, isn't it?", "I rather like quiet days.", "So do I. Don't tell anyone."},
			{"Have you tried the stew lately?", "Best in the village, I'd say.", "Don't let the cooks hear you say that."},
			{"I'm trying a new hobby, {b}.", "Oh? Is it going well?", "Terribly. I'm having a wonderful time."},
	};

	public static final String[][] FLIRT = {
			{"{b}... you look lovely today.", "Oh! Do I? You're sweet, {a}.", "I only say what's true."},
			{"I saved you a seat at dinner, {b}.", "You did? That's so thoughtful.", "I'd save you every seat, if I could."},
			{"Is it warm out, or is it you, {b}?", "{a}! You're making me blush.", "Good. It suits you."},
			{"{b}, may I walk with you a while?", "I'd like that very much.", "Then the walk is long and the day is short."},
			{"I picked these for you, {b}.", "Flowers? For me? Oh, {a}...", "They're only half as pretty as you."},
			{"Every time I see you, my day gets better.", "Mine too, if I'm honest.", "Then we should see each other more."},
			{"{b}, you have the kindest laugh.", "Only when you're around, {a}.", "Then I'll keep telling jokes."},
	};

	public static final String[][] ARGUE = {
			{"You never listen, {b}!", "I listen plenty! You just don't like the answers.", "Hmph!"},
			{"That was my spot, {b}.", "I don't see your name on it.", "You're impossible."},
			{"You borrowed my tools and never returned them!", "I did return them! Last week!", "Well... I can't find them. Hmph."},
			{"{b}, your gossip is out of hand.", "It's not gossip if it's true!", "That's even worse!"},
			{"Must you be so loud, {b}?", "Must you be so sour?", "Fine. Good day to you."},
	};

	public static final String[][] JEALOUS = {
			{"I saw you with {b}'s... never mind. Stay away from them!", "What? We were only talking!", "Talking. Sure."},
			{"I know what you're up to, {b}.", "Up to? I'm not up to anything!", "You'd better not be."},
			{"{b}, are you trying to steal someone's heart?", "Steal? I'd never!", "I'll be watching you."},
	};

	public static final String[][] MAKEUP = {
			{"{b}, about earlier... I'm sorry.", "I'm sorry too. I was being silly.", "Friends again?", "Friends. Always."},
			{"I shouldn't have said what I said, {b}.", "It's already forgotten.", "Thank you. That means a lot."},
			{"Truce, {b}?", "Truce. Honestly, I hated arguing.", "Me too. Let's go and have some tea."},
	};

	public static final String[][] VISIT = {
			{"{b}! I thought I'd drop by.", "How lovely! Come in, come in.", "I can't stay long, but I wanted to see you."},
			{"Is this a good time, {b}?", "The best time. I was bored out of my mind.", "Then I'm right on time!"},
	};

	private SocialLife() {}

	private static String fill(String s, HearthmanEntity a, HearthmanEntity b) {
		return s.replace("{a}", firstName(a)).replace("{b}", firstName(b));
	}

	private static String firstName(HearthmanEntity e) {
		String n = e.getName().getString();
		int sp = n.indexOf(' ');
		return sp > 0 ? n.substring(0, sp) : n;
	}

	/** Queues a back-and-forth conversation and returns how many ticks it takes to finish. */
	public static int converse(HearthmanEntity a, HearthmanEntity b, String[][] pool) {
		String[] script = pool[a.getRandom().nextInt(pool.length)];
		for (int i = 0; i < script.length; i++) {
			HearthmanEntity speaker = i % 2 == 0 ? a : b;
			HearthmanEntity listener = i % 2 == 0 ? b : a;
			speaker.sayLater(fill(script[i], speaker, listener), i * 90);
		}
		return script.length * 90 + 30;
	}
}
