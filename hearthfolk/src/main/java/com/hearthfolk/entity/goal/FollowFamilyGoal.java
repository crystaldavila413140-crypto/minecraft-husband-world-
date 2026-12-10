package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

/** Children and "follow me" husbands trail after the player. */
public class FollowFamilyGoal extends Goal {
	private final HearthmanEntity mob;
	private final double speed;
	private Player target;
	private int repath;

	public FollowFamilyGoal(HearthmanEntity mob, double speed) {
		this.mob = mob;
		this.speed = speed;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	private double minDist() {
		return mob.isKid() ? 3.0 : 4.0;
	}

	@Override
	public boolean canUse() {
		if (!mob.shouldFollowFamily() || mob.isSleeping()) return false;
		target = mob.getSpousePlayer();
		return target != null && !target.isSpectator() && mob.distanceToSqr(target) > minDist() * minDist();
	}

	@Override
	public boolean canContinueToUse() {
		return target != null && target.isAlive() && mob.shouldFollowFamily()
				&& mob.distanceToSqr(target) > 4.0;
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
		mob.getLookControl().setLookAt(target, 10.0f, mob.getMaxHeadXRot());
		if (--repath > 0) return;
		repath = 10;
		if (mob.distanceToSqr(target) > 24 * 24) {
			// Too far behind (new chunk, long trip): hop to the player's side.
			mob.getNavigation().stop();
			mob.teleportTo(target.getX() + (mob.getRandom().nextDouble() - 0.5) * 2, target.getY(),
					target.getZ() + (mob.getRandom().nextDouble() - 0.5) * 2);
		} else {
			mob.getNavigation().moveTo(target, speed);
		}
	}
}
