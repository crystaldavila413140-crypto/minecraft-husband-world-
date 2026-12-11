package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;

import java.util.function.Predicate;

/** Small helpers shared by all Hearthman goals. */
final class GoalUtil {
	static final int RADIUS = 16;
	static final int HEIGHT = 6;

	/** Closest block (to the Hearthman) near his home that matches. Scans a box, so call it sparingly. */
	static BlockPos findNearest(HearthmanEntity e, int radius, Predicate<BlockPos> test) {
		BlockPos center = e.getHome();
		if (radius == RADIUS && e.getJob() == com.hearthfolk.entity.Job.FARMER) radius = 22; // the big field is wide
		BlockPos best = null;
		double bestDist = Double.MAX_VALUE;
		for (BlockPos p : BlockPos.betweenClosed(center.offset(-radius, -HEIGHT, -radius), center.offset(radius, HEIGHT, radius))) {
			if (!test.test(p)) continue;
			double d = p.distSqr(e.blockPosition());
			if (d < bestDist) {
				bestDist = d;
				best = p.immutable();
			}
		}
		return best;
	}

	static boolean isChest(Level level, BlockPos p) {
		return level.getBlockState(p).getBlock() instanceof ChestBlock;
	}

	static Container containerAt(Level level, BlockPos p) {
		return HopperBlockEntity.getContainerAt(level, p);
	}

	static boolean moveTo(HearthmanEntity e, BlockPos p, double speed) {
		return e.getNavigation().moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, speed);
	}

	static double distSq(HearthmanEntity e, BlockPos p) {
		return e.distanceToSqr(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
	}

	private GoalUtil() {}
}
