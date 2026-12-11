package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/** Toddlers of village couples stay attached to their mum or dad and wander back if they stray. */
public class StayNearParentGoal extends Goal {
	private final HearthmanEntity mob;
	private HearthmanEntity parent;
	private int cooldown;
	private int timer;

	public StayNearParentGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE));
	}

	@Override
	public boolean canUse() {
		UUID id = mob.getParentId();
		if (!mob.isKid() || mob.isInfant() || mob.getCrib() != null || id == null || mob.isSleeping() || mob.shouldFollowFamily()) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 80;
		List<HearthmanEntity> list = mob.level().getEntitiesOfClass(HearthmanEntity.class, mob.getBoundingBox().inflate(48.0, 8.0, 48.0),
				e -> e.getUUID().equals(id) && e.isAlive());
		if (list.isEmpty()) return false;
		parent = list.get(0);
		return mob.distanceToSqr(parent) > 12.0 * 12.0;
	}

	@Override
	public boolean canContinueToUse() {
		return parent != null && parent.isAlive() && timer < 600 && mob.distanceToSqr(parent) > 9.0 && !mob.isSleeping();
	}

	@Override
	public void start() {
		timer = 0;
	}

	@Override
	public void stop() {
		mob.getNavigation().stop();
		if (parent != null && mob.distanceToSqr(parent) <= 9.0) mob.hearts(1);
		parent = null;
	}

	@Override
	public void tick() {
		timer++;
		if (timer % 15 == 1 || mob.getNavigation().isDone()) mob.getNavigation().moveTo(parent, 1.0);
	}
}
