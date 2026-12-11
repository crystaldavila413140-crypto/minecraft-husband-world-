package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.SocialLife;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/**
 * Hearthfolk wander over to each other to chat (in real back-and-forth speech bubbles), flirt with their crush,
 * look after a hurt neighbour, squabble, get jealous, make up, and even pay each other visits.
 * Every meeting changes how they feel about each other.
 */
public class NeighborSocialGoal extends Goal {
	private enum Kind {CHAT, CARE, SQUABBLE, FLIRT, JEALOUS, MAKEUP}

	private static final String[] CHAT_LINES = {"Lovely weather.", "How's the family?", "Busy day!", "Did you hear the bell?", "Nice to see you."};
	private static final String[] SNOB_LINES = {"Mind the hem, peasant.", "The help uses the back path.", "Your boots are on my road.", "Such manners. Dreadful."};
	private static final String[] WORKER_LINES = {"Fancy coats don't fill bellies.", "Must be nice, never lifting a finger.", "Hmph, high and mighty.", "Go and polish your gold."};

	private final HearthmanEntity mob;
	private HearthmanEntity other;
	private Kind kind;
	private boolean visit;
	private int cooldown;
	private int timer;
	private int talk;
	private int talkEnd;

	public NeighborSocialGoal(HearthmanEntity mob) {
		this.mob = mob;
		this.cooldown = 200 + mob.getRandom().nextInt(600);
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	private HearthmanEntity find(UUID id, double radius) {
		if (id == null) return null;
		for (HearthmanEntity e : mob.level().getEntitiesOfClass(HearthmanEntity.class, mob.getBoundingBox().inflate(radius, 8.0, radius),
				e -> e != mob && e.getUUID().equals(id) && e.isAlive() && !e.isSleeping())) {
			return e;
		}
		return null;
	}

	@Override
	public boolean canUse() {
		if (!mob.canMingle() || mob.isInfant() || mob.isKid() || mob.getTarget() != null || mob.isFollowingPlayer()) return false;
		if (mob.isGlum() && mob.getRandom().nextBoolean()) return false;
		if (cooldown > 0) {
			cooldown -= mob.getFun() < 40 ? 2 : 1;   // bored folk go looking for company sooner
			return false;
		}
		cooldown = 250 + mob.getRandom().nextInt(500);
		if (mob.secret() == com.hearthfolk.entity.SecretDrive.GOSSIP) cooldown = cooldown * 6 / 10;
		visit = false;
		other = null;
		// 1. someone is angry about a rival
		UUID rival = mob.takeJealousy();
		HearthmanEntity r = find(rival, 32.0);
		if (r != null) {
			other = r;
			kind = Kind.JEALOUS;
			return true;
		}
		// 2. time to make up after a row
		UUID mu = mob.takeMakeUp();
		HearthmanEntity m = find(mu, 40.0);
		if (m != null) {
			other = m;
			kind = Kind.MAKEUP;
			return true;
		}
		// 3. who is nearby
		List<HearthmanEntity> near = mob.level().getEntitiesOfClass(HearthmanEntity.class,
				mob.getBoundingBox().inflate(22.0, 4.0, 22.0),
				e -> e != mob && e.isAlive() && !e.isKid() && !e.isSleeping() && !e.isInfant());
		// sometimes go and visit a friend who lives further off
		if ((near.isEmpty() || mob.getRandom().nextInt(5) == 0) && !mob.isStalker()) {
			List<HearthmanEntity> far = mob.level().getEntitiesOfClass(HearthmanEntity.class,
					mob.getBoundingBox().inflate(52.0, 6.0, 52.0),
					e -> e != mob && e.isAlive() && !e.isKid() && !e.isSleeping() && !e.isInfant() && !e.isStalker()
							&& mob.distanceToSqr(e) > 22.0 * 22.0 && mob.getFeeling(e.getUUID()) >= 3);
			if (!far.isEmpty()) {
				other = far.get(mob.getRandom().nextInt(far.size()));
				visit = true;
				kind = mob.canCourt(other) ? Kind.FLIRT : Kind.CHAT;
				return true;
			}
		}
		if (near.isEmpty()) return false;
		other = near.get(mob.getRandom().nextInt(near.size()));
		// drawn to a crush, or otherwise to the single neighbour they like best
		boolean drawn = false;
		if (mob.canCourt() && (mob.secret() == com.hearthfolk.entity.SecretDrive.ROMANTIC || mob.getRandom().nextInt(3) != 0)) {
			int bestF = -1;
			for (HearthmanEntity c : near) {
				boolean isCrush = c.getUUID().equals(mob.getCrush());
				int f = mob.getFeeling(c.getUUID()) + (isCrush ? 3 : 0);
				if (mob.canCourt(c) && f > bestF) {
					bestF = f;
					other = c;
					drawn = true;
				}
			}
		}
		boolean clash = mob.isNoble() != other.isNoble();
		int f = mob.getFeeling(other.getUUID());
		if (clash) {
			// nobles and working folk can't stand each other
			if (mob.getRandom().nextInt(4) == 0) return false;
			kind = Kind.SQUABBLE;
		} else if ((other.isHurt() || (mob.secret() == com.hearthfolk.entity.SecretDrive.KIND && other.getHunger() < 40)) && f > -3 && mob.findFoodSlot() >= 0) {
			kind = Kind.CARE;
		} else if (f <= -3) {
			if (mob.getRandom().nextBoolean()) return false; // mostly keep their distance
			kind = Kind.SQUABBLE;
		} else {
			kind = (drawn || mob.canCourt(other)) && f > -3 && mob.canCourt(other) ? Kind.FLIRT : Kind.CHAT;
		}
		return true;
	}

	@Override
	public boolean canContinueToUse() {
		return other != null && other.isAlive() && timer < (visit ? 1500 : 600) && mob.canMingle();
	}

	@Override
	public void start() {
		timer = 0;
		talk = 0;
		talkEnd = 0;
		mob.getNavigation().moveTo(other, 1.0);
	}

	@Override
	public void stop() {
		other = null;
		mob.getNavigation().stop();
		cooldown = 1200 + mob.getRandom().nextInt(1800);
	}

	/** Queues what they say to each other and returns how long it lasts. */
	private int begin() {
		switch (kind) {
			case FLIRT -> {
				return SocialLife.converse(mob, other, SocialLife.FLIRT);
			}
			case JEALOUS -> {
				return SocialLife.converse(mob, other, SocialLife.JEALOUS);
			}
			case MAKEUP -> {
				return SocialLife.converse(mob, other, SocialLife.MAKEUP);
			}
			case CARE -> {
				mob.sayLater("You look hurt. Here, have something to eat.", 0);
				other.sayLater("Oh, thank you. That's kind.", 90);
				return 200;
			}
			case SQUABBLE -> {
				if (mob.isNoble() != other.isNoble()) {
					String[] up = mob.isNoble() ? SNOB_LINES : WORKER_LINES;
					String[] down = mob.isNoble() ? WORKER_LINES : SNOB_LINES;
					mob.sayLater(up[mob.getRandom().nextInt(up.length)], 0);
					other.sayLater(down[other.getRandom().nextInt(down.length)], 90);
					return 200;
				}
				return SocialLife.converse(mob, other, SocialLife.ARGUE);
			}
			default -> {
				return SocialLife.converse(mob, other, visit ? SocialLife.VISIT : SocialLife.CHAT);
			}
		}
	}

	@Override
	public void tick() {
		timer++;
		mob.getLookControl().setLookAt(other, 30.0f, 30.0f);
		if (mob.distanceToSqr(other) > 6.25) {
			if (timer % 20 == 0 || mob.getNavigation().isDone()) mob.getNavigation().moveTo(other, 1.0);
			return;
		}
		// next to each other: stop and face one another while they talk
		mob.getNavigation().stop();
		other.getNavigation().stop();
		other.getLookControl().setLookAt(mob, 30.0f, 30.0f);
		if (talk == 0) talkEnd = begin();
		talk++;
		if (talk % 20 == 0) {
			switch (kind) {
				case SQUABBLE, JEALOUS -> {
					mob.sparks(ParticleTypes.ANGRY_VILLAGER, 1);
					other.sparks(ParticleTypes.ANGRY_VILLAGER, 1);
				}
				case FLIRT -> {
					mob.sparks(ParticleTypes.HEART, 1);
					other.sparks(ParticleTypes.HEART, 1);
				}
				default -> {
					mob.sparks(ParticleTypes.NOTE, 1);
					other.sparks(ParticleTypes.NOTE, 1);
				}
			}
		}
		if (talk >= talkEnd) {
			finish();
			other = null;
		}
	}

	private void finish() {
		String a = mob.getName().getString();
		String b = other.getName().getString();
		switch (kind) {
			case CHAT, FLIRT -> {
				mob.noteChat();
				other.noteChat();
				mob.addFeeling(other.getUUID(), 1);
				other.addFeeling(mob.getUUID(), 1);
				mob.addFun(5);
				other.addFun(5);
				mob.hearts(2);
				other.hearts(2);
				String g1 = mob.pickGossip();
				String g2 = other.pickGossip();
				if (g1 != null && !other.knows(g1)) {
					other.hearNews(g1);
					mob.speak("Psst... did you hear?");
					other.speak("No! Really?");
				} else if (g2 != null && !mob.knows(g2)) {
					mob.hearNews(g2);
					other.speak("Psst... did you hear?");
					mob.speak("No! Really?");
				}
				if (kind == Kind.FLIRT) {
					mob.addFeeling(other.getUUID(), 2);
					other.addFeeling(mob.getUUID(), 2);
					mob.addFun(5);
					other.addFun(5);
					mob.sparks(ParticleTypes.HEART, 3);
					other.sparks(ParticleTypes.HEART, 3);
					mob.remember("Is growing fond of " + b);
					other.remember("Is growing fond of " + a);
					if (mob.getCrush() == null) mob.setCrush(other.getUUID());
					if (other.getCrush() == null) other.setCrush(mob.getUUID());
					stirJealousy();
					if (mob.getFeeling(other.getUUID()) >= 6 && other.getFeeling(mob.getUUID()) >= 6) mob.wed(other);
				}
				mob.remember((visit ? "Visited " : "Had a pleasant chat with ") + b);
				other.remember((visit ? "Was visited by " : "Had a pleasant chat with ") + a);
				tell(Component.literal(a + " and " + b + (kind == Kind.FLIRT ? " shared a tender moment. ♥" : (visit ? ": a friendly visit." : " stopped for a chat.")))
						.withStyle(kind == Kind.FLIRT ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.YELLOW));
			}
			case CARE -> {
				int slot = mob.findFoodSlot();
				if (slot >= 0) {
					ItemStack food = mob.getInventory().removeItem(slot, 1);
					ItemStack rest = other.getInventory().addItem(food);
					if (!rest.isEmpty()) other.spawnAtLocation(rest);
					other.addFeeling(mob.getUUID(), 2);
					mob.addFeeling(other.getUUID(), 1);
					mob.hearts(3);
					other.hearts(3);
					mob.level().playSound(null, other.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP,
							net.minecraft.sounds.SoundSource.NEUTRAL, 0.5f, 1.2f);
					tell(Component.literal(a + " shared " + food.getHoverName().getString() + " with hurt " + b + ". ♥")
							.withStyle(ChatFormatting.GREEN));
				}
			}
			case SQUABBLE -> {
				boolean clash = mob.isNoble() != other.isNoble();
				mob.addFeeling(other.getUUID(), clash ? -2 : -1);
				other.addFeeling(mob.getUUID(), clash ? -2 : -1);
				if (clash) {
					mob.remember("Clashed with " + b + (other.isNoble() ? " of the manor" : " from the village"));
					other.remember("Clashed with " + a + (mob.isNoble() ? " of the manor" : " from the village"));
				} else {
					mob.remember("Had words with " + b);
					other.remember("Had words with " + a);
					// a row is usually mended a little later
					mob.scheduleMakeUp(other.getUUID(), mob.level().getGameTime() + 1500 + mob.getRandom().nextInt(2000));
				}
				mob.level().playSound(null, other.blockPosition(), SoundEvents.CAT_HISS,
						net.minecraft.sounds.SoundSource.NEUTRAL, 0.5f, 1.0f);
				tell(Component.literal(a + " and " + b + " had a squabble.").withStyle(ChatFormatting.RED));
			}
			case JEALOUS -> {
				mob.addFeeling(other.getUUID(), -2);
				other.addFeeling(mob.getUUID(), -1);
				mob.remember("Was jealous of " + b);
				other.remember(a + " accused me of chasing their sweetheart");
				mob.scheduleMakeUp(other.getUUID(), mob.level().getGameTime() + 2400 + mob.getRandom().nextInt(2400));
				tell(Component.literal(a + " confronted " + b + " in a jealous huff.").withStyle(ChatFormatting.RED));
			}
			case MAKEUP -> {
				mob.addFeeling(other.getUUID(), 3);
				other.addFeeling(mob.getUUID(), 3);
				mob.addFun(5);
				other.addFun(5);
				mob.hearts(4);
				other.hearts(4);
				mob.remember("Made up with " + b);
				other.remember("Made up with " + a);
				tell(Component.literal(a + " and " + b + " made up. ♥").withStyle(ChatFormatting.GREEN));
			}
		}
	}

	/** Anyone with a crush on one of the two flirting gets a pang of jealousy. */
	private void stirJealousy() {
		long now = mob.level().getGameTime();
		for (HearthmanEntity s : mob.level().getEntitiesOfClass(HearthmanEntity.class, mob.getBoundingBox().inflate(18.0, 4.0, 18.0),
				e -> e != mob && e != other && e.isAlive() && !e.isKid() && !e.isSleeping())) {
			UUID c = s.getCrush();
			if (c == null) continue;
			HearthmanEntity rival = c.equals(mob.getUUID()) ? other : c.equals(other.getUUID()) ? mob : null;
			if (rival == null) continue;
			s.speak("Hmph... I saw that.");
			s.sparks(ParticleTypes.ANGRY_VILLAGER, 2);
			s.setJealous(rival.getUUID(), now + 2400);
			s.addFeeling(c, -1);
			s.remember("Saw " + (rival == other ? mob : other).getName().getString() + " with " + rival.getName().getString());
			break;
		}
	}

	private void tell(Component msg) {
		for (Player p : mob.level().getEntitiesOfClass(Player.class, mob.getBoundingBox().inflate(16.0))) {
			p.displayClientMessage(msg, true);
		}
	}
}
