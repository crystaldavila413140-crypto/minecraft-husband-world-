package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

/** Picks up logs, crops, pork, ... that suit his job. */
public class CollectItemsGoal extends Goal {
	private final HearthmanEntity mob;
	private ItemEntity target;
	private int cooldown;

	public CollectItemsGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE));
	}

	@Override
	public boolean canUse() {
		if (!mob.canCollect() || !mob.hasRoom()) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 20;
		AABB box = mob.getBoundingBox().inflate(12.0, 4.0, 12.0);
		List<ItemEntity> items = mob.level().getEntitiesOfClass(ItemEntity.class, box,
				i -> i.isAlive() && mob.wantsItem(i.getItem()) && (mob.isStalker() || mob.isNearHome(i.blockPosition(), 28)));
		target = items.stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
		return target != null;
	}

	@Override
	public boolean canContinueToUse() {
		return target != null && target.isAlive() && mob.canCollect() && mob.hasRoom();
	}

	@Override
	public void start() {
		mob.getNavigation().moveTo(target, 1.0);
	}

	@Override
	public void stop() {
		target = null;
		mob.getNavigation().stop();
	}

	@Override
	public void tick() {
		if (mob.distanceToSqr(target) < 2.25) {
			ItemStack left = mob.getInventory().addItem(target.getItem().copy());
			if (left.isEmpty()) {
				target.discard();
			} else {
				target.setItem(left);
			}
			mob.take(target, 1);
			target = null;
		} else if (mob.getNavigation().isDone()) {
			mob.getNavigation().moveTo(target, 1.0);
		}
	}
}
