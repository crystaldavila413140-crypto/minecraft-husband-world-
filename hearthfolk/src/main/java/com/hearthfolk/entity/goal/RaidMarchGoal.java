package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.MarauderEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** A raiding party marches on the village a stretch at a time. */
public class RaidMarchGoal extends Goal {
	private final MarauderEntity mob;
	private int cooldown;

	public RaidMarchGoal(MarauderEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE));
	}

	@Override
	public boolean canUse() {
		BlockPos t = mob.getRaidTarget();
		return mob.isRaider() && t != null && mob.getTarget() == null
				&& mob.distanceToSqr(t.getX(), mob.getY(), t.getZ()) > 14.0 * 14.0;
	}

	@Override
	public boolean canContinueToUse() {
		return canUse();
	}

	@Override
	public void tick() {
		if (cooldown-- > 0) return;
		cooldown = 30;
		BlockPos t = mob.getRaidTarget();
		Vec3 dir = new Vec3(t.getX() - mob.getX(), 0, t.getZ() - mob.getZ());
		double len = dir.length();
		if (len < 1.0) return;
		double step = Math.min(24.0, len);
		double x = mob.getX() + dir.x / len * step;
		double z = mob.getZ() + dir.z / len * step;
		int y = mob.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) x, (int) z);
		mob.getNavigation().moveTo(x, y, z, 1.15);
	}
}
