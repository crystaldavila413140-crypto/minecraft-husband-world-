package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Job;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CampfireBlock;

import java.util.EnumSet;

/**
 * The whole kitchen loop: grab raw food from a chest, cook it one piece at a time over a lit campfire.
 * (Cooked food is then stowed by DepositGoal.)
 */
public class CookGoal extends Goal {
	private enum Stage { FETCH, COOK }

	private final HearthmanEntity mob;
	private Stage stage;
	private BlockPos chest;
	private BlockPos fire;
	private int cooldown;
	private int timer;
	private int giveUp;

	public CookGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	private boolean hasRaw() {
		for (int i = 0; i < mob.getInventory().getContainerSize(); i++) {
			if (!mob.cookResult(mob.getInventory().getItem(i)).isEmpty()) return true;
		}
		return false;
	}

	private BlockPos findFire() {
		return GoalUtil.findNearest(mob, GoalUtil.RADIUS + 4, p -> {
			var s = mob.level().getBlockState(p);
			return s.getBlock() instanceof CampfireBlock && s.getValue(CampfireBlock.LIT);
		});
	}

	private boolean chestHasRaw(BlockPos p) {
		Container c = GoalUtil.containerAt(mob.level(), p);
		if (c == null) return false;
		for (int i = 0; i < c.getContainerSize(); i++) {
			if (!mob.cookResult(c.getItem(i)).isEmpty()) return true;
		}
		return false;
	}

	@Override
	public boolean canUse() {
		if (mob.getJob() != Job.COOK || !mob.canWork()) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 100;
		fire = findFire();
		if (fire == null) return false;
		if (hasRaw()) {
			stage = Stage.COOK;
			return true;
		}
		if (!mob.hasRoom()) return false;
		chest = GoalUtil.findNearest(mob, GoalUtil.RADIUS + 4, p -> GoalUtil.isChest(mob.level(), p) && chestHasRaw(p));
		if (chest == null) return false;
		stage = Stage.FETCH;
		return true;
	}

	@Override
	public boolean canContinueToUse() {
		return mob.canWork() && giveUp < 800 && stage != null;
	}

	@Override
	public void start() {
		giveUp = 0;
		timer = 0;
		GoalUtil.moveTo(mob, stage == Stage.FETCH ? chest : fire, 1.0);
	}

	@Override
	public void stop() {
		stage = null;
		mob.getNavigation().stop();
	}

	@Override
	public void tick() {
		giveUp++;
		if (stage == Stage.FETCH) {
			tickFetch();
		} else {
			tickCook();
		}
	}

	private void tickFetch() {
		if (GoalUtil.distSq(mob, chest) > 6.25) {
			if (mob.getNavigation().isDone()) GoalUtil.moveTo(mob, chest, 1.0);
			return;
		}
		Container c = GoalUtil.containerAt(mob.level(), chest);
		if (c != null) {
			mob.swing(InteractionHand.MAIN_HAND);
			for (int i = 0; i < c.getContainerSize(); i++) {
				ItemStack s = c.getItem(i);
				if (mob.cookResult(s).isEmpty()) continue;
				ItemStack taken = c.removeItem(i, Math.min(16, s.getCount()));
				ItemStack rest = mob.getInventory().addItem(taken);
				if (!rest.isEmpty()) c.setItem(i, rest); // inventory full: put back
				break;
			}
			mob.level().playSound(null, chest, SoundEvents.CHEST_OPEN, SoundSource.NEUTRAL, 0.5f, 1.0f);
		}
		if (hasRaw() && findFireOrKeep()) {
			stage = Stage.COOK;
			timer = 0;
			GoalUtil.moveTo(mob, fire, 1.0);
		} else {
			stage = null;
		}
	}

	private boolean findFireOrKeep() {
		if (fire != null && mob.level().getBlockState(fire).getBlock() instanceof CampfireBlock) return true;
		fire = findFire();
		return fire != null;
	}

	private void tickCook() {
		if (!hasRaw()) {
			stage = null;
			return;
		}
		if (!(mob.level().getBlockState(fire).getBlock() instanceof CampfireBlock)) {
			stage = null;
			return;
		}
		mob.getLookControl().setLookAt(fire.getX() + 0.5, fire.getY() + 0.5, fire.getZ() + 0.5);
		if (GoalUtil.distSq(mob, fire) > 6.25) {
			if (mob.getNavigation().isDone()) GoalUtil.moveTo(mob, fire, 1.0);
			return;
		}
		mob.getNavigation().stop();
		timer++;
		if (timer % 8 == 0) mob.swing(InteractionHand.MAIN_HAND);
		if (mob.level() instanceof ServerLevel sl && timer % 5 == 0) {
			sl.sendParticles(ParticleTypes.SMOKE, fire.getX() + 0.5, fire.getY() + 1.0, fire.getZ() + 0.5, 2, 0.15, 0.1, 0.15, 0.01);
		}
		if (timer % 40 == 0) {
			mob.level().playSound(null, fire, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.8f, 1.0f);
		}
		if (timer >= 60) {
			timer = 0;
			for (int i = 0; i < mob.getInventory().getContainerSize(); i++) {
				ItemStack s = mob.getInventory().getItem(i);
				ItemStack result = mob.cookResult(s);
				if (result.isEmpty()) continue;
				s.shrink(1);
				if (s.isEmpty()) mob.getInventory().setItem(i, ItemStack.EMPTY);
				ItemStack rest = mob.getInventory().addItem(result);
				if (!rest.isEmpty()) mob.spawnAtLocation(rest);
				mob.hearts(1);
				if (mob.skillBonus()) {
					ItemStack extra = mob.getInventory().addItem(result.copy());
					if (!extra.isEmpty()) mob.spawnAtLocation(extra);
				}
				break;
			}
		}
	}
}
