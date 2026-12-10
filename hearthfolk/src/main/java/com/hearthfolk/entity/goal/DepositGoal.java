package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.HopperBlockEntity;

import java.util.EnumSet;

/** Walks to a chest near home and stows everything he has gathered. */
public class DepositGoal extends Goal {
	private final HearthmanEntity mob;
	private BlockPos chest;
	private int cooldown;
	private int giveUp;

	public DepositGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (mob.isKid() || mob.isSleeping() || mob.shouldFollowFamily() || mob.onTrip) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 60;
		int n = mob.countDepositable();
		if (n <= 0) return false;
		if (n < 8 && mob.hasRoom() && !mob.isNightOrStorm()) return false;
		chest = GoalUtil.findNearest(mob, GoalUtil.RADIUS + 4, p -> GoalUtil.isChest(mob.level(), p));
		return chest != null;
	}

	@Override
	public boolean canContinueToUse() {
		return chest != null && !mob.shouldFollowFamily() && giveUp < 400 && mob.countDepositable() > 0;
	}

	@Override
	public void start() {
		giveUp = 0;
		GoalUtil.moveTo(mob, chest, 1.0);
	}

	@Override
	public void stop() {
		chest = null;
		mob.getNavigation().stop();
	}

	@Override
	public void tick() {
		giveUp++;
		mob.getLookControl().setLookAt(chest.getX() + 0.5, chest.getY() + 0.5, chest.getZ() + 0.5);
		if (GoalUtil.distSq(mob, chest) > 6.25) {
			if (mob.getNavigation().isDone()) GoalUtil.moveTo(mob, chest, 1.0);
			return;
		}
		Container target = GoalUtil.containerAt(mob.level(), chest);
		if (target == null) {
			chest = null;
			return;
		}
		mob.swing(InteractionHand.MAIN_HAND);
		boolean moved = false;
		for (int i = 0; i < mob.getInventory().getContainerSize(); i++) {
			ItemStack s = mob.getInventory().getItem(i);
			if (!mob.isDepositable(s)) continue;
			ItemStack rest = HopperBlockEntity.addItem(null, target, s.copy(), null);
			if (rest.getCount() != s.getCount()) moved = true;
			mob.getInventory().setItem(i, rest);
		}
		if (moved) {
			mob.level().playSound(null, chest, SoundEvents.CHEST_CLOSE, SoundSource.NEUTRAL, 0.5f, 1.1f);
		}
		// Whatever didn't fit stays with him; don't spin on a full chest.
		cooldown = 400;
		chest = null;
	}
}
