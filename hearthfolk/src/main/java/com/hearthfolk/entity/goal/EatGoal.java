package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;

import java.util.EnumSet;

/**
 * Hearthfolk only get their health back by eating. When hurt (and not fighting) they eat something from
 * their pockets, or walk to the larder chest and take a bite from there.
 */
public class EatGoal extends Goal {
	private final HearthmanEntity mob;
	private BlockPos chest;
	private int slot = -1;
	private int timer;
	private int cooldown;
	private int giveUp;

	public EatGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (mob.isSleeping() || mob.getTarget() != null || !mob.wantsFood()) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 40;
		slot = mob.findFoodSlot();
		if (slot >= 0) return true;
		chest = GoalUtil.findNearest(mob, GoalUtil.RADIUS + 4, p -> GoalUtil.isChest(mob.level(), p) && hasFood(p));
		return chest != null;
	}

	private boolean hasFood(BlockPos p) {
		Container c = GoalUtil.containerAt(mob.level(), p);
		if (c == null) return false;
		for (int i = 0; i < c.getContainerSize(); i++) {
			ItemStack s = c.getItem(i);
			if (!s.isEmpty() && s.has(DataComponents.FOOD) && !mob.dislikesItem(s)) return true;
		}
		return false;
	}

	@Override
	public boolean canContinueToUse() {
		return mob.getTarget() == null && mob.stillHungry() && giveUp < 400 && (slot >= 0 || chest != null);
	}

	@Override
	public void start() {
		timer = 0;
		giveUp = 0;
		if (slot < 0 && chest != null) GoalUtil.moveTo(mob, chest, 1.0);
	}

	@Override
	public void stop() {
		slot = -1;
		chest = null;
		timer = 0;
		mob.getNavigation().stop();
		cooldown = 100;
	}

	@Override
	public void tick() {
		giveUp++;
		if (slot < 0) {
			// walk to the larder and take one food item
			mob.getLookControl().setLookAt(chest.getX() + 0.5, chest.getY() + 0.5, chest.getZ() + 0.5);
			if (GoalUtil.distSq(mob, chest) > 6.25) {
				if (mob.getNavigation().isDone()) GoalUtil.moveTo(mob, chest, 1.0);
				return;
			}
			Container c = GoalUtil.containerAt(mob.level(), chest);
			if (c != null) {
				for (int i = 0; i < c.getContainerSize(); i++) {
					ItemStack s = c.getItem(i);
					if (!s.isEmpty() && s.has(DataComponents.FOOD) && !mob.dislikesItem(s)) {
						ItemStack one = c.removeItem(i, 1);
						ItemStack rest = mob.getInventory().addItem(one);
						if (!rest.isEmpty()) c.setItem(i, rest);
						break;
					}
				}
			}
			chest = null;
			slot = mob.findFoodSlot();
			if (slot < 0) cooldown = 200;
			return;
		}
		mob.getNavigation().stop();
		timer++;
		if (timer % 6 == 0) {
			mob.playSound(net.minecraft.sounds.SoundEvents.GENERIC_EAT, 0.4f, 1.0f);
		}
		if (timer >= 32) {
			mob.eatSlot(mob.findFoodSlot());
			slot = mob.stillHungry() ? mob.findFoodSlot() : -1;
			timer = 0;
		}
	}
}
