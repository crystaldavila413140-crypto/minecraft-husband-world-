package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.Dishes;
import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Job;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;

/** Cooks turn the larder's ingredients into proper dishes, the same ones players can craft. */
public class DishGoal extends Goal {
	private final HearthmanEntity mob;
	private BlockPos chest;
	private Dishes.Dish dish;
	private int cooldown = 200;
	private int timer;

	public DishGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	private static boolean plain(ItemStack s, Item item) {
		return s.is(item) && !s.has(DataComponents.CUSTOM_NAME);
	}

	private static int count(Container c, Item item) {
		int n = 0;
		for (int i = 0; i < c.getContainerSize(); i++) {
			if (plain(c.getItem(i), item)) n += c.getItem(i).getCount();
		}
		return n;
	}

	private boolean canMake(Dishes.Dish d, Container store) {
		List<Item> needed = new ArrayList<>();
		for (String id : d.ingredients()) needed.add(d.item(id));
		for (Item it : new java.util.HashSet<>(needed)) {
			int want = Collections.frequency(needed, it);
			int have = count(mob.getInventory(), it) + (store == null ? 0 : count(store, it));
			if (have < want) return false;
		}
		return true;
	}

	@Override
	public boolean canUse() {
		if (mob.getJob() != Job.COOK || mob.isKid() || !mob.canWork() || mob.getTarget() != null || mob.onTrip) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 300 + mob.getRandom().nextInt(200);
		chest = GoalUtil.findNearest(mob, GoalUtil.RADIUS + 4, p -> GoalUtil.isChest(mob.level(), p));
		if (chest == null) return false;
		Container store = GoalUtil.containerAt(mob.level(), chest);
		List<Dishes.Dish> options = new ArrayList<>(List.of(Dishes.ALL));
		Collections.shuffle(options, new java.util.Random(mob.getRandom().nextLong()));
		for (Dishes.Dish d : options) {
			if (canMake(d, store)) {
				dish = d;
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean canContinueToUse() {
		return dish != null && chest != null && mob.getTarget() == null && timer < 500;
	}

	@Override
	public void start() {
		timer = 0;
		GoalUtil.moveTo(mob, chest, 1.0);
	}

	@Override
	public void stop() {
		dish = null;
		chest = null;
		mob.getNavigation().stop();
	}

	@Override
	public void tick() {
		timer++;
		mob.getLookControl().setLookAt(chest.getX() + 0.5, chest.getY() + 0.5, chest.getZ() + 0.5);
		if (GoalUtil.distSq(mob, chest) > 6.25) {
			if (mob.getNavigation().isDone()) GoalUtil.moveTo(mob, chest, 1.0);
			return;
		}
		mob.getNavigation().stop();
		if (timer % 8 == 0) mob.swing(InteractionHand.MAIN_HAND);
		if (mob.level() instanceof ServerLevel sl && timer % 5 == 0) {
			sl.sendParticles(ParticleTypes.SMOKE, chest.getX() + 0.5, chest.getY() + 1.0, chest.getZ() + 0.5, 2, 0.2, 0.1, 0.2, 0.01);
		}
		if (timer < 60) return;
		Container store = GoalUtil.containerAt(mob.level(), chest);
		if (!canMake(dish, store)) {
			dish = null;
			return;
		}
		for (String id : dish.ingredients()) take(dish.item(id), store);
		ItemStack made = dish.create();
		ItemStack rest = mob.getInventory().addItem(made);
		if (!rest.isEmpty()) mob.spawnAtLocation(rest);
		mob.hearts(3);
		mob.level().playSound(null, mob.blockPosition(), SoundEvents.CAMPFIRE_CRACKLE, SoundSource.NEUTRAL, 0.8f, 1.2f);
		dish = null;
	}

	private void take(Item item, Container store) {
		Container pockets = mob.getInventory();
		for (int i = 0; i < pockets.getContainerSize(); i++) {
			if (plain(pockets.getItem(i), item)) {
				pockets.removeItem(i, 1);
				return;
			}
		}
		if (store == null) return;
		for (int i = 0; i < store.getContainerSize(); i++) {
			if (plain(store.getItem(i), item)) {
				store.removeItem(i, 1);
				return;
			}
		}
	}
}
