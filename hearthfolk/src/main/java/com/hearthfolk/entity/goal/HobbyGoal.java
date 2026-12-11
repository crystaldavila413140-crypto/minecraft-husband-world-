package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Hobby;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** In the free afternoon each villager wanders off a little way and enjoys their hobby. */
public class HobbyGoal extends Goal {
	private final HearthmanEntity mob;
	private Vec3 spot;
	private int age;
	private int doing;
	private int cooldown;

	public HobbyGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (mob.getJob() == com.hearthfolk.entity.Job.TRAVELER) return false;
		if (!mob.isLeisureTime() || mob.hobbyDoneToday() || mob.isGlum() || mob.isSleeping()) return false;
		if (mob.getTarget() != null || mob.isFollowingPlayer() || mob.shouldFollowFamily() || mob.getActivityKind() != 0) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 40;
		spot = LandRandomPos.getPos(mob, 7, 3);
		return spot != null;
	}

	@Override
	public boolean canContinueToUse() {
		return mob.isLeisureTime() && mob.getTarget() == null && !mob.isFollowingPlayer() && mob.getActivityKind() == 0
				&& age < 1800 && doing < 500;
	}

	@Override
	public void start() {
		age = 0;
		doing = 0;
		mob.holdItem(new ItemStack(mob.getHobby().item));
		mob.getNavigation().moveTo(spot.x, spot.y, spot.z, 0.9);
	}

	@Override
	public void stop() {
		mob.getNavigation().stop();
		mob.restoreGear();
		if (doing >= 500) {
			mob.markHobby();
			mob.addFun(15);
			mob.noteHobby();
			if (mob.secret() == com.hearthfolk.entity.SecretDrive.ARTIST) mob.addFun(15);
			mob.hearts(3);
			mob.remember("Spent the afternoon " + mob.getHobby().title.toLowerCase());
		}
	}

	@Override
	public void tick() {
		age++;
		if (mob.distanceToSqr(spot.x, spot.y, spot.z) > 4.0) {
			if (mob.getNavigation().isDone() && age % 20 == 0) mob.getNavigation().moveTo(spot.x, spot.y, spot.z, 0.9);
			return;
		}
		mob.getNavigation().stop();
		doing++;
		Hobby h = mob.getHobby();
		mob.getLookControl().setLookAt(spot.x + 2.0, mob.getEyeY() + (h == Hobby.BIRDWATCHING ? 3.0 : -0.5), spot.z);
		if (doing % 50 == 0) mob.sparks(h.particle, 2);
		if (doing % 200 == 100 && mob.getSay().isEmpty()) mob.speak(h.lines[mob.getRandom().nextInt(h.lines.length)]);
	}
}
