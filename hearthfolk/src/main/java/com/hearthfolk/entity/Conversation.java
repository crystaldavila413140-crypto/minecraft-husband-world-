package com.hearthfolk.entity;

import com.hearthfolk.net.HearthNet;
import com.hearthfolk.net.HearthNet.Opt;
import com.hearthfolk.registry.ModBlocks;
import com.hearthfolk.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/** The Sims-style conversation menu for villagers: what can be said, and how each personality takes it. */
public final class Conversation {
	public static final int CHAT = 1, DAY = 2, COMPLIMENT = 3, JOKE = 4, GOSSIP = 5, FLIRT = 6, DEEP = 7, ARGUE = 8, HUG = 9, KISS = 10,
			TRADE = 11, INFO = 12, FOLLOW = 13, ITEMS = 14, BACK = 15, ASK = 16;
	public static final int T_WORK = 90, T_HOBBY = 91, T_DREAM = 92, T_SKILL = 93, T_HOME = 94, T_NEIGHBOURS = 95, T_STORY = 96, T_ADVICE = 97,
			T_WEATHER = 98, T_FOOD = 99, T_FEELING = 100, T_PLANS = 101;
	public static final int C_HOME = 30, C_WORK = 31, C_HOBBY = 32, C_OUTFIT = 33;
	public static final int HEAL = 70, BLESS = 71, B_REGEN = 72, B_RESIST = 73, B_LUCK = 74, PRAY = 75, B_STRENGTH = 76;
	public static final int D_SUPPORT = 40, D_JOKE = 41, D_ADVICE = 42;
	public static final int S_GENTLE = 50, S_WHY = 51, S_LIKE = 52, S_SPACE = 53, S_APOLOGISE = 54, S_DAY = 55;

	// CHEERFUL, SHY, ADVENTUROUS, HOMEBODY, GRUMPY, ROMANTIC
	private static final int[] JOKE_ODDS = {85, 45, 70, 55, 25, 60};
	private static final int[] COMPLIMENT_ODDS = {80, 75, 75, 75, 45, 90};
	private static final int[] FLIRT_ODDS = {85, 60, 80, 75, 50, 98};
	private static final int[] BEST_DEEP = {D_JOKE, D_SUPPORT, D_ADVICE, D_ADVICE, D_ADVICE, D_SUPPORT};

	private static int ti(HearthmanEntity h) {
		Trait t = h.getTrait();
		return t == null ? 0 : t.ordinal();
	}

	private static String pick(RandomSource r, String... lines) {
		return lines[r.nextInt(lines.length)];
	}

	// ------------------------------------------------------------------ the menu

	public static void open(HearthmanEntity h, ServerPlayer p, String line) {
		if (line == null) line = greeting(h, p);
		HearthNet.open(p, h, h.getName().getString(), line, mainOptions(h, p));
	}

	private static String greeting(HearthmanEntity h, ServerPlayer p) {
		RandomSource r = h.getRandom();
		if (h.isStalker()) {
			if (h.isStalkerAngry()) return "He stares at you, jaw tight. The air feels cold.";
			if (h.isMarried()) return pick(r, "\"There you are.\" He smiles, almost shyly.", "\"I was just thinking of you.\"");
			return pick(r, "He turns to you at once. \"...Yes?\"", "\"I was watching. I mean... I was nearby.\"");
		}
		if (h.isSpouseOf(p)) {
			if (h.isGlum()) return "\"Oh, hi, love. Sorry, I'm not feeling quite myself.\"";
			return pick(r, "\"There's my favourite person!\" ♥", "\"Hello, love. What's on your mind?\"", "\"Come to chat? Good.\"");
		}
		if (h.isKid()) return pick(r, "\"Hi! Wanna play?\"", "\"Hello! I saw a butterfly today!\"");
		if (h.isGlum()) return pick(r, "\"Mm. Hello.\"", "\"Oh. It's you. Not my best day, I'm afraid.\"");
		return switch (h.getJob()) {
			case NOBLE -> "\"Yes? Do be brief.\"";
			case KNIGHT -> "\"Citizen.\" He nods curtly.";
			case ELDER -> "\"Ah, come and sit a while, dear.\"";
			case TRAVELER -> "\"Well met! Rest your feet a moment.\"";
			default -> pick(r, "\"Hello there!\"", "\"Oh, hello!\"", "\"Good to see you.\"");
		};
	}

	public static List<Opt> mainOptions(HearthmanEntity h, ServerPlayer p) {
		List<Opt> o = new ArrayList<>();
		if (h.isStalker()) {
			o.add(new Opt(S_GENTLE, "Talk gently"));
			o.add(new Opt(S_WHY, "Ask why he follows you"));
			if (h.isStalkerAngry()) {
				o.add(new Opt(S_APOLOGISE, "Apologise"));
			} else {
				o.add(new Opt(S_LIKE, "Say you like him"));
				o.add(new Opt(S_SPACE, "Ask for some space"));
			}
			if (h.isMarried()) {
				o.add(new Opt(S_DAY, "Talk about your day"));
				o.add(new Opt(KISS, "Kiss him"));
			}
			o.add(new Opt(ITEMS, "Ask what he's collected"));
			o.add(new Opt(INFO, "Info card"));
			return o;
		}
		if (h.isSpouseOf(p)) {
			o.add(new Opt(CHAT, "Chat"));
			o.add(new Opt(DAY, "Ask about their day"));
			o.add(new Opt(COMPLIMENT, "Compliment..."));
			o.add(new Opt(JOKE, "Tell a joke"));
			o.add(new Opt(GOSSIP, "Gossip"));
			o.add(new Opt(FLIRT, "Flirt"));
			o.add(new Opt(ASK, "Ask about..."));
			o.add(new Opt(DEEP, "Deep talk"));
			o.add(new Opt(ARGUE, "Pick a fight"));
			o.add(new Opt(HUG, "Hug"));
			o.add(new Opt(KISS, "Kiss"));
			o.add(new Opt(FOLLOW, h.isFollowingPlayer() ? "Ask them to stay" : "Ask them to follow"));
			o.add(new Opt(ITEMS, "Ask what they've gathered"));
			o.add(new Opt(INFO, "Info card"));
			return o;
		}
		if (h.getJob() == Job.HEALER) {
			o.add(new Opt(CHAT, "Chat"));
			o.add(new Opt(HEAL, "Ask for healing"));
			o.add(new Opt(TRADE, "Buy: " + deal(Job.HEALER).describe()));
			o.add(new Opt(GOSSIP, "Gossip"));
			o.add(new Opt(INFO, "Info card"));
			return o;
		}
		if (h.getJob() == Job.PRIEST) {
			o.add(new Opt(CHAT, "Chat"));
			o.add(new Opt(BLESS, "Ask for a blessing (1 gold ingot or flower)"));
			o.add(new Opt(PRAY, "Pray for peace (1 gold ingot)"));
			o.add(new Opt(GOSSIP, "Gossip"));
			o.add(new Opt(INFO, "Info card"));
			return o;
		}
		if (h.isKid()) {
			o.add(new Opt(CHAT, "Chat"));
			o.add(new Opt(JOKE, "Tell a joke"));
			o.add(new Opt(T_STORY, "Ask for a story"));
			o.add(new Opt(HUG, "Hug"));
			o.add(new Opt(INFO, "Info card"));
			return o;
		}
		o.add(new Opt(CHAT, "Chat"));
		o.add(new Opt(GOSSIP, h.getJob() == Job.TRAVELER ? "News from the road" : "Gossip"));
		o.add(new Opt(COMPLIMENT, "Compliment..."));
		o.add(new Opt(ASK, "Ask about..."));
		if (hasWares(h)) o.add(new Opt(TRADE, "Trade: " + dealFor(h).describe()));
		o.add(new Opt(INFO, "Info card"));
		return o;
	}

	// ------------------------------------------------------------------ choices

	public static void choose(HearthmanEntity h, ServerPlayer p, int id) {
		if (h.isInfant() || h.isCaptive()) return;
		if (id >= S_GENTLE && id <= S_DAY && h.isStalker()) {
			open(h, p, h.stalkerConverse(id, p));
			return;
		}
		RandomSource r = h.getRandom();
		String reply;
		switch (id) {
			case BACK -> {
				open(h, p, null);
				return;
			}
			case CHAT -> reply = chat(h, p);
			case DAY -> reply = day(h, p);
			case COMPLIMENT -> {
				List<Opt> sub = new ArrayList<>();
				sub.add(new Opt(C_HOME, "Their home"));
				sub.add(new Opt(C_WORK, "Their work"));
				sub.add(new Opt(C_HOBBY, "Their hobby"));
				sub.add(new Opt(C_OUTFIT, "Their outfit"));
				sub.add(new Opt(BACK, "Never mind"));
				HearthNet.open(p, h, h.getName().getString(), "\"Oh? What did you want to say?\"", sub);
				return;
			}
			case ASK -> {
				List<Opt> sub = new ArrayList<>();
				sub.add(new Opt(T_WORK, "Their work"));
				sub.add(new Opt(T_HOBBY, "Their hobby"));
				sub.add(new Opt(T_DREAM, "Their dream in life"));
				sub.add(new Opt(T_SKILL, "How good they are"));
				sub.add(new Opt(T_FEELING, "How they feel"));
				sub.add(new Opt(T_HOME, "Their home and family"));
				sub.add(new Opt(T_NEIGHBOURS, "The neighbours"));
				sub.add(new Opt(T_FOOD, "Favourite food"));
				sub.add(new Opt(T_WEATHER, "The weather"));
				sub.add(new Opt(T_PLANS, "Their plans"));
				sub.add(new Opt(T_STORY, "Ask for a story"));
				sub.add(new Opt(T_ADVICE, "Ask for advice"));
				sub.add(new Opt(BACK, "Never mind"));
				HearthNet.open(p, h, h.getName().getString(), "\"What would you like to know?\"", sub);
				return;
			}
			case T_WORK, T_HOBBY, T_DREAM, T_SKILL, T_HOME, T_NEIGHBOURS, T_STORY, T_ADVICE, T_WEATHER, T_FOOD, T_FEELING, T_PLANS ->
				reply = topic(h, p, id);
			case C_HOME, C_WORK, C_HOBBY, C_OUTFIT -> reply = compliment(h, p, id);
			case JOKE -> reply = joke(h, p);
			case GOSSIP -> reply = gossip(h);
			case FLIRT -> reply = flirt(h, p);
			case DEEP -> {
				if (h.talkTired()) {
					open(h, p, "\"I'm talked out for today, love. Tomorrow?\"");
					return;
				}
				List<Opt> sub = new ArrayList<>();
				sub.add(new Opt(D_SUPPORT, "Listen and reassure them"));
				sub.add(new Opt(D_JOKE, "Lighten it with a joke"));
				sub.add(new Opt(D_ADVICE, "Give practical advice"));
				sub.add(new Opt(BACK, "Change the subject"));
				HearthNet.open(p, h, h.getName().getString(), worry(h), sub);
				return;
			}
			case D_SUPPORT, D_JOKE, D_ADVICE -> {
				reply = deep(h, p, id);
				// a heartfelt talk with someone who trusts you can bring out their secret
				if (!h.isSecretKnown() && !h.isKid() && h.getFeeling(p.getUUID()) >= 5 && id == BEST_DEEP[ti(h)]) {
					h.revealSecret();
					reply += "\n\"...There's something I've never told anyone. " + h.secret().confession + "\" (secret learned: "
							+ h.secret().title.toLowerCase() + ")";
				}
			}
			case ARGUE -> reply = argue(h, p);
			case HUG -> {
				h.doCuddle(p, false);
				reply = "*" + h.getName().getString() + " gives you a warm hug.*";
			}
			case KISS -> {
				h.doCuddle(p, true);
				reply = h.isStalker() ? "*He goes bright red, then smiles.*" : "*A kiss. ♥*";
			}
			case FOLLOW -> reply = h.toggleFollowing()
					? "\"Of course. Lead the way, love.\" (they will follow you)"
					: "\"I'll keep things going here.\" (they will stay and work)";
			case ITEMS -> {
				int moved = h.collectFor(p);
				reply = moved > 0 ? "\"Here, this is everything I gathered.\" (" + moved + " items)" : "\"Nothing yet, sorry.\"";
			}
			case TRADE -> reply = trade(h, p);
			case HEAL -> reply = heal(h, p);
			case BLESS -> {
				List<Opt> sub = new ArrayList<>();
				sub.add(new Opt(B_REGEN, "Vitality (regeneration, 3 min)"));
				sub.add(new Opt(B_RESIST, "Protection (resistance, 10 min)"));
				sub.add(new Opt(B_LUCK, "Fortune (luck, 15 min)"));
				sub.add(new Opt(B_STRENGTH, "Courage (strength, 5 min)"));
				sub.add(new Opt(BACK, "Not now"));
				HearthNet.open(p, h, h.getName().getString(), "\"Which blessing do you seek?\"", sub);
				return;
			}
			case B_REGEN, B_RESIST, B_LUCK, B_STRENGTH -> reply = bless(h, p, id);
			case PRAY -> reply = pray(h, p);
			case INFO -> {
				h.showCardPublic(p);
				reply = "(Their info card is in the chat.)";
			}
			default -> {
				return;
			}
		}
		open(h, p, reply);
	}

	// ------------------------------------------------------------------ replies

	private static String topic(HearthmanEntity h, ServerPlayer p, int id) {
		RandomSource r = h.getRandom();
		if (h.talkTired()) return "\"Mm, I think I've said all I can for today.\"";
		String line;
		switch (id) {
			case T_WORK -> line = h.getJob() == Job.UNEMPLOYED ? "\"I'm between jobs. " + jobLine(h).replace("\"", "") + "\""
					: "\"I'm the village " + h.getJob().name().toLowerCase() + ". " + jobLine(h).replace("\"", "") + "\"";
			case T_HOBBY -> {
				Hobby hb = h.getHobby();
				line = "\"I love " + hb.title.toLowerCase() + ". " + hb.lines[r.nextInt(hb.lines.length)] + "\"";
			}
			case T_DREAM -> {
				Ambition a = h.ambition();
				line = "\"My dream? To " + a.text + ". " + (h.ambitionProgress() > 0 ? "I'm already working on it!" : "I haven't started yet.") + "\"";
			}
			case T_SKILL -> {
				int lv = h.skillLevel();
				line = lv >= 4 ? "\"Modestly? I'm among the best in the valley.\""
						: lv >= 2 ? "\"I know my way around. Still learning every day.\""
						: "\"Oh, I'm only getting started, really.\"";
			}
			case T_FEELING -> line = h.isGlum() ? "\"Not great, honestly. Thank you for asking.\""
					: pick(r, "\"Quite well, thank you!\"", "\"Content. It's a good day.\"", "\"Can't complain.\"");
			case T_HOME -> line = h.isMarried()
					? pick(r, "\"Home is where my family is.\"", "\"Married life suits me.\"")
					: pick(r, "\"I keep a tidy little place. Come by anytime.\"", "\"Home is quiet. I like it that way.\"");
			case T_NEIGHBOURS -> line = pick(r, "\"Everyone here looks out for each other.\"", "\"I hear the neighbours talk a great deal. Mostly kindly.\"",
					"\"Some of them argue, then make up. That's village life.\"");
			case T_FOOD -> line = pick(r, "\"Warm bread and maple syrup, every time.\"", "\"A hearty stew after a long day.\"", "\"Baked potatoes. Simple, perfect.\"",
					"\"Honey cake, if I'm honest.\"");
			case T_WEATHER -> line = h.level().isThundering() ? "\"Thunder! I'm staying indoors.\""
					: h.level().isRaining() ? "\"The rain is good for the crops.\"" : "\"Fine weather. Make the most of it.\"";
			case T_PLANS -> line = h.level().isDay() ? "\"Work first, then maybe a little time for my hobby.\"" : "\"Bed soon. Tomorrow is another busy day.\"";
			case T_STORY -> line = h.isKid() ? pick(r, "\"Once a bunny found a really big carrot... and ate it!\"", "\"There's a giant in the hills. Maybe.\"")
					: pick(r, "\"Long ago a fox stole a whole pie from the hall. We never found the crumbs.\"",
							"\"They say the old castle was built in a single summer by a hundred hands.\"",
							"\"A traveller once told me the sea has a song. I've heard it. It's true.\"");
			default -> line = pick(r, "\"Be kind, work steadily, and don't skip dinner.\"", "\"Wait until morning before big decisions.\"",
					"\"Keep your friends close, and your chests sorted.\"");
		}
		h.addFeeling(p.getUUID(), 1);
		return line + "\n\n(You get on a little better.)";
	}

	private static String chat(HearthmanEntity h, ServerPlayer p) {
		RandomSource r = h.getRandom();
		boolean tired = h.talkTired();
		String line;
		int roll = r.nextInt(7);
		Trait t = h.getTrait();
		if (h.getJob() == Job.NOBLE) {
			line = pick(r, "\"The working folk have no sense of occasion.\"", "\"Our manor has stood for generations, you know.\"",
					"\"Do mind the carpets.\"");
		} else if (roll == 0) {
			Hobby hb = h.getHobby();
			line = "\"I do love " + hb.title.toLowerCase() + ". " + hb.lines[r.nextInt(hb.lines.length)] + "\"";
		} else if (roll == 1) {
			line = jobLine(h);
		} else if (roll == 2 && t != null) {
			line = traitLine(t, r);
		} else if (roll == 3) {
			line = regionLine(h.getRegion(), r);
		} else if (roll == 4 && h.level().isRaining()) {
			line = pick(r, "\"Dreadful weather, isn't it? Or lovely, depending on my mood.\"", "\"Rain's good for the crops, at least.\"");
		} else if (roll == 5 && !h.level().isDay()) {
			line = pick(r, "\"Rather late to be wandering about.\"", "\"The stars are out. Lovely, really.\"");
		} else {
			line = pick(r, "\"Not much to report. Which is nice.\"", "\"Quiet day. I don't mind quiet.\"", "\"Oh, you know. Same as ever.\"");
		}
		if (tired) return "\"Mm, I think I've said all I can for today.\"";
		h.addFeeling(p.getUUID(), h.getRegion() == 3 ? 2 : 1);   // fairy folk are very friendly
		return line + "\n\n(You get on a little better.)";
	}

	private static String jobLine(HearthmanEntity h) {
		RandomSource r = h.getRandom();
		return switch (h.getJob()) {
			case WOODCUTTER -> pick(r, "\"A good maple makes good timber, and good syrup.\"", "\"My axe is always sharp.\"");
			case FARMER -> pick(r, "\"Carrots love this soil.\"", "\"The wheat's coming in nicely this year.\"");
			case HUNTER -> pick(r, "\"The herd's healthy. That's all a hunter wants.\"", "\"Never take more than we need.\"");
			case COOK -> pick(r, "\"The trick to stew is patience.\"", "\"Fancy a bite? Come to the hall at dusk.\"");
			case KNIGHT -> pick(r, "\"Nothing gets past me, citizen.\"", "\"I patrol at all hours. Duty first.\"");
			case ELDER -> pick(r, "\"I remember when none of this was here.\"", "\"Ah, the stories I could tell you.\"");
			case BLACKSMITH -> pick(r, "\"Bring me a broken tool and an iron ingot.\"", "\"Nothing like the ring of a hammer.\"");
			case MINER -> pick(r, "\"It's cosy down there, in a dark sort of way.\"", "\"Found a good seam of coal today.\"");
			case FISHERMAN -> pick(r, "\"The sea's generous today.\"", "\"You can't hurry a fish.\"");
			case LODGEKEEPER -> pick(r, "\"A good fire keeps a village together.\"", "\"Warm syrup's the best cure for the cold.\"");
			case HEALER -> pick(r, "\"A little syrup, a few berries, and a lot of patience. That's all medicine is.\"", "\"Nobody should suffer when a draught will do.\"");
			case PRIEST -> pick(r, "\"Peace be with you, friend.\"", "\"The bell rings at dusk, as it always has.\"");
			case TEACHER -> pick(r, "\"School runs from the bright morning until midday. Every little one is welcome.\"", "\"Teaching is the best job in the world.\"");
			case UNEMPLOYED -> pick(r, "\"Between jobs at the moment. Plenty of time for a chat!\"", "\"I quit the old trade. Honestly? It feels good.\"");
			case SORTER -> pick(r, "\"Sixty-four to a stack, and every stack in its place.\"", "\"A tidy chest is a happy chest.\"");
			case TRAVELER -> pick(r, "\"I've walked these roads more times than I can count.\"", "\"Every village has its own smell. Bread, mostly.\"");
			default -> "\"Busy, busy.\"";
		};
	}

	private static String traitLine(Trait t, RandomSource r) {
		return switch (t) {
			case CHEERFUL -> pick(r, "\"Every day's a good day if you let it be!\"", "\"I woke up smiling. Can't explain it.\"");
			case SHY -> pick(r, "\"Oh. Um. Hello. I'm... fine.\"", "\"Sorry, I'm not very good at this.\"");
			case ADVENTUROUS -> pick(r, "\"I've half a mind to see what's past the next hill.\"", "\"Ever wonder what's over the mountains?\"");
			case HOMEBODY -> pick(r, "\"Nothing like home. Nothing at all.\"", "\"I never feel right far from my own hearth.\"");
			case GRUMPY -> pick(r, "\"Hmph. Well. I suppose you can stay.\"", "\"Don't expect me to smile.\"");
			case ROMANTIC -> pick(r, "\"The sunset was positively poetic today.\"", "\"Have you ever felt your heart skip at a flower?\"");
		};
	}

	private static String regionLine(int region, RandomSource r) {
		return switch (region) {
			case 1 -> pick(r, "\"I love the sound of the waves.\"", "\"Sand in everything. You get used to it.\"", "\"That lighthouse has never failed us.\"");
			case 2 -> pick(r, "\"Nothing like the hot spring after a cold day.\"", "\"The snow's soft this year.\"", "\"Keep your hands warm, friend.\"");
			case 3 -> pick(r, "\"Oh, a visitor! Do stay for soup!\"", "\"The mushrooms hum when it's going to rain.\"", "\"Everyone is a friend here. Even you!\"", "\"Mind the fairy ring. We dance there at dusk.\"");
			default -> pick(r, "\"Maple Hollow is the prettiest place there is.\"", "\"Have you seen the pink lakes at dusk?\"", "\"The butterflies are back.\"");
		};
	}

	private static String day(HearthmanEntity h, ServerPlayer p) {
		RandomSource r = h.getRandom();
		if (h.talkTired()) return "\"Ask me tomorrow, love. I'm all talked out.\"";
		StringBuilder sb = new StringBuilder();
		if (h.hobbyDoneToday()) sb.append("\"I spent a lovely while ").append(h.getHobby().title.toLowerCase()).append(". ");
		else sb.append("\"Mostly work today. ");
		sb.append(jobLine(h).replace("\"", ""));
		String mem = h.lastMemory();
		if (mem != null) sb.append(" And, ").append(mem.toLowerCase()).append(".");
		if (h.isGlum()) sb.append(" Though I've felt a bit low, if I'm honest.");
		sb.append("\"");
		h.addFeeling(p.getUUID(), 1);
		return sb + "\n\n(They love that you asked.)";
	}

	private static String compliment(HearthmanEntity h, ServerPlayer p, int id) {
		RandomSource r = h.getRandom();
		if (h.talkTired()) return "\"You're sweet, but let's talk later.\"";
		int fav = Math.floorMod(h.getUUID().hashCode(), 4);
		int topic = id - C_HOME;
		boolean loved = fav == topic;
		int odds = COMPLIMENT_ODDS[ti(h)] + (loved ? 40 : 0) - (h.getJob() == Job.NOBLE ? 20 : 0);
		String what = switch (id) {
			case C_HOME -> "home";
			case C_WORK -> "work";
			case C_HOBBY -> "hobby";
			default -> "outfit";
		};
		if (r.nextInt(100) < odds) {
			h.addFeeling(p.getUUID(), loved ? 2 : 1);
			h.hearts(loved ? 6 : 3);
			h.chatJealousy(p, 1);
			String line = switch (id) {
				case C_HOME -> pick(r, "\"You think so? I did put a lot into it.\"", "\"A home's only as good as what's in it. Thank you.\"");
				case C_WORK -> pick(r, "\"That means a lot. Hard work gets noticed, sometimes.\"", "\"Well! I'll try to deserve it.\"");
				case C_HOBBY -> pick(r, "\"You noticed? Most don't!\"", "\"I'm happy someone appreciates it.\"");
				default -> pick(r, "\"Oh! This old thing?\" They smooth their sleeve, smiling.", "\"I was hoping someone would notice.\"");
			};
			return line + (loved ? "\n\n(Their favourite thing to hear! +2)" : "\n\n(They're pleased.)");
		}
		h.sparks(net.minecraft.core.particles.ParticleTypes.SMOKE, 3);
		return pick(r, "\"Hm. Flattery won't get you far.\"", "\"If you say so.\"", "\"...Is that meant to be a compliment?\"")
				+ "\n\n(That didn't land. Their " + what + " isn't what they care about most.)";
	}

	private static String joke(HearthmanEntity h, ServerPlayer p) {
		RandomSource r = h.getRandom();
		if (h.talkTired()) return "\"Ha. I'll save the laugh for tomorrow.\"";
		if (h.isKid() || r.nextInt(100) < JOKE_ODDS[ti(h)]) {
			h.addFeeling(p.getUUID(), 1);
			h.hearts(3);
			h.speak("Ha ha!");
			return pick(r, "They burst out laughing. \"Why did the creeper cross the road? ...Oh, you tell it better!\"",
					"\"Ha! Oh, I needed that.\"", "They snort, then cover their mouth. \"Sorry! That was good.\"")
					+ "\n\n(They enjoyed that.)";
		}
		h.addFeeling(p.getUUID(), 0);
		return pick(r, "A long, polite silence. \"...Right.\"", "\"I don't think I get it.\"", "They look at you blankly. \"Was that the end?\"")
				+ "\n\n(Not everyone shares your sense of humour.)";
	}

	private static String gossip(HearthmanEntity h) {
		RandomSource r = h.getRandom();
		String g = h.pickGossip();
		if (g != null) return "\"Did you hear? " + g + ".\"";
		return pick(r, "\"Nothing new, I'm afraid. It's been peaceful.\"", "\"Haven't heard a thing. Check back later.\"",
				"\"Quiet lately. Suspiciously quiet.\"");
	}

	private static String flirt(HearthmanEntity h, ServerPlayer p) {
		RandomSource r = h.getRandom();
		if (h.talkTired()) return "\"Save some charm for tomorrow, love.\"";
		if (r.nextInt(100) < FLIRT_ODDS[ti(h)]) {
			h.addFeeling(p.getUUID(), 1);
			h.hearts(8);
			h.chatJealousy(p, 2);
			return pick(r, "They go pink to the ears. \"Stop it. ...No, don't.\"", "\"You're quite something, you know.\"",
					"\"Careful. I might never let you leave.\"") + "\n\n(♥)";
		}
		return pick(r, "\"Not now, love, I'm up to my elbows in chores.\"", "\"Mm, ask me again when I've eaten.\"")
				+ "\n\n(They weren't in the mood.)";
	}

	private static String worry(HearthmanEntity h) {
		Trait t = h.getTrait();
		if (t == null) t = Trait.CHEERFUL;
		return switch (t) {
			case CHEERFUL -> "\"I'm always the one cheering everyone up... who cheers me up?\"";
			case SHY -> "\"I never know what to say around people. Do I seem odd?\"";
			case ADVENTUROUS -> "\"Sometimes the village feels too small for me.\"";
			case HOMEBODY -> "\"I fret over every little thing at home. Is that silly?\"";
			case GRUMPY -> "\"I know I snap at people. I don't mean to.\"";
			case ROMANTIC -> "\"Do you think we'll still be like this in fifty years?\"";
		};
	}

	private static String deep(HearthmanEntity h, ServerPlayer p, int id) {
		RandomSource r = h.getRandom();
		int best = BEST_DEEP[ti(h)];
		if (id == best) {
			h.addFeeling(p.getUUID(), 2);
			h.hearts(10);
			h.remember("Had a heart-to-heart with " + p.getName().getString());
			return pick(r, "Their eyes shine. \"That's exactly what I needed to hear.\"", "\"You really listen. Thank you, truly.\"")
					+ "\n\n(A heart-to-heart. +2)";
		}
		if (id == D_SUPPORT) {
			h.addFeeling(p.getUUID(), 1);
			h.hearts(4);
			return "\"That's kind of you. It helps a little.\"\n\n(They appreciate it.)";
		}
		return pick(r, "\"...Thanks, I suppose.\"", "\"That's not quite it, but I appreciate the effort.\"")
				+ "\n\n(Not what they hoped for.)";
	}

	private static String argue(HearthmanEntity h, ServerPlayer p) {
		RandomSource r = h.getRandom();
		h.addFeeling(p.getUUID(), -2);
		h.sparks(net.minecraft.core.particles.ParticleTypes.ANGRY_VILLAGER, 4);
		h.speak("Hmph!");
		h.remember("Had a quarrel with " + p.getName().getString());
		return pick(r, "\"Oh, so that's how it is? Fine!\"", "\"I can't believe you said that.\"", "They fold their arms and glare.")
				+ "\n\n(-2. A hug or a gift will mend it.)";
	}

	// ------------------------------------------------------------------ trading

	public record Deal(int cost, Item item, int count, String label) {
		public String describe() {
			return cost + " gold nugget" + (cost > 1 ? "s" : "") + " for " + label;
		}
	}

	/** The wares of this particular villager: fairy folk sell mushrooms and mushroom soup. */
	public static Deal dealFor(HearthmanEntity h) {
		if (h.getRegion() == 3) {
			switch (h.getJob()) {
				case FARMER -> {
					return new Deal(1, Items.RED_MUSHROOM, 8, "8 mushrooms");
				}
				case COOK -> {
					return new Deal(2, Items.MUSHROOM_STEW, 3, "3 mushroom soups");
				}
				case TRAVELER -> {
					return new Deal(3, Items.MUSHROOM_STEW, 6, "6 mushroom soups");
				}
				default -> {
				}
			}
		}
		return deal(h.getJob());
	}

	public static Deal deal(Job job) {
		return switch (job) {
			case WOODCUTTER -> new Deal(2, ModBlocks.MAPLE_LOG.asItem(), 8, "8 maple logs");
			case FARMER -> new Deal(2, Items.CARROT, 12, "12 carrots");
			case HUNTER -> new Deal(3, Items.COOKED_PORKCHOP, 4, "4 cooked porkchops");
			case COOK -> new Deal(3, ModItems.HEARTH_STEW, 2, "2 hearth stews");
			case BLACKSMITH -> new Deal(4, Items.IRON_INGOT, 3, "3 iron ingots");
			case MINER -> new Deal(3, Items.COAL, 6, "6 coal");
			case FISHERMAN -> new Deal(2, Items.COOKED_COD, 6, "6 cooked cod");
			case LODGEKEEPER -> new Deal(3, ModItems.MAPLE_SYRUP, 2, "2 maple syrups");
			case TRAVELER -> new Deal(6, Items.COMPASS, 1, "a compass");
			case HEALER -> new Deal(4, ModItems.HEALING_DRAUGHT, 1, "a healing draught");
			default -> null;
		};
	}

	/** Rare: a villager only has something to sell on about a quarter of days. Travellers always do. */
	public static boolean hasWares(HearthmanEntity h) {
		if (dealFor(h) == null || h.isKid()) return false;
		if (h.getJob() == Job.TRAVELER || h.getJob() == Job.HEALER) return true;
		if (h.getRegion() == 3 && (h.getJob() == Job.FARMER || h.getJob() == Job.COOK)) return true;   // fairy folk always have something to sell
		long day = h.level().getDayTime() / 24000L;
		return Math.floorMod(h.getUUID().hashCode() * 31L + day * 17L, 4L) == 0;
	}

	private static String trade(HearthmanEntity h, ServerPlayer p) {
		Deal d = dealFor(h);
		if (d == null || !hasWares(h)) return "\"Nothing to sell today, I'm afraid.\"";
		int have = 0;
		for (ItemStack s : p.getInventory().items) if (s.is(Items.GOLD_NUGGET)) have += s.getCount();
		if (have < d.cost()) return "\"That'll be " + d.cost() + " gold nuggets. Come back when you have them.\"";
		int left = d.cost();
		for (ItemStack s : p.getInventory().items) {
			if (left <= 0) break;
			if (!s.is(Items.GOLD_NUGGET)) continue;
			int take = Math.min(left, s.getCount());
			s.shrink(take);
			left -= take;
		}
		ItemStack out = new ItemStack(d.item(), d.count());
		if (!p.getInventory().add(out)) p.drop(out, false);
		h.level().playSound(null, h.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.8f, 1.3f);
		h.addFeeling(p.getUUID(), 1);
		h.speak("Pleasure doing business!");
		return "\"A pleasure!\" You hand over " + d.cost() + " gold nuggets and receive " + d.label() + ".";
	}

	private static final java.util.Map<java.util.UUID, Long> HEAL_COOL = new java.util.HashMap<>();
	private static final java.util.Map<java.util.UUID, Long> BLESS_DAY = new java.util.HashMap<>();

	private static String heal(HearthmanEntity h, ServerPlayer p) {
		long now = h.level().getGameTime();
		if (p.getHealth() >= p.getMaxHealth()) return "\"You look perfectly healthy to me. Come back if you're hurt.\"";
		Long last = HEAL_COOL.get(p.getUUID());
		if (last != null && now - last < 1200L) return "\"Give it a moment, I've only just tended you. Or buy a draught.\"";
		HEAL_COOL.put(p.getUUID(), now);
		p.heal(p.getMaxHealth() * 0.6f);
		h.hearts(6);
		h.level().playSound(null, h.blockPosition(), SoundEvents.BREWING_STAND_BREW, SoundSource.NEUTRAL, 0.8f, 1.2f);
		h.speak("There, all better.");
		h.addFeeling(p.getUUID(), 1);
		return "She hums as she tends your wounds. \"There. Rest a little, and eat well.\"\n\n(You are healed.)";
	}

	private static boolean payOffering(ServerPlayer p) {
		for (ItemStack s : p.getInventory().items) {
			if (s.is(Items.GOLD_INGOT) || s.is(net.minecraft.tags.ItemTags.FLOWERS)) {
				s.shrink(1);
				return true;
			}
		}
		return false;
	}

	private static String bless(HearthmanEntity h, ServerPlayer p, int id) {
		long day = h.level().getDayTime() / 24000L;
		Long last = BLESS_DAY.get(p.getUUID());
		if (last != null && last == day) return "\"The blessing still rests on you, child. Come again tomorrow.\"";
		if (!payOffering(p)) return "\"An offering first, child: a gold ingot, or a flower from the field.\"";
		BLESS_DAY.put(p.getUUID(), day);
		switch (id) {
			case B_REGEN -> p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 3600, 0));
			case B_RESIST -> p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 12000, 0));
			case B_LUCK -> p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.LUCK, 18000, 0));
			default -> p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST, 6000, 0));
		}
		h.level().playSound(null, h.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 1.0f, 1.0f);
		h.hearts(8);
		h.speak("Go in peace.");
		h.addFeeling(p.getUUID(), 1);
		return "He rests a hand on your head. \"May the hearth keep you warm.\"\n\n(Blessed! You feel it settle over you.)";
	}

	private static String pray(HearthmanEntity h, ServerPlayer p) {
		boolean paid = false;
		for (ItemStack s : p.getInventory().items) {
			if (s.is(Items.GOLD_INGOT)) {
				s.shrink(1);
				paid = true;
				break;
			}
		}
		if (!paid) return "\"A gold ingot for the poor box, and I will pray for peace.\"";
		int calmed = h.pacifyStalkers(p);
		h.level().playSound(null, h.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 1.0f, 0.8f);
		if (calmed > 0) return "He bows his head and prays for a long while. \"Something troubled has been eased.\"\n\n(A furious Stalker of yours calms down.)";
		return "He prays quietly for the village, and for you. \"Peace to all.\"";
	}

	private Conversation() {}
}
