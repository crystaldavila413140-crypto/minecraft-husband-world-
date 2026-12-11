package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Job;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Healers hurry to anyone who is badly hurt (villagers, knights, children and the player) and pour them a healing draught. */
public class HealGoal extends Goal {
	private final HearthmanEntity mob;
	private LivingEntity patient;
	private int cooldown = 60;
	private int giveUp;
	private final Map<UUID, Long> treated = new HashMap<>();

	public HealGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	private boolean hurt(LivingEntity e) {
		return e.isAlive() && e.getHealth() < e.getMaxHealth() * 0.5f;
	}

	@Override
	public boolean canUse() {
		if (mob.getJob() != Job.HEALER || mob.isSleeping() || mob.isKid() || mob.getTarget() != null) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 40;
		long now = mob.level().getGameTime();
		LivingEntity best = null;
		double bestD = Double.MAX_VALUE;
		for (HearthmanEntity h : mob.level().getEntitiesOfClass(HearthmanEntity.class, mob.getBoundingBox().inflate(24.0, 6.0, 24.0),
				e -> e != mob && hurt(e) && !e.isCaptive())) {
			Long last = treated.get(h.getUUID());
			if (last != null && now - last < 600L) continue;
			double d = mob.distanceToSqr(h);
			if (d < bestD) {
				bestD = d;
				best = h;
			}
		}
		for (Player p : mob.level().getEntitiesOfClass(Player.class, mob.getBoundingBox().inflate(16.0, 6.0, 16.0),
				e -> hurt(e) && !e.isCreative() && !e.isSpectator())) {
			Long last = treated.get(p.getUUID());
			if (last != null && now - last < 2400L) continue;
			double d = mob.distanceToSqr(p);
			if (d < bestD) {
				bestD = d;
				best = p;
			}
		}
		patient = best;
		return patient != null;
	}

	@Override
	public boolean canContinueToUse() {
		return patient != null && hurt(patient) && giveUp < 400 && !mob.isSleeping();
	}

	@Override
	public void start() {
		giveUp = 0;
		mob.getNavigation().moveTo(patient, 1.15);
		mob.speak("Hold still, I'm coming!");
	}

	@Override
	public void stop() {
		patient = null;
		cooldown = 60;
		mob.getNavigation().stop();
	}

	@Override
	public void tick() {
		giveUp++;
		mob.getLookControl().setLookAt(patient, 30.0f, 30.0f);
		if (mob.distanceToSqr(patient) > 5.0) {
			if (mob.getNavigation().isDone() || giveUp % 20 == 0) mob.getNavigation().moveTo(patient, 1.15);
			return;
		}
		mob.getNavigation().stop();
		mob.swing(InteractionHand.MAIN_HAND);
		patient.heal(patient.getMaxHealth() * 0.5f);
		treated.put(patient.getUUID(), mob.level().getGameTime());
		if (mob.level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.HEART, patient.getX(), patient.getY() + patient.getBbHeight() + 0.3, patient.getZ(), 6, 0.4, 0.3, 0.4, 0.02);
			sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, patient.getX(), patient.getY() + 1.0, patient.getZ(), 10, 0.4, 0.5, 0.4, 0.02);
		}
		mob.level().playSound(null, patient.blockPosition(), SoundEvents.BREWING_STAND_BREW, SoundSource.NEUTRAL, 0.8f, 1.3f);
		mob.speak("There. All better.");
		if (patient instanceof HearthmanEntity h) {
			h.speak("Thank you!");
		} else if (patient instanceof Player p) {
			p.displayClientMessage(net.minecraft.network.chat.Component.literal(mob.getName().getString() + " tends your wounds with a healing draught."),true);
		}
		patient = null;
		cooldown = 100;
	}
}
