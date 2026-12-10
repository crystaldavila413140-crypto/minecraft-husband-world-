package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

/** While his player sleeps he stands watch beside the bed, and leaves a gift when they wake up. */
public class StalkerGuardGoal extends Goal {
	private final HearthmanEntity mob;
	private Player owner;
	private int repath;

	public StalkerGuardGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (!mob.isStalker() || mob.isStalkerAngry() || mob.getTarget() != null) return false;
		owner = mob.stalkerPlayer();
		return owner != null && owner.isSleeping() && mob.distanceToSqr(owner) < 40.0 * 40.0;
	}

	@Override
	public boolean canContinueToUse() {
		return owner != null && owner.isAlive() && owner.isSleeping() && !mob.isStalkerAngry() && mob.getTarget() == null;
	}

	@Override
	public void start() {
		repath = 0;
	}

	@Override
	public void stop() {
		mob.getNavigation().stop();
		if (owner != null && owner.isAlive() && !owner.isSleeping() && !mob.isStalkerAngry()) {
			mob.queueMorningGift();
		}
		owner = null;
	}

	@Override
	public void tick() {
		mob.getLookControl().setLookAt(owner, 30.0f, 30.0f);
		if (mob.distanceToSqr(owner) > 6.25) {
			if (--repath <= 0) {
				repath = 20;
				mob.getNavigation().moveTo(owner, 1.0);
			}
		} else {
			mob.getNavigation().stop();
		}
	}
}
