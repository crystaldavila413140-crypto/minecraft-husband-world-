package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Job;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.EnumSet;
import java.util.List;

/** In their free time and at dusk villagers gather at the plaza, fairy ring, rink or harbour to dance together. */
public class PartyGoal extends Goal {
	private static final String[] LINES = {"Dance with me!", "What a lovely tune!", "Whee!", "Round and round!", "I love this song!", "Look at us go!"};

	private final HearthmanEntity mob;
	private BlockPos spot;
	private int cooldown;
	private int timer;
	private int length;

	public PartyGoal(HearthmanEntity mob) {
		this.mob = mob;
		this.cooldown = 400 + mob.getRandom().nextInt(800);
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	private boolean partyTime() {
		if (mob.level().isThundering()) return false;
		if (mob.isLeisureTime()) return true;
		long t = mob.level().getDayTime() % 24000L;
		return t >= 13200L && t < 15000L;
	}

	private BlockPos spotFor() {
		BlockPos h = mob.getHall();
		if (h == null) return null;
		int dx;
		int dz;
		switch (mob.getRegion()) {
			case 1 -> { dx = 57; dz = 15; }   // harbour
			case 2 -> { dx = 61; dz = 27; }   // skating rink
			case 3 -> { dx = 11; dz = -9; }   // fairy ring
			default -> { dx = 0; dz = 6; }    // plaza
		}
		BlockPos p = h.offset(dx, 0, dz);
		return mob.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
	}

	@Override
	public boolean canUse() {
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 200 + mob.getRandom().nextInt(400);
		if (mob.isKid() || mob.isInfant() || mob.isSleeping() || mob.isNoble() || mob.isStalker() || mob.isCaptive()
				|| mob.isElder() || mob.getTarget() != null || mob.isFollowingPlayer() || mob.shouldFollowFamily()) return false;
		Job j = mob.getJob();
		if (j == Job.KNIGHT || j == Job.MINER || j == Job.HEALER || j == Job.PRIEST) return false;
		if (j == Job.TRAVELER && !mob.isLingering()) return false;
		if (!partyTime() || mob.getFun() >= 85) return false;
		spot = spotFor();
		if (spot == null) return false;
		// someone else already dancing nearby makes it likelier we join in
		boolean crowd = !mob.level().getEntitiesOfClass(HearthmanEntity.class, new net.minecraft.world.phys.AABB(spot).inflate(6.0),
				e -> e != mob && e.danceSpot != null).isEmpty();
		if (mob.distanceToSqr(spot.getX(), spot.getY(), spot.getZ()) > 60.0 * 60.0) return false;
		return crowd || mob.getRandom().nextInt(mob.getFun() < 40 ? 2 : 5) == 0;
	}

	@Override
	public boolean canContinueToUse() {
		return spot != null && timer < length && mob.getTarget() == null && !mob.isSleeping() && partyTime();
	}

	@Override
	public void start() {
		timer = 0;
		length = 500 + mob.getRandom().nextInt(300);
		mob.getNavigation().moveTo(spot.getX() + 0.5 + (mob.getRandom().nextDouble() - 0.5) * 3.0, spot.getY(),
				spot.getZ() + 0.5 + (mob.getRandom().nextDouble() - 0.5) * 3.0, 1.0);
	}

	@Override
	public void stop() {
		if (timer >= length - 1) {
			mob.addFun(25);
			mob.hearts(2);
			mob.remember("Danced with the neighbours");
			mob.speak("That was wonderful!");
		}
		mob.danceSpot = null;
		spot = null;
		mob.getNavigation().stop();
		cooldown = 1200 + mob.getRandom().nextInt(1200);
	}

	@Override
	public void tick() {
		timer++;
		double dist = mob.distanceToSqr(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
		if (dist > 36.0) {
			mob.danceSpot = null;
			if (timer % 20 == 0 || mob.getNavigation().isDone()) {
				mob.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 1.0);
			}
			return;
		}
		mob.danceSpot = spot;
		if (dist > 9.0) {
			if (mob.getNavigation().isDone()) mob.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0.8);
		} else {
			mob.getNavigation().stop();
		}
		// the dance: spin, hop and wave
		mob.setYRot(mob.getYRot() + 18.0f);
		mob.yBodyRot = mob.getYRot();
		mob.yHeadRot = mob.getYRot();
		if (timer % 16 == 0 && mob.onGround()) mob.getJumpControl().jump();
		if (timer % 10 == 0) mob.swing(InteractionHand.MAIN_HAND);
		if (timer % 30 == 0) {
			mob.sparks(ParticleTypes.NOTE, 1);
			if (mob.getRandom().nextInt(4) == 0) mob.speak(LINES[mob.getRandom().nextInt(LINES.length)]);
		}
		if (timer % 100 == 0) {
			mob.addFun(5);
			List<HearthmanEntity> mates = mob.level().getEntitiesOfClass(HearthmanEntity.class, mob.getBoundingBox().inflate(5.0),
					e -> e != mob && e.danceSpot != null);
			for (HearthmanEntity e : mates) {
				mob.addFeeling(e.getUUID(), 1);
			}
		}
	}
}
