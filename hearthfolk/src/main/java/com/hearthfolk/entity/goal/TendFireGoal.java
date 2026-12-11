package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Job;
import com.hearthfolk.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumSet;

/** Lodge keepers walk round the village campfires, stoking (and relighting) each one, and now and then brew warm syrup. */
public class TendFireGoal extends Goal {
	private final HearthmanEntity mob;
	private BlockPos fire;
	private int cooldown = 60;
	private int giveUp;
	private int stoking;

	public TendFireGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	private BlockPos pickFire() {
		BlockPos centre = mob.getHall() != null ? mob.getHall().offset(38, 0, 8) : mob.getHome();
		java.util.List<BlockPos> fires = new java.util.ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(centre.offset(-48, -3, -26), centre.offset(48, 3, 26))) {
			if (mob.level().getBlockState(p).is(Blocks.CAMPFIRE)) fires.add(p.immutable());
		}
		if (fires.isEmpty()) return null;
		return fires.get(mob.getRandom().nextInt(fires.size()));
	}

	@Override
	public boolean canUse() {
		if (mob.getJob() != Job.LODGEKEEPER || !mob.canWork() || mob.getTarget() != null) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 150 + mob.getRandom().nextInt(150);
		fire = pickFire();
		return fire != null;
	}

	@Override
	public boolean canContinueToUse() {
		return fire != null && mob.canWork() && giveUp < 900 && mob.level().getBlockState(fire).is(Blocks.CAMPFIRE);
	}

	@Override
	public void start() {
		giveUp = 0;
		stoking = 0;
		GoalUtil.moveTo(mob, fire, 1.0);
	}

	@Override
	public void stop() {
		fire = null;
		cooldown = 200 + mob.getRandom().nextInt(200);
		mob.getNavigation().stop();
	}

	@Override
	public void tick() {
		giveUp++;
		mob.getLookControl().setLookAt(fire.getX() + 0.5, fire.getY() + 0.4, fire.getZ() + 0.5);
		if (GoalUtil.distSq(mob, fire) > 6.25) {
			if (mob.getNavigation().isDone()) GoalUtil.moveTo(mob, fire, 1.0);
			return;
		}
		mob.getNavigation().stop();
		if (!(mob.level() instanceof ServerLevel sl)) return;
		if (stoking % 15 == 0) {
			mob.swing(InteractionHand.MAIN_HAND);
			sl.sendParticles(ParticleTypes.FLAME, fire.getX() + 0.5, fire.getY() + 0.6, fire.getZ() + 0.5, 6, 0.2, 0.1, 0.2, 0.02);
			sl.playSound(null, fire, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.8f, 1.0f);
		}
		if (++stoking < 60) return;
		BlockState st = mob.level().getBlockState(fire);
		if (st.hasProperty(CampfireBlock.LIT) && !st.getValue(CampfireBlock.LIT)) {
			mob.level().setBlock(fire, st.setValue(CampfireBlock.LIT, true), 3);
			mob.speak("Cold again? Not on my watch.");
		} else if (mob.getRandom().nextInt(3) == 0) {
			mob.speak("Nice and toasty.");
		}
		if (mob.getRandom().nextInt(3) == 0 && mob.hasRoom()) {
			mob.getInventory().addItem(new ItemStack(ModItems.MAPLE_SYRUP));
			mob.remember("Brewed warm syrup by the fire");
		}
		fire = null;
	}
}
