package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

/** A spouse who has not seen you in a long while walks over to say hello. */
public class CheckInGoal extends Goal {
	private final HearthmanEntity mob;
	private Player target;

	public CheckInGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (!mob.isCheckInPending()) return false;
		target = mob.getCheckInTarget();
		return target != null && target.isAlive();
	}

	@Override
	public boolean canContinueToUse() {
		return mob.isCheckInPending() && target != null && target.isAlive() && mob.getTarget() == null;
	}

	@Override
	public void stop() {
		mob.getNavigation().stop();
		target = null;
	}

	@Override
	public void tick() {
		mob.getLookControl().setLookAt(target, 30.0f, 30.0f);
		if (mob.distanceToSqr(target) > 9.0) {
			if (mob.tickCount % 10 == 0) mob.getNavigation().moveTo(target, 1.1);
			return;
		}
		mob.getNavigation().stop();
		mob.deliverCheckIn(target);
	}
}
