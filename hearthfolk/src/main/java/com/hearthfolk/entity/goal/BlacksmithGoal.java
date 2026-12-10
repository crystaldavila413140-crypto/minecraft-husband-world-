package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Job;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.AnvilBlock;

import java.util.EnumSet;

/** The blacksmith spends the working day hammering at the anvil, sending up sparks. */
public class BlacksmithGoal extends Goal {
	private final HearthmanEntity mob;
	private BlockPos anvil;
	private int timer;
	private int hits;
	private int fuel;

	public BlacksmithGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (mob.getJob() != Job.BLACKSMITH || !mob.canWork() || mob.isCaptive()) return false;
		if (mob.getTarget() != null || mob.getRandom().nextInt(40) != 0) return false;
		anvil = GoalUtil.findNearest(mob, GoalUtil.RADIUS, p -> mob.level().getBlockState(p).getBlock() instanceof AnvilBlock);
		return anvil != null;
	}

	@Override
	public boolean canContinueToUse() {
		return anvil != null && mob.canWork() && mob.getTarget() == null && timer < 600
				&& mob.level().getBlockState(anvil).getBlock() instanceof AnvilBlock;
	}

	@Override
	public void start() {
		timer = 0;
	}

	@Override
	public void tick() {
		timer++;
		if (GoalUtil.distSq(mob, anvil) > 4.0) {
			if (timer % 20 == 1) GoalUtil.moveTo(mob, anvil, 0.9);
			return;
		}
		mob.getNavigation().stop();
		mob.getLookControl().setLookAt(anvil.getX() + 0.5, anvil.getY() + 0.5, anvil.getZ() + 0.5);
		if (timer % 30 == 0) {
			mob.swing(InteractionHand.MAIN_HAND);
			if (++hits % 4 == 0) smelt();
			mob.level().playSound(null, anvil, SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.35f, 1.4f);
			if (mob.level() instanceof ServerLevel sl) {
				sl.sendParticles(ParticleTypes.CRIT, anvil.getX() + 0.5, anvil.getY() + 1.0, anvil.getZ() + 0.5, 5, 0.2, 0.1, 0.2, 0.3);
			}
		}
	}

	/** Turns raw iron the miners brought into ingots, burning a piece of coal for every few. */
	private void smelt() {
		var inv = mob.getInventory();
		int ore = -1, coal = -1;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			var s = inv.getItem(i);
			if (ore < 0 && (s.is(net.minecraft.world.item.Items.RAW_IRON) || s.is(net.minecraft.world.item.Items.IRON_ORE))) ore = i;
			if (coal < 0 && s.is(net.minecraft.world.item.Items.COAL)) coal = i;
		}
		if (ore < 0) return;
		if (fuel <= 0) {
			if (coal < 0) return;
			inv.getItem(coal).shrink(1);
			fuel = 3;
		}
		inv.getItem(ore).shrink(1);
		fuel--;
		var left = inv.addItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT));
		if (!left.isEmpty()) mob.spawnAtLocation(left);
	}

	@Override
	public void stop() {
		anvil = null;
	}
}
