package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.Blocks;

import java.util.EnumSet;

/** When they get grubby, villagers hop into the nearest pond for a few seconds and come out clean. */
public class WashGoal extends Goal {
	private final HearthmanEntity mob;
	private BlockPos pond;
	private int cooldown;
	private int giveUp;
	private int washTicks;

	public WashGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (!mob.wantsWash()) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 100;
		pond = GoalUtil.findNearest(mob, 26, p -> mob.level().getBlockState(p).is(Blocks.WATER)
				&& mob.level().getBlockState(p.above()).isAir());
		if (pond == null) {
			cooldown = 2400; // no water nearby: try again much later
			return false;
		}
		return true;
	}

	@Override
	public boolean canContinueToUse() {
		return pond != null && mob.getTarget() == null && !mob.isSleeping() && giveUp < 900 && mob.getHygiene() < 100;
	}

	@Override
	public void start() {
		giveUp = 0;
		washTicks = 0;
		GoalUtil.moveTo(mob, pond, 1.0);
	}

	@Override
	public void stop() {
		pond = null;
		mob.getNavigation().stop();
		cooldown = 200;
	}

	@Override
	public void tick() {
		giveUp++;
		mob.getLookControl().setLookAt(pond.getX() + 0.5, pond.getY() + 0.5, pond.getZ() + 0.5);
		boolean close = mob.distanceToSqr(pond.getX() + 0.5, pond.getY(), pond.getZ() + 0.5) < 3.0;
		if (!close) {
			if (mob.getNavigation().isDone()) GoalUtil.moveTo(mob, pond, 1.0);
			return;
		}
		mob.getNavigation().stop();
		washTicks++;
		if (washTicks % 2 == 0) mob.addHygiene(2);
		if (washTicks % 8 == 0 && mob.level() instanceof ServerLevel sl) {
			mob.swing(InteractionHand.MAIN_HAND);
			mob.emote(HearthmanEntity.EMOTE_WASH, 12);
			sl.sendParticles(ParticleTypes.SPLASH, mob.getX(), mob.getY() + 0.9, mob.getZ(), 10, 0.35, 0.3, 0.35, 0.1);
			sl.sendParticles(ParticleTypes.BUBBLE, mob.getX(), mob.getY() + 0.5, mob.getZ(), 4, 0.3, 0.2, 0.3, 0.05);
			sl.playSound(null, mob.blockPosition(), SoundEvents.PLAYER_SPLASH, SoundSource.NEUTRAL, 0.35f, 1.3f);
		}
		if (mob.getHygiene() >= 100 && mob.level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, mob.getX(), mob.getY() + 1.4, mob.getZ(), 6, 0.3, 0.3, 0.3, 0.0);
		}
	}
}
