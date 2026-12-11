package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

/**
 * Hearthfolk of any gender wander over to each other to chat, look after a hurt neighbour (by sharing food),
 * or - when they've fallen out - squabble. Every meeting changes how they feel about each other.
 */
public class NeighborSocialGoal extends Goal {
	private enum Kind {CHAT, CARE, SQUABBLE}

	private static final String[] CHAT_LINES = {"Lovely weather.", "How's the family?", "Busy day!", "Did you hear the bell?", "Nice to see you."};
	private static final String[] SNOB_LINES = {"Mind the hem, peasant.", "The help uses the back path.", "Your boots are on my road.", "Such manners. Dreadful."};
	private static final String[] WORKER_LINES = {"Fancy coats don't fill bellies.", "Must be nice, never lifting a finger.", "Hmph, high and mighty.", "Go and polish your gold."};

	private final HearthmanEntity mob;
	private HearthmanEntity other;
	private Kind kind;
	private boolean flirt;
	private int cooldown;
	private int timer;
	private int talk;

	public NeighborSocialGoal(HearthmanEntity mob) {
		this.mob = mob;
		this.cooldown = 800 + mob.getRandom().nextInt(1500);
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (!mob.canMingle() || (mob.isGlum() && mob.getRandom().nextBoolean())) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 600 + mob.getRandom().nextInt(900);
		if (mob.getRandom().nextInt(3) == 0) return false;
		List<HearthmanEntity> near = mob.level().getEntitiesOfClass(HearthmanEntity.class,
				mob.getBoundingBox().inflate(20.0, 4.0, 20.0),
				e -> e != mob && e.isAlive() && !e.isKid() && !e.isSleeping());
		if (near.isEmpty()) return false;
		other = near.get(mob.getRandom().nextInt(near.size()));
		flirt = false;
		if (mob.canCourt() && mob.getRandom().nextInt(3) != 0) {
			// drawn to the single neighbour they like best
			int bestF = -1;
			for (HearthmanEntity c : near) {
				if (mob.canCourt(c) && mob.getFeeling(c.getUUID()) > bestF) {
					bestF = mob.getFeeling(c.getUUID());
					other = c;
				}
			}
		}
		boolean clash = mob.isNoble() != other.isNoble();
		int f = mob.getFeeling(other.getUUID());
		if (clash) {
			// nobles and working folk can't stand each other
			if (mob.getRandom().nextInt(4) == 0) return false;
			kind = Kind.SQUABBLE;
		} else if (other.isHurt() && f > -3 && mob.findFoodSlot() >= 0) {
			kind = Kind.CARE;
		} else if (f <= -3) {
			if (mob.getRandom().nextBoolean()) return false; // mostly keep their distance
			kind = Kind.SQUABBLE;
		} else {
			kind = Kind.CHAT;
			flirt = mob.canCourt(other) && f > -3;
		}
		return true;
	}

	@Override
	public boolean canContinueToUse() {
		return other != null && other.isAlive() && timer < 500 && mob.canMingle();
	}

	@Override
	public void start() {
		timer = 0;
		talk = 0;
		mob.getNavigation().moveTo(other, 1.0);
	}

	@Override
	public void stop() {
		if (other != null && other.isAlive()) other = null;
		other = null;
		mob.getNavigation().stop();
		cooldown = 2400 + mob.getRandom().nextInt(2400);
	}

	@Override
	public void tick() {
		timer++;
		mob.getLookControl().setLookAt(other, 30.0f, 30.0f);
		if (mob.distanceToSqr(other) > 6.25) {
			if (timer % 20 == 0 || mob.getNavigation().isDone()) mob.getNavigation().moveTo(other, 1.0);
			return;
		}
		// next to each other: stop and face one another for a few seconds
		mob.getNavigation().stop();
		other.getNavigation().stop();
		other.getLookControl().setLookAt(mob, 30.0f, 30.0f);
		talk++;
		if (talk % 15 == 0) {
			if (kind == Kind.SQUABBLE) {
				mob.sparks(ParticleTypes.ANGRY_VILLAGER, 2);
				other.sparks(ParticleTypes.ANGRY_VILLAGER, 2);
			} else {
				mob.sparks(ParticleTypes.NOTE, 1);
				other.sparks(ParticleTypes.NOTE, 1);
			}
		}
		if (talk >= 60) {
			finish();
			other = null;
		}
	}

	private void finish() {
		String a = mob.getName().getString();
		String b = other.getName().getString();
		switch (kind) {
			case CHAT -> {
				mob.addFeeling(other.getUUID(), 1);
				other.addFeeling(mob.getUUID(), 1);
				mob.hearts(2);
				other.hearts(2);
				mob.speak(CHAT_LINES[mob.getRandom().nextInt(CHAT_LINES.length)]);
				other.speak(CHAT_LINES[other.getRandom().nextInt(CHAT_LINES.length)]);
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
				if (flirt) {
					mob.addFeeling(other.getUUID(), 2);
					other.addFeeling(mob.getUUID(), 2);
					mob.sparks(ParticleTypes.HEART, 2);
					other.sparks(ParticleTypes.HEART, 2);
					mob.remember("Is growing fond of " + b);
					other.remember("Is growing fond of " + a);
					if (mob.getFeeling(other.getUUID()) >= 6 && other.getFeeling(mob.getUUID()) >= 6) mob.wed(other);
				}
				mob.remember("Had a pleasant chat with " + b);
				other.remember("Had a pleasant chat with " + a);
				tell(Component.literal(a + " and " + b + " stopped for a chat.").withStyle(ChatFormatting.YELLOW));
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
					String[] up = mob.isNoble() ? SNOB_LINES : WORKER_LINES;
					String[] down = mob.isNoble() ? WORKER_LINES : SNOB_LINES;
					mob.speak(up[mob.getRandom().nextInt(up.length)]);
					other.speak(down[other.getRandom().nextInt(down.length)]);
					mob.remember("Clashed with " + b + (other.isNoble() ? " of the manor" : " from the village"));
					other.remember("Clashed with " + a + (mob.isNoble() ? " of the manor" : " from the village"));
				} else {
					mob.speak("Hmph!");
					other.speak("Same to you!");
					mob.remember("Had words with " + b);
					other.remember("Had words with " + a);
				}
				mob.level().playSound(null, other.blockPosition(), SoundEvents.CAT_HISS,
						net.minecraft.sounds.SoundSource.NEUTRAL, 0.5f, 1.0f);
				tell(Component.literal(a + " and " + b + " had a squabble.").withStyle(ChatFormatting.RED));
			}
		}
	}

	private void tell(Component msg) {
		for (Player p : mob.level().getEntitiesOfClass(Player.class, mob.getBoundingBox().inflate(16.0))) {
			p.displayClientMessage(msg, true);
		}
	}
}
