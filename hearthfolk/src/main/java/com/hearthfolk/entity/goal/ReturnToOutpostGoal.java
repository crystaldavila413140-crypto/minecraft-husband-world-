package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.MarauderEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** Outpost guards keep to their camp. */
public class ReturnToOutpostGoal extends Goal {
	private final MarauderEntity mob;

	public ReturnToOutpostGoal(MarauderEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE));
	}

	@Override
	public boolean canUse() {
		BlockPos o = mob.getOutpost();
		return !mob.isRaider() && o != null && mob.getTarget() == null
				&& mob.distanceToSqr(o.getX(), o.getY(), o.getZ()) > 22.0 * 22.0;
	}

	@Override
	public boolean canContinueToUse() {
		BlockPos o = mob.getOutpost();
		return o != null && !mob.getNavigation().isDone() && mob.getTarget() == null
				&& mob.distanceToSqr(o.getX(), o.getY(), o.getZ()) > 8.0 * 8.0;
	}

	@Override
	public void start() {
		BlockPos o = mob.getOutpost();
		mob.getNavigation().moveTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 1.0);
	}
}
