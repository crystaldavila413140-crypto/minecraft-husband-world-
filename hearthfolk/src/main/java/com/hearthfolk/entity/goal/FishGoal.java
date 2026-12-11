package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Job;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumSet;

/** Fishermen walk to the nearest quay or shore, cast a line and bring back a few fish for the great hall. */
public class FishGoal extends Goal {
	private final HearthmanEntity mob;
	private BlockPos stand;
	private BlockPos water;
	private int cooldown = 40;
	private int bite;
	private int caught;
	private int giveUp;

	public FishGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	private boolean isWater(BlockPos p) {
		return mob.level().getFluidState(p).is(FluidTags.WATER) && mob.level().getFluidState(p).isSource();
	}

	/** A water block with solid ground beside it and room to stand on that ground. */
	private boolean findSpot() {
		BlockPos centre = mob.getHall() != null ? mob.getHall().offset(55, 0, 23) : mob.getHome();
		double bestD = Double.MAX_VALUE;
		stand = null;
		for (BlockPos p : BlockPos.betweenClosed(centre.offset(-24, -3, -16), centre.offset(24, 3, 16))) {
			if (!isWater(p) || !mob.level().getBlockState(p.above()).isAir()) continue;
			for (Direction d : Direction.Plane.HORIZONTAL) {
				BlockPos n = p.relative(d);
				BlockState ns = mob.level().getBlockState(n);
				if (ns.isAir() || !ns.getFluidState().isEmpty() || !ns.isSolid()) continue;
				if (!mob.level().getBlockState(n.above()).isAir() || !mob.level().getBlockState(n.above(2)).isAir()) continue;
				double dist = n.distSqr(mob.blockPosition());
				if (dist < bestD) {
					bestD = dist;
					stand = n.above().immutable();
					water = p.immutable();
				}
			}
		}
		return stand != null;
	}

	@Override
	public boolean canUse() {
		if (mob.getJob() != Job.FISHERMAN || !mob.canWork() || mob.getTarget() != null) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 200 + mob.getRandom().nextInt(200);
		if (!mob.hasRoom()) return false;
		return findSpot();
	}

	@Override
	public boolean canContinueToUse() {
		return stand != null && mob.canWork() && caught < 4 && giveUp < 1500 && mob.hasRoom();
	}

	@Override
	public void start() {
		giveUp = 0;
		caught = 0;
		bite = 60 + mob.getRandom().nextInt(80);
		GoalUtil.moveTo(mob, stand, 1.0);
	}

	@Override
	public void stop() {
		stand = null;
		water = null;
		cooldown = 300 + mob.getRandom().nextInt(200);
		mob.getNavigation().stop();
	}

	@Override
	public void tick() {
		giveUp++;
		if (water == null || stand == null) return;
		mob.getLookControl().setLookAt(water.getX() + 0.5, water.getY() + 0.9, water.getZ() + 0.5);
		if (GoalUtil.distSq(mob, stand) > 2.5) {
			if (mob.getNavigation().isDone()) GoalUtil.moveTo(mob, stand, 1.0);
			return;
		}
		mob.getNavigation().stop();
		if (!(mob.level() instanceof ServerLevel sl)) return;
		if (bite == 40) mob.swing(InteractionHand.MAIN_HAND);   // the cast
		if (bite % 20 == 0) {
			sl.sendParticles(ParticleTypes.FISHING, water.getX() + 0.5, water.getY() + 1.0, water.getZ() + 0.5, 3, 0.2, 0.0, 0.2, 0.02);
		}
		if (--bite > 0) return;
		sl.sendParticles(ParticleTypes.SPLASH, water.getX() + 0.5, water.getY() + 1.0, water.getZ() + 0.5, 12, 0.3, 0.1, 0.3, 0.1);
		mob.level().playSound(null, water, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.NEUTRAL, 0.6f, 1.0f);
		mob.swing(InteractionHand.MAIN_HAND);   // the reel
		int r = mob.getRandom().nextInt(100);
		ItemStack fish = r < 50 ? new ItemStack(Items.COD) : r < 82 ? new ItemStack(Items.SALMON)
				: r < 92 ? new ItemStack(Items.INK_SAC) : r < 97 ? new ItemStack(Items.STRING) : new ItemStack(Items.NAUTILUS_SHELL);
		mob.getInventory().addItem(fish);
		caught++;
		if (caught == 1) mob.speak("Got one!");
		bite = 80 + mob.getRandom().nextInt(120);
		if (caught >= 4) mob.remember("Had a good day on the water");
	}
}
