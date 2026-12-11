package com.hearthfolk.registry;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

import java.util.ArrayList;
import java.util.List;

/** The Hearthfolk Handbook: a real written book, given to each player once and found in the creative tab. */
public final class Handbook {
	private static final String[] PAGES = {
			"HEARTHFOLK HANDBOOK\n\nA guide to the folk of Maple Hollow, their feelings, their jobs and the dangers beyond the trees.\n\nContents:\n1 Neighbours\n2 Gifts\n3 Marriage\n4 Eating\n5 Jobs\n6 Needs and babies\n7 Personalities\n8 Cooking\n9 Together time\n10 Hugs and kisses\n11 Nobles and scandal\n12 Daily life\n13 The Stalker\n14 Marauders",
			"NEIGHBOURS\n\nHearthfolk live in hamlets and in Castle Hearthhold to the west. Right-click one with a Book to read their info card: mood, likes and dislikes.\n\nKnights guard against monsters. Elders tell stories. Little ones play tag.",
			"GIFTS\n\nHold a gift and right-click. Favourite gifts earn the most affection. Disliked gifts, like flowers for a knight or rotten food for anyone, make them upset.\n\nGiving one neighbour a gift can make others jealous.",
			"MARRIAGE\n\nAt five hearts, give a Wedding Ring (gold ingots and an amethyst shard). The whole village cheers with bells and petals.\n\nMarried couples may have children. Men and women can both be married. Knights and elders never marry. The Stalker will, but only when his feelings are full (see his page).",
			"EATING\n\nHearthfolk heal only by eating. Hurt ones eat from their pockets or from the larder chest in the Great Hall. Keep it stocked!\n\nHearth Stew heals best. Maple Sap (tap a log with a glass bottle) cooks into Maple Syrup.",
			"JOBS\n\nWoodcutters fell trees. Gardeners tend crops. Hunters keep the pigs. Cooks use the hearth.\n\nThe Blacksmith works the anvil. Hold a damaged tool and right-click for a repair: one iron ingot mends a quarter.\n\nCave Miners go down the village mine in a group and stay two days, coming home at the second sundown. The mine has two levels, side tunnels and a hidden chest or two. Their haul goes in the great hall chest; iron and coal go to the smith.",
			"NEEDS AND BABIES\n\nEvery villager has a Food bar and a Clean bar above their head. Hunger falls steadily; hungry folk eat from their pockets or the larder. Cleanliness falls very slowly; grubby folk take a quick dip in a pond.\n\nBabies grow into toddlers after two days and into adults after five.\n\nSneak and right-click a baby to pick it up. Hold sneak for a moment to set it down.",
			"PERSONALITIES AND DRAMA\n\nEvery villager has a personality: Cheerful, Shy, Adventurous, Homebody, Grumpy or Romantic. It shows on the info card and changes how they react.\n\nA spouse you ignore for days will come looking for you. Marry someone else and your other spouses are heartbroken and sulk until they calm down, or until you win them back with a gift.\n\nTheir Memories are listed on the info card.",
			"COOKING\n\nCombine ordinary foods for named dishes, such as a cooked porkchop and sugar for Honey-Glazed Pork, or an apple and sugar for a Candied Apple.\n\nToast bread, bake apples, roast carrots or warm a pumpkin pie in a campfire, smoker or furnace. Village cooks make dishes from the larder too.",
			"TOGETHER TIME\n\nNow and then a spouse will invite you to fish or have a picnic, or will come to find you after days apart.\n\nFollow them and stay close for about half a minute. When it is done they thank you, give you a little gift, and make a memory.",
			"HUGS AND KISSES\n\nRight-click a little one for a hug. Sneak and right-click any neighbour for a hug. Right-click your spouse for a kiss.\n\nA daily hug warms their feelings for you. Folk wave when you walk by, cheer at weddings and tremble when Marauders come near.",
			"NOBLES AND SCANDAL\n\nTwo grand manors stand in the south-east corner. The noble families look down on the working folk, and the working folk resent them: when they meet they trade barbs and their feelings sour.\n\nVillagers speak in little quotes beside their names. Marry a second person and the whole village hears of it: a scandal. For a few days most folk give you the cold shoulder. A favourite gift thaws them a little.",
			"DAILY LIFE\n\nMornings are for work. In the afternoon folk have free time: each villager has a hobby (reading, flower gardening, whittling, singing or birdwatching) and may stop to chat. At dusk the village gathers in the great hall for dinner, where news travels from table to table.\n\nMoods matter. Hungry, dirty or scandalised folk turn glum and sigh; well-fed, happy ones hum. Spouses may now invite you to cook together beside a campfire.\n\nSingle neighbours of the opposite sex who grow fond of each other can fall in love and marry on their own, with no help from you. Married villagers will say no to your ring. A married village couple welcomes a baby every two days, up to three.\n\nEvery seventh day of marriage your spouse walks over to celebrate your anniversary. Gifts are handed to you in person.\n\nParents scoop up their babies and carry them for a while, and toddlers stay close to mum and dad.",
			"THE STALKER\n\nOnce he spots you he follows you everywhere, even through portals. Feed him flowers and treats.\n\nNeglect him, or hit him, and his feelings sour. He is jealous: be sweet to someone else and he notices. When his feelings turn he is furious: he warns you first, then runs faster and hits much harder, more so with every grudge. A gift can still calm him in time.\n\nWin him over completely (full hearts) and he will accept a Wedding Ring. A married Stalker gives daily gifts and anniversaries like any spouse, but if you marry someone else his heart breaks and he turns furious.",
			"MARAUDERS\n\nDark raiders from tower outposts. They hate the player, grown men and elders, but leave women and children alone.\n\nThey raid at dusk. If the men fall, they carry women off to their outpost cage. A captive not rescued within eight days is lost, and little Marauders are born in her place.",
			"RESCUE\n\nA captive woman stands frozen in the outpost cage. Defeat the guards, open the gate and right-click her to set her free.\n\nShe will remember who came for her.\n\nThe gamerule hearthfolkRaids turns raids off."
	};

	public static ItemStack create() {
		ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
		List<Filterable<Component>> pages = new ArrayList<>();
		for (String p : PAGES) pages.add(Filterable.passThrough(Component.literal(p)));
		book.set(DataComponents.WRITTEN_BOOK_CONTENT,
				new WrittenBookContent(Filterable.passThrough("Hearthfolk Handbook"), "The Hearth Keeper", 0, pages, true));
		return book;
	}

	private Handbook() {}
}
