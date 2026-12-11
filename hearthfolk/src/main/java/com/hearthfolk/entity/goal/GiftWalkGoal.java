package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

/** A villager with a gift for the player walks right up to them and hands it over. */
public class GiftWalkGoal extends Goal {
	private final HearthmanEntity mob;

	public GiftWalkGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		return mob.hasPendingGift() && mob.getTarget() == null && !mob.isSleeping();
	}

	@Override
	public boolean canContinueToUse() {
		return mob.hasPendingGift() && mob.getTarget() == null && !mob.isSleeping();
	}

	@Override
	public void stop() {
		mob.getNavigation().stop();
	}

	@Override
	public void tick() {
		Player p = mob.getGiftPlayer();
		if (p == null || mob.bumpGiftTimer() > 1500) {
			mob.cancelGift();
			return;
		}
		mob.getLookControl().setLookAt(p, 30.0f, 30.0f);
		if (mob.distanceToSqr(p) > 5.0) {
			if (mob.tickCount % 10 == 0 || mob.getNavigation().isDone()) mob.getNavigation().moveTo(p, 1.15);
			return;
		}
		mob.getNavigation().stop();
		mob.handOverGift(p);
	}
}
