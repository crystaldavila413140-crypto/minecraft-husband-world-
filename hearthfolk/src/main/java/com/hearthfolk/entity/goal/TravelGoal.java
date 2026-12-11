package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Job;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** Travellers follow the waypoints of a village road, a short hop at a time, and rest when they reach the far village. */
public class TravelGoal extends Goal {
	private final HearthmanEntity mob;
	private int stuck;
	private double lastDist = Double.MAX_VALUE;

	public TravelGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE));
	}

	@Override
	public boolean canUse() {
		return mob.getJob() == Job.TRAVELER && mob.routeLength() > 0 && !mob.isLingering() && !mob.isSleeping() && mob.getTarget() == null;
	}

	@Override
	public boolean canContinueToUse() {
		return canUse();
	}

	@Override
	public void start() {
		stuck = 0;
		lastDist = Double.MAX_VALUE;
	}

	@Override
	public void tick() {
		BlockPos wp = mob.routePoint(mob.getRouteIdx());
		if (wp == null) return;   // that stretch of road isn't loaded: wait
		double dx = wp.getX() + 0.5 - mob.getX();
		double dz = wp.getZ() + 0.5 - mob.getZ();
		double d = Math.sqrt(dx * dx + dz * dz);
		if (d < 3.5) {
			next();
			return;
		}
		if (mob.tickCount % 20 == 0) {
			if (d > lastDist - 0.5) stuck++;
			else stuck = 0;
			lastDist = d;
			if (stuck >= 15) {   // blocked for ~15 seconds: skip this waypoint
				stuck = 0;
				lastDist = Double.MAX_VALUE;
				next();
				return;
			}
		}
		if (mob.getNavigation().isDone() || mob.tickCount % 40 == 0) {
			mob.getNavigation().moveTo(wp.getX() + 0.5, wp.getY(), wp.getZ() + 0.5, 0.9);
		}
	}

	private void next() {
		int i = mob.getRouteIdx() + mob.getRouteDir();
		stuck = 0;
		lastDist = Double.MAX_VALUE;
		if (i < 0 || i >= mob.routeLength()) {
			mob.travelerArrive();
			mob.getNavigation().stop();
		} else {
			mob.setRouteIdx(i);
		}
	}
}
