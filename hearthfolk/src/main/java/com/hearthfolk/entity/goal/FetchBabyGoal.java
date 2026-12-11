package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** A mother or father walks over to scoop up their baby. */
public class FetchBabyGoal extends Goal {
	private final HearthmanEntity mob;
	private HearthmanEntity baby;
	private int timer;
	private int cooldown;

	public FetchBabyGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (mob.isKid()) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 60;
		baby = mob.findBabyToCarry(16.0);
		return baby != null;
	}

	@Override
	public boolean canContinueToUse() {
		return baby != null && baby.isAlive() && !baby.isPassenger() && timer < 400 && mob.getTarget() == null;
	}

	@Override
	public void start() {
		timer = 0;
	}

	@Override
	public void stop() {
		mob.getNavigation().stop();
		baby = null;
	}

	@Override
	public void tick() {
		timer++;
		mob.getLookControl().setLookAt(baby, 30.0f, 30.0f);
		if (mob.distanceToSqr(baby) > 4.0) {
			if (timer % 10 == 1 || mob.getNavigation().isDone()) mob.getNavigation().moveTo(baby, 1.0);
			return;
		}
		mob.getNavigation().stop();
		mob.startCarry(baby);
		baby = null;
	}
}
