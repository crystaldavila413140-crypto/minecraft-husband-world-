package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Job;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** The one teacher takes her place at the front of the little school and gives the morning's lessons. */
public class TeachGoal extends Goal {
	private static final String[] LESSONS = {"Two plus two is...?", "Who can name a tree?", "Letters first, then stories!", "Eyes up, everyone!",
			"Today we learn about the harvest.", "Quietly now, quietly.", "Who knows what comes after spring?", "Very good! Well done!"};

	private final HearthmanEntity mob;
	private int timer;
	private int cooldown;

	public TeachGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (mob.getJob() != Job.TEACHER || mob.isSleeping() || mob.getTarget() != null || !SchoolGoal.inSession(mob.level())) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 40;
		return true;
	}

	@Override
	public boolean canContinueToUse() {
		return SchoolGoal.inSession(mob.level()) && mob.getTarget() == null && !mob.isSleeping();
	}

	@Override
	public void start() {
		timer = 0;
		GoalUtil.moveTo(mob, mob.getHome(), 1.0);
	}

	@Override
	public void stop() {
		if (timer >= 400 && !SchoolGoal.inSession(mob.level())) {
			mob.speak("Class dismissed! See you tomorrow.");
			mob.addFun(10);
			mob.awardSkill(8);
			mob.remember("Taught the morning class");
		}
		mob.getNavigation().stop();
		cooldown = 100;
	}

	@Override
	public void tick() {
		if (GoalUtil.distSq(mob, mob.getHome()) > 2.0) {
			if (mob.getNavigation().isDone()) GoalUtil.moveTo(mob, mob.getHome(), 1.0);
			return;
		}
		mob.getNavigation().stop();
		timer++;
		if (timer % 120 == 0) mob.swing(InteractionHand.MAIN_HAND);
		if (timer % 240 == 0) {
			mob.speak(LESSONS[mob.getRandom().nextInt(LESSONS.length)]);
			mob.sparks(ParticleTypes.ENCHANT, 3);
		}
		HearthmanEntity pupil = null;
		double bd = 100.0;
		for (HearthmanEntity k : mob.level().getEntitiesOfClass(HearthmanEntity.class, mob.getBoundingBox().inflate(8.0), k -> k.isKid() && !k.isInfant())) {
			double d = mob.distanceToSqr(k);
			if (d < bd && mob.getRandom().nextInt(4) == 0) {
				bd = d;
				pupil = k;
			}
		}
		if (pupil != null) mob.getLookControl().setLookAt(pupil, 30.0f, 30.0f);
	}
}
