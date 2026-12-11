package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Job;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Fairy Glen gardeners shear the mooshrooms for mushrooms (the cows keep their mushrooms, fairy magic grows them back).
 * The haul is stowed in the shed chest by DepositGoal and the cooks make it into soup.
 */
public class ShearMooshroomGoal extends Goal {
	/** When each cow may next be sheared (game time). */
	private static final Map<UUID, Long> READY = new HashMap<>();

	private final HearthmanEntity mob;
	private MushroomCow cow;
	private int cooldown;
	private int giveUp;
	private int snip;

	public ShearMooshroomGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (mob.getJob() != Job.FARMER || mob.getRegion() != 3 || !mob.canWork() || !mob.hasRoom()) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 80;
		long now = mob.level().getGameTime();
		cow = null;
		double best = Double.MAX_VALUE;
		for (MushroomCow c : mob.level().getEntitiesOfClass(MushroomCow.class, mob.getBoundingBox().inflate(24.0, 6.0, 24.0))) {
			if (c.isBaby() || READY.getOrDefault(c.getUUID(), 0L) > now) continue;
			double d = mob.distanceToSqr(c);
			if (d < best) {
				best = d;
				cow = c;
			}
		}
		return cow != null;
	}

	@Override
	public boolean canContinueToUse() {
		return cow != null && cow.isAlive() && mob.canWork() && giveUp < 400;
	}

	@Override
	public void start() {
		giveUp = 0;
		snip = 0;
		mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.SHEARS));
		mob.getNavigation().moveTo(cow, 1.0);
	}

	@Override
	public void stop() {
		cow = null;
		mob.getNavigation().stop();
		mob.restoreJobGear();
	}

	@Override
	public void tick() {
		giveUp++;
		mob.getLookControl().setLookAt(cow, 30.0f, 30.0f);
		if (mob.distanceToSqr(cow) > 4.0) {
			if (mob.getNavigation().isDone() || giveUp % 30 == 0) mob.getNavigation().moveTo(cow, 1.0);
			return;
		}
		mob.getNavigation().stop();
		snip++;
		if (snip % 10 == 1) {
			mob.swing(InteractionHand.MAIN_HAND);
			mob.level().playSound(null, cow.blockPosition(), SoundEvents.SHEEP_SHEAR, SoundSource.NEUTRAL, 0.8f, 1.1f);
		}
		if (snip >= 30) {
			READY.put(cow.getUUID(), mob.level().getGameTime() + 3000L);
			int n = 2 + mob.getRandom().nextInt(3);
			ItemStack haul = new ItemStack(mob.getRandom().nextInt(5) < 3 ? Items.RED_MUSHROOM : Items.BROWN_MUSHROOM, n);
			ItemStack rest = mob.getInventory().addItem(haul);
			if (!rest.isEmpty()) mob.spawnAtLocation(rest);
			if (mob.level() instanceof ServerLevel sl) {
				sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, cow.getX(), cow.getY() + 1.2, cow.getZ(), 6, 0.4, 0.3, 0.4, 0.02);
			}
			mob.hearts(1);
			cow = null;
		}
	}
}
