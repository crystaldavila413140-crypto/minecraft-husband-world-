package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;

import java.util.EnumSet;

/** At night (or in a storm) head for a free bed and sleep; by day, don't wander too far from home. */
public class GoHomeGoal extends Goal {
	private final HearthmanEntity mob;
	private BlockPos bed;
	private BlockPos spot;
	private int cooldown;
	private int giveUp;

	public GoHomeGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE));
	}

	private boolean isFreeBed(BlockPos p) {
		var s = mob.level().getBlockState(p);
		return s.is(BlockTags.BEDS) && s.getBlock() instanceof BedBlock && !s.getValue(BedBlock.OCCUPIED);
	}

	/** Always sleep at the pillow end: the sleeping pose is drawn relative to the head half of the bed. */
	private BlockPos headOf(BlockPos p) {
		var s = mob.level().getBlockState(p);
		if (s.getBlock() instanceof BedBlock && s.getValue(BedBlock.PART) == BedPart.FOOT) {
			return p.relative(s.getValue(BedBlock.FACING));
		}
		return p;
	}

	@Override
	public boolean canUse() {
		if (mob.isStalker()) return false; // he never sleeps: he watches
		if (mob.getJob() == com.hearthfolk.entity.Job.TRAVELER) return false;
		if (mob.isSleeping() || mob.shouldFollowFamily() || mob.isKid() && mob.getSpousePlayer() != null) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 60;
		if (mob.getJob() == com.hearthfolk.entity.Job.KNIGHT) {
			// the knight keeps watch all night: he never goes to bed, he just stays near the hamlet
			if (!mob.isNearHome(mob.blockPosition(), 24)) {
				bed = null;
				spot = mob.getHome();
				return true;
			}
			return false;
		}
		if (mob.isNightOrStorm()) {
			BlockPos found = GoalUtil.findNearest(mob, 12, this::isFreeBed);
			bed = found != null ? headOf(found) : null;
			spot = bed != null ? bed : mob.getHome();
			return mob.distanceToSqr(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5) > 4.0;
		}
		if (!mob.isNearHome(mob.blockPosition(), 24)) {
			bed = null;
			spot = mob.getHome();
			return true;
		}
		return false;
	}

	@Override
	public boolean canContinueToUse() {
		return spot != null && !mob.shouldFollowFamily() && !mob.isSleeping() && giveUp < 600;
	}

	@Override
	public void start() {
		giveUp = 0;
		GoalUtil.moveTo(mob, spot, 1.0);
	}

	@Override
	public void stop() {
		spot = null;
		bed = null;
		mob.getNavigation().stop();
	}

	@Override
	public void tick() {
		giveUp++;
		if (bed != null && mob.isNightOrStorm() && GoalUtil.distSq(mob, bed) < 3.5) {
			if (isFreeBed(bed)) mob.startSleeping(bed);
			spot = null;
			return;
		}
		if (mob.getNavigation().isDone()) {
			if (GoalUtil.distSq(mob, spot) < 9.0) {
				spot = null;
			} else {
				GoalUtil.moveTo(mob, spot, 1.0);
			}
		}
	}
}
