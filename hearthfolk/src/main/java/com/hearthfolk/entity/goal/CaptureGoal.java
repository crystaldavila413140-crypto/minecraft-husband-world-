package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.MarauderEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

/** With no men left to fight, a marauder drags a woman off to the outpost cage. */
public class CaptureGoal extends Goal {
	private final MarauderEntity mob;
	private HearthmanEntity victim;
	private int timer;

	public CaptureGoal(MarauderEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (mob.getOutpost() == null || mob.getTarget() != null || mob.getRandom().nextInt(10) != 0) return false;
		List<HearthmanEntity> women = mob.level().getEntitiesOfClass(HearthmanEntity.class,
				mob.getBoundingBox().inflate(28.0, 8.0, 28.0), HearthmanEntity::canBeKidnapped);
		victim = women.stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
		return victim != null;
	}

	@Override
	public boolean canContinueToUse() {
		return victim != null && victim.isAlive() && victim.canBeKidnapped() && mob.getTarget() == null && timer < 600;
	}

	@Override
	public void start() {
		timer = 0;
	}

	@Override
	public void tick() {
		timer++;
		if (timer % 10 == 1) mob.getNavigation().moveTo(victim, 1.25);
		mob.getLookControl().setLookAt(victim, 30.0f, 30.0f);
		if (mob.distanceToSqr(victim) < 6.0 && mob.level() instanceof ServerLevel sl) {
			BlockPos cage = cageCell(sl, mob.getOutpost());
			victim.capture(cage);
			sl.playSound(null, mob.blockPosition(), SoundEvents.PILLAGER_CELEBRATE, SoundSource.HOSTILE, 1.0f, 1.0f);
			sl.getServer().getPlayerList().broadcastSystemMessage(
					Component.literal(victim.getName().getString() + " has been dragged off to the Marauder outpost!")
							.withStyle(ChatFormatting.DARK_RED), false);
			victim = null;
		}
	}

	/** A free spot inside the cage (the cage stands on the outpost's cell, which may be on a hill). */
	public static BlockPos cageCell(ServerLevel level, BlockPos outpost) {
		int x = outpost.getX() + level.random.nextInt(3) - 1;
		int z = outpost.getZ() + level.random.nextInt(3) - 1;
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		return new BlockPos(x, y, z);
	}

	@Override
	public void stop() {
		victim = null;
		mob.getNavigation().stop();
	}
}
