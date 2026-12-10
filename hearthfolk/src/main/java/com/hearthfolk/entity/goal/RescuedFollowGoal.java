package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

/** A freed captive sticks close to whoever rescued her until she is back near home. */
public class RescuedFollowGoal extends Goal {
	private final HearthmanEntity mob;
	private Player player;

	public RescuedFollowGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		player = mob.getRescuer();
		return player != null && mob.distanceToSqr(player) > 9.0;
	}

	@Override
	public boolean canContinueToUse() {
		player = mob.getRescuer();
		return player != null && mob.distanceToSqr(player) > 4.0;
	}

	@Override
	public void tick() {
		mob.getLookControl().setLookAt(player, 30.0f, 30.0f);
		if (mob.distanceToSqr(player) > 40.0 * 40.0) return;
		if (mob.tickCount % 10 == 0) mob.getNavigation().moveTo(player, 1.15);
	}

	@Override
	public void stop() {
		mob.getNavigation().stop();
	}
}
