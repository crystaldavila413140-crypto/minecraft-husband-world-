package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

/** Children who are close to each other play a game of tag: one chases, the other runs, and they swap when caught. */
public class KidPlayGoal extends Goal {
	private final HearthmanEntity mob;
	private HearthmanEntity buddy;
	private boolean chaser;
	private int cooldown;
	private int timer;
	private int swaps;

	public KidPlayGoal(HearthmanEntity mob) {
		this.mob = mob;
		this.cooldown = 200 + mob.getRandom().nextInt(400);
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (!mob.isKid() || mob.isSleeping() || !mob.isWorkTime()) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 100 + mob.getRandom().nextInt(200);
		Player parent = mob.getSpousePlayer();
		if (parent != null && mob.distanceToSqr(parent) > 100.0) return false; // stay close to mum or dad
		List<HearthmanEntity> kids = mob.level().getEntitiesOfClass(HearthmanEntity.class,
				mob.getBoundingBox().inflate(14.0, 3.0, 14.0), e -> e != mob && e.isKid() && e.isAlive() && !e.isSleeping());
		buddy = kids.stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
		if (buddy == null) return false;
		chaser = mob.getUUID().compareTo(buddy.getUUID()) < 0;
		return true;
	}

	@Override
	public boolean canContinueToUse() {
		return buddy != null && buddy.isAlive() && !buddy.isSleeping() && timer < 500 && mob.isWorkTime();
	}

	@Override
	public void start() {
		timer = 0;
		swaps = 0;
	}

	@Override
	public void stop() {
		buddy = null;
		mob.getNavigation().stop();
		cooldown = 800 + mob.getRandom().nextInt(1600);
	}

	@Override
	public void tick() {
		timer++;
		mob.getLookControl().setLookAt(buddy, 30.0f, 30.0f);
		if (chaser) {
			if (timer % 10 == 0 || mob.getNavigation().isDone()) mob.getNavigation().moveTo(buddy, 1.25);
			if (mob.distanceToSqr(buddy) < 2.25) tagged();
		} else if (timer % 12 == 0 || mob.getNavigation().isDone()) {
			Vec3 away = DefaultRandomPos.getPosAway(mob, 8, 3, buddy.position());
			if (away != null) mob.getNavigation().moveTo(away.x, away.y, away.z, 1.3);
		}
	}

	private void tagged() {
		chaser = false;
		swaps++;
		mob.sparks(ParticleTypes.HAPPY_VILLAGER, 3);
		buddy.sparks(ParticleTypes.HAPPY_VILLAGER, 3);
		mob.addFeeling(buddy.getUUID(), 1);
		buddy.addFeeling(mob.getUUID(), 1);
		if (swaps == 1) {
			Component msg = Component.literal(mob.getName().getString() + " and " + buddy.getName().getString()
					+ " are playing tag!").withStyle(ChatFormatting.YELLOW);
			for (Player p : mob.level().getEntitiesOfClass(Player.class, mob.getBoundingBox().inflate(16.0))) {
				p.displayClientMessage(msg, true);
			}
		}
		if (swaps >= 4) timer = 9999; // that's enough running about for now
	}
}
