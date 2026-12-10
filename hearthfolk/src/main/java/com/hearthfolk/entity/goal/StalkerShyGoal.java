package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Shy: when his player stares straight at him from a distance, he freezes on the spot until they look away. */
public class StalkerShyGoal extends Goal {
	private final HearthmanEntity mob;
	private Player owner;
	private int frozen;
	private int cooldown;

	public StalkerShyGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	private boolean beingWatched() {
		if (owner == null || owner.isSleeping()) return false;
		double d = mob.distanceToSqr(owner);
		if (d < 49.0 || d > 900.0) return false; // only from 7 to 30 blocks away
		Vec3 look = owner.getViewVector(1.0f).normalize();
		Vec3 to = mob.getEyePosition().subtract(owner.getEyePosition()).normalize();
		return look.dot(to) > 0.96 && owner.hasLineOfSight(mob);
	}

	@Override
	public boolean canUse() {
		if (!mob.isStalker() || mob.isStalkerAngry() || mob.getTarget() != null || mob.isSleeping()) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		owner = mob.stalkerPlayer();
		return owner != null && beingWatched();
	}

	@Override
	public boolean canContinueToUse() {
		return frozen < 160 && beingWatched() && mob.getTarget() == null && !mob.isStalkerAngry();
	}

	@Override
	public void start() {
		frozen = 0;
		mob.getNavigation().stop();
	}

	@Override
	public void stop() {
		cooldown = 100; // he never stays frozen forever
		owner = null;
	}

	@Override
	public void tick() {
		frozen++;
		mob.getNavigation().stop();
		mob.getLookControl().setLookAt(owner, 30.0f, 30.0f);
	}
}
