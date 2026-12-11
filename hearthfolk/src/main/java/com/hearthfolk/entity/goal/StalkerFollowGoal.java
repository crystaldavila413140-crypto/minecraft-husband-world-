package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

/** The stalker trails a few steps behind his player wherever they go. */
public class StalkerFollowGoal extends Goal {
	private final HearthmanEntity mob;
	private Player target;
	private int repath;

	public StalkerFollowGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (!mob.isStalker() || mob.isSleeping() || mob.getTarget() != null || mob.isGivenSpace()) return false;
		target = mob.stalkerPlayer();
		return target != null && !target.isSpectator() && !target.isSleeping() && !mob.isStalkerAngry()
				&& mob.distanceToSqr(target) > 25.0; // closer than 5 blocks: just watch
	}

	@Override
	public boolean canContinueToUse() {
		return target != null && target.isAlive() && !target.isSleeping() && !mob.isStalkerAngry() && mob.getTarget() == null
				&& mob.distanceToSqr(target) > 9.0;
	}

	@Override
	public void start() {
		repath = 0;
	}

	@Override
	public void stop() {
		mob.getNavigation().stop();
		target = null;
	}

	@Override
	public void tick() {
		mob.getLookControl().setLookAt(target, 30.0f, mob.getMaxHeadXRot());
		if (--repath > 0) return;
		repath = 8;
		double speed = mob.distanceToSqr(target) > 196.0 ? 1.5 : 1.2;
		mob.getNavigation().moveTo(target, speed);
	}
}
