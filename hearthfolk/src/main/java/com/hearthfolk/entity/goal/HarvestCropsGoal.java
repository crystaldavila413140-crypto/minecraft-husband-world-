package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Job;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumSet;

/** Gardeners harvest fully grown crops and replant them. */
public class HarvestCropsGoal extends Goal {
	private final HearthmanEntity mob;
	private BlockPos crop;
	private int cooldown;
	private int giveUp;

	public HarvestCropsGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	private boolean isRipe(BlockPos p) {
		BlockState s = mob.level().getBlockState(p);
		return s.getBlock() instanceof CropBlock c && c.isMaxAge(s);
	}

	@Override
	public boolean canUse() {
		if (mob.getJob() != Job.FARMER || !mob.canWork()) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 60 + mob.getRandom().nextInt(40);
		if (!mob.hasRoom()) return false;
		crop = GoalUtil.findNearest(mob, GoalUtil.RADIUS, this::isRipe);
		return crop != null;
	}

	@Override
	public boolean canContinueToUse() {
		return crop != null && mob.canWork() && giveUp < 400;
	}

	@Override
	public void start() {
		giveUp = 0;
		GoalUtil.moveTo(mob, crop, 1.0);
	}

	@Override
	public void stop() {
		crop = null;
		mob.getNavigation().stop();
	}

	@Override
	public void tick() {
		giveUp++;
		mob.getLookControl().setLookAt(crop.getX() + 0.5, crop.getY() + 0.3, crop.getZ() + 0.5);
		if (!isRipe(crop)) {
			crop = null;
			return;
		}
		if (GoalUtil.distSq(mob, crop) > 6.25) {
			if (mob.getNavigation().isDone()) GoalUtil.moveTo(mob, crop, 1.0);
			return;
		}
		mob.swing(InteractionHand.MAIN_HAND);
		BlockState state = mob.level().getBlockState(crop);
		CropBlock block = (CropBlock) state.getBlock();
		Block.dropResources(state, mob.level(), crop, null, mob, mob.getMainHandItem());
		mob.level().setBlock(crop, block.getStateForAge(0), 3);
		mob.level().playSound(null, crop, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 0.8f, 1.0f);
		cooldown = 10;
		crop = null;
	}
}
