package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;

/** At dusk the village gathers in the great hall to eat, talk and swap news. */
public class DinnerGoal extends Goal {
	private static final String[] LINES = {"Pass the bread!", "Delicious.", "Good company tonight.", "What a day.", "Is there more stew?", "Did you hear the news?"};

	private final HearthmanEntity mob;
	private int age;
	private int seated;
	private boolean ate;
	private int cooldown;

	public DinnerGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (!mob.wantsDinner()) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 40;
		return true;
	}

	@Override
	public boolean canContinueToUse() {
		return mob.getTarget() == null && !mob.isSleeping() && !mob.isFollowingPlayer() && age < 2400 && seated < 320 && mob.getHall() != null;
	}

	@Override
	public void start() {
		age = 0;
		seated = 0;
		ate = false;
	}

	@Override
	public void stop() {
		mob.getNavigation().stop();
		mob.markDinner(); // arrived or not, the evening is over for this one
		if (seated >= 320) {
			mob.hearts(3);
			mob.remember("Shared dinner in the great hall");
			String news = mob.pickGossip();
			if (news != null) mob.shareNews(news, 10.0);
			List<HearthmanEntity> near = mob.level().getEntitiesOfClass(HearthmanEntity.class, mob.getBoundingBox().inflate(8.0, 3.0, 8.0),
					e -> e != mob && e.isAlive() && !e.isNoble() && !e.isInfant() && !e.isStalker());
			for (HearthmanEntity e : near) mob.addFeeling(e.getUUID(), 1);
		}
	}

	@Override
	public void tick() {
		age++;
		BlockPos hall = mob.getHall();
		double dist = mob.distanceToSqr(hall.getX() + 0.5, hall.getY(), hall.getZ() + 0.5);
		if (dist > 16.0) {
			if (age % 20 == 1 || mob.getNavigation().isDone()) {
				if (dist > 900.0) {
					Vec3 leg = DefaultRandomPos.getPosTowards(mob, 24, 6, Vec3.atBottomCenterOf(hall), 0.6);
					if (leg != null) mob.getNavigation().moveTo(leg.x, leg.y, leg.z, 1.0);
					else mob.getNavigation().moveTo(hall.getX() + 0.5, hall.getY(), hall.getZ() + 0.5, 1.0);
				} else {
					mob.getNavigation().moveTo(hall.getX() + 0.5 + mob.getRandom().nextInt(5) - 2, hall.getY(), hall.getZ() + 0.5 + mob.getRandom().nextInt(5) - 2, 1.0);
				}
			}
			return;
		}
		if (!mob.getNavigation().isDone() && seated == 0) return;
		mob.getNavigation().stop();
		seated++;
		List<HearthmanEntity> mates = mob.level().getEntitiesOfClass(HearthmanEntity.class, mob.getBoundingBox().inflate(5.0, 2.0, 5.0),
				e -> e != mob && !e.isNoble() && e.isAlive());
		if (!mates.isEmpty()) mob.getLookControl().setLookAt(mates.get(0), 20.0f, 20.0f);
		if (!ate && seated == 30) {
			ate = true;
			eat(hall);
		}
		if (seated % 100 == 40 && mob.getSay().isEmpty()) {
			mob.speak(LINES[mob.getRandom().nextInt(LINES.length)]);
			mob.sparks(ParticleTypes.NOTE, 1);
		}
	}

	private void eat(BlockPos hall) {
		if (mob.getHunger() >= 90) return;
		int slot = mob.findFoodSlot();
		if (slot < 0) {
			for (BlockPos p : BlockPos.betweenClosed(hall.offset(-12, -3, -12), hall.offset(12, 4, 12))) {
				if (!GoalUtil.isChest(mob.level(), p)) continue;
				Container c = GoalUtil.containerAt(mob.level(), p);
				if (c == null) continue;
				for (int i = 0; i < c.getContainerSize(); i++) {
					ItemStack s = c.getItem(i);
					if (!s.isEmpty() && s.has(DataComponents.FOOD) && !mob.dislikesItem(s)) {
						ItemStack one = c.removeItem(i, 1);
						ItemStack rest = mob.getInventory().addItem(one);
						if (!rest.isEmpty()) mob.spawnAtLocation(rest);
						slot = mob.findFoodSlot();
						break;
					}
				}
				if (slot >= 0) break;
			}
		}
		if (slot >= 0) mob.eatSlot(slot);
	}
}
