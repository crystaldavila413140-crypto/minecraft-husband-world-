package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Job;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;
import java.util.List;

/** The village toddlers go to the little school from the bright morning until midday and sit in on the lesson. */
public class SchoolGoal extends Goal {
	private static final String[] ANSWERS = {"Four!", "Me, me!", "A maple tree!", "Is it recess yet?", "I know this one!", "Yes, teacher!"};

	private final HearthmanEntity mob;
	private HearthmanEntity teacher;
	private BlockPos seat;
	private int cooldown;
	private int attended;

	public SchoolGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	/** Lessons run from the bright morning (tick 1000) to midday (tick 6000). */
	public static boolean inSession(Level level) {
		long t = level.getDayTime() % 24000L;
		return t >= 1000L && t < 6000L && !level.isThundering();
	}

	public static HearthmanEntity findTeacher(HearthmanEntity from, double range) {
		List<HearthmanEntity> t = from.level().getEntitiesOfClass(HearthmanEntity.class, from.getBoundingBox().inflate(range, 24.0, range),
				e -> e.isAlive() && e.getJob() == Job.TEACHER);
		HearthmanEntity best = null;
		double bd = Double.MAX_VALUE;
		for (HearthmanEntity e : t) {
			double d = from.distanceToSqr(e);
			if (d < bd) {
				bd = d;
				best = e;
			}
		}
		return best;
	}

	@Override
	public boolean canUse() {
		if (!mob.isKid() || mob.isInfant() || mob.playerKid() || mob.isPassenger() || mob.isSleeping() || mob.getTarget() != null) return false;
		if (!inSession(mob.level())) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 40;
		teacher = findTeacher(mob, 90.0);
		return teacher != null;
	}

	@Override
	public boolean canContinueToUse() {
		return teacher != null && teacher.isAlive() && inSession(mob.level()) && !mob.isPassenger() && mob.getTarget() == null;
	}

	@Override
	public void start() {
		attended = 0;
		int h = mob.getUUID().hashCode();
		BlockPos home = teacher.getHome();
		int dx = Math.floorMod(h, 5) - 2;
		int dz = Math.floorMod(h >> 4, 5) - 2;
		if (dx == 0 && dz == 0) dz = 2;
		seat = home.offset(dx, 0, dz);
		GoalUtil.moveTo(mob, seat, 1.1);
	}

	@Override
	public void stop() {
		if (attended >= 400 && !inSession(mob.level())) {
			mob.addFun(25);
			mob.hearts(3);
			mob.speak("School's out!");
			mob.remember("Went to school and learned something new");
		}
		teacher = null;
		seat = null;
		mob.getNavigation().stop();
		cooldown = 100;
	}

	@Override
	public void tick() {
		if (seat == null || teacher == null) return;
		if (GoalUtil.distSq(mob, seat) > 2.5) {
			if (mob.getNavigation().isDone()) GoalUtil.moveTo(mob, seat, 1.0);
			return;
		}
		mob.getNavigation().stop();
		attended++;
		mob.getLookControl().setLookAt(teacher, 30.0f, 30.0f);
		if (attended % 600 == 0) mob.addFun(5);
		if (attended % 260 == 0 && mob.getRandom().nextInt(2) == 0) mob.speak(ANSWERS[mob.getRandom().nextInt(ANSWERS.length)]);
	}
}
