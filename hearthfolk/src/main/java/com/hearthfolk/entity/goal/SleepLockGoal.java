package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** While asleep in a bed, do nothing at all. */
public class SleepLockGoal extends Goal {
	private final HearthmanEntity mob;

	public SleepLockGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		return mob.isSleeping();
	}

	@Override
	public boolean canContinueToUse() {
		return mob.isSleeping();
	}
}
