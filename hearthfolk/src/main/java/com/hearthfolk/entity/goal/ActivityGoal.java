package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

/** A spouse's invitation to fish or picnic: walk to the spot, wait for the player, and share a minute together. */
public class ActivityGoal extends Goal {
	private final HearthmanEntity mob;
	private int age;

	public ActivityGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		return mob.getActivityKind() != 0 && mob.getActivityPos() != null && mob.getActivityPlayer() != null;
	}

	@Override
	public boolean canContinueToUse() {
		return mob.getActivityKind() != 0 && mob.getTarget() == null && !mob.isFollowingPlayer() && mob.getActivityPlayer() != null;
	}

	@Override
	public void start() {
		age = 0;
		BlockPos p = mob.getActivityPos();
		mob.getNavigation().moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 1.0);
	}

	@Override
	public void stop() {
		mob.getNavigation().stop();
		if (mob.getActivityKind() != 0) mob.endActivity(false, null);
	}

	@Override
	public void tick() {
		age++;
		Player player = mob.getActivityPlayer();
		BlockPos spot = mob.getActivityPos();
		if (age > 6000 || player == null) {
			mob.endActivity(false, player);
			return;
		}
		if (mob.distanceToSqr(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5) > 2.5) {
			if (age % 10 == 0) mob.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 1.0);
			return;
		}
		mob.getNavigation().stop();
		BlockPos water = mob.getActivityWater();
		boolean fishing = mob.getActivityKind() == 1;
		boolean cooking = mob.getActivityKind() == 3;
		if ((fishing || cooking) && water != null) mob.getLookControl().setLookAt(water.getX() + 0.5, water.getY(), water.getZ() + 0.5);
		else mob.getLookControl().setLookAt(player, 20.0f, 20.0f);
		if (age % 10 == 0) mob.emote(fishing ? HearthmanEntity.EMOTE_FISH : HearthmanEntity.EMOTE_EAT, 14);
		if (mob.level() instanceof ServerLevel sl) {
			if (cooking && water != null && age % 20 == 0) {
				sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, water.getX() + 0.5, water.getY() + 1.0, water.getZ() + 0.5, 1, 0.1, 0.1, 0.1, 0.01);
			}
			if (fishing && water != null && age % 25 == 0) {
				sl.sendParticles(ParticleTypes.FISHING, water.getX() + 0.5, water.getY() + 1.0, water.getZ() + 0.5, 4, 0.3, 0.05, 0.3, 0.02);
			}
		}
		// the time only counts while the player is close by
		if (mob.distanceToSqr(player) < 100.0) {
			mob.activityProgress++;
			if (mob.activityProgress % 100 == 0) mob.hearts(3);
			if (mob.activityProgress >= 600) mob.endActivity(true, player);
		}
	}
}
