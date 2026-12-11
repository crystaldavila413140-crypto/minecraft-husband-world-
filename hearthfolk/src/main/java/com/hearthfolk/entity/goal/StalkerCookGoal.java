package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * When the stalker is carrying raw food (loot from his fights, or food he picked up) and his player is close by,
 * he lights a little campfire beside them, cooks it piece by piece, puts the fire out, and serves the meal.
 */
public class StalkerCookGoal extends Goal {
	private enum Stage {COOK, SERVE}

	private final HearthmanEntity mob;
	private Player player;
	private BlockPos fire;
	private Stage stage;
	private int timer;
	private int cooldown = 600;
	private final List<ItemStack> plates = new ArrayList<>();

	public StalkerCookGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	private boolean hasRaw() {
		for (int i = 0; i < mob.getInventory().getContainerSize(); i++) {
			if (!mob.cookResult(mob.getInventory().getItem(i)).isEmpty()) return true;
		}
		return false;
	}

	private BlockPos findSpot() {
		BlockPos base = mob.blockPosition();
		for (int r = 1; r <= 3; r++) {
			for (int i = 0; i < 12; i++) {
				BlockPos p = base.offset(mob.getRandom().nextInt(2 * r + 1) - r, 0, mob.getRandom().nextInt(2 * r + 1) - r);
				if (p.equals(base)) continue;
				var level = mob.level();
				if (!level.getBlockState(p).isAir() || !level.getBlockState(p.above()).isAir()) continue;
				if (!level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) continue;
				return p;
			}
		}
		return null;
	}

	@Override
	public boolean canUse() {
		if (!mob.isStalker() || mob.isSleeping() || mob.isStalkerAngry() || mob.getTarget() != null) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 100;
		if (mob.level().isThundering() || mob.level().isRainingAt(mob.blockPosition())) return false;
		player = mob.stalkerPlayer();
		if (player == null || player.isSpectator() || mob.distanceToSqr(player) > 144.0) return false;
		boolean foraged = false;
		if (!hasRaw()) {
			// nothing in his pockets: sometimes he has been out foraging and has something to cook
			if (mob.getRandom().nextInt(3) != 0) return false;
			foraged = true;
		}
		fire = findSpot();
		if (fire == null) return false;
		if (foraged) {
			Item[] raw = {Items.BEEF, Items.PORKCHOP, Items.CHICKEN, Items.MUTTON, Items.COD, Items.SALMON, Items.POTATO, Items.CARROT, Items.RABBIT};
			int kinds = 1 + mob.getRandom().nextInt(2);
			for (int k = 0; k < kinds; k++) {
				mob.getInventory().addItem(new ItemStack(raw[mob.getRandom().nextInt(raw.length)], 2 + mob.getRandom().nextInt(3)));
			}
		}
		return hasRaw();
	}

	@Override
	public boolean canContinueToUse() {
		return stage != null && player != null && player.isAlive() && !mob.isStalkerAngry() && mob.getTarget() == null && timer < 1200;
	}

	@Override
	public void start() {
		timer = 0;
		stage = Stage.COOK;
		plates.clear();
		mob.getNavigation().stop();
		mob.level().setBlock(fire, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true), 3);
		mob.level().playSound(null, fire, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 0.8f, 1.0f);
		mob.speak("Let me cook something for you...");
	}

	@Override
	public void stop() {
		// put the fire out and tidy up
		if (fire != null && mob.level().getBlockState(fire).getBlock() instanceof CampfireBlock) {
			mob.level().setBlock(fire, Blocks.AIR.defaultBlockState(), 3);
		}
		for (ItemStack s : plates) {
			ItemStack rest = mob.getInventory().addItem(s);
			if (!rest.isEmpty()) mob.spawnAtLocation(rest);
		}
		plates.clear();
		fire = null;
		stage = null;
		player = null;
		mob.getNavigation().stop();
		cooldown = 2400 + mob.getRandom().nextInt(2400);
	}

	@Override
	public void tick() {
		timer++;
		if (stage == Stage.COOK) {
			if (fire == null || !(mob.level().getBlockState(fire).getBlock() instanceof CampfireBlock)) {
				stage = Stage.SERVE;
				return;
			}
			mob.getLookControl().setLookAt(fire.getX() + 0.5, fire.getY() + 0.5, fire.getZ() + 0.5);
			if (GoalUtil.distSq(mob, fire) > 9.0) {
				if (mob.getNavigation().isDone()) GoalUtil.moveTo(mob, fire, 1.0);
			} else {
				mob.getNavigation().stop();
			}
			if (timer % 8 == 0) mob.swing(InteractionHand.MAIN_HAND);
			if (mob.level() instanceof ServerLevel sl && timer % 5 == 0) {
				sl.sendParticles(ParticleTypes.SMOKE, fire.getX() + 0.5, fire.getY() + 1.0, fire.getZ() + 0.5, 2, 0.15, 0.1, 0.15, 0.01);
			}
			if (timer % 40 == 0) mob.level().playSound(null, fire, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.8f, 1.0f);
			if (timer % 60 == 0) {
				boolean cookedOne = false;
				for (int i = 0; i < mob.getInventory().getContainerSize() && !cookedOne; i++) {
					ItemStack s = mob.getInventory().getItem(i);
					ItemStack result = mob.cookResult(s);
					if (result.isEmpty()) continue;
					s.shrink(1);
					if (s.isEmpty()) mob.getInventory().setItem(i, ItemStack.EMPTY);
					plates.add(result);
					mob.hearts(1);
					cookedOne = true;
				}
				if (!cookedOne || plates.size() >= 8) {
					// done: put the fire out and bring the food over
					if (fire != null && mob.level().getBlockState(fire).getBlock() instanceof CampfireBlock) {
						mob.level().setBlock(fire, Blocks.AIR.defaultBlockState(), 3);
					}
					stage = Stage.SERVE;
				}
			}
			return;
		}
		// serve
		if (plates.isEmpty()) {
			stage = null;
			return;
		}
		mob.getLookControl().setLookAt(player, 30.0f, 30.0f);
		if (mob.distanceToSqr(player) > 4.0) {
			if (timer % 10 == 0 || mob.getNavigation().isDone()) mob.getNavigation().moveTo(player, 1.2);
			return;
		}
		StringBuilder names = new StringBuilder();
		int total = 0;
		for (ItemStack s : plates) {
			total += s.getCount();
			if (names.length() == 0) names.append(s.getHoverName().getString());
		}
		ItemStack first = plates.get(0);
		for (ItemStack s : plates) {
			mob.tossTo(player, s.copy());
		}
		plates.clear();
		mob.hearts(4);
		mob.level().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.NEUTRAL, 0.5f, 1.3f);
		player.displayClientMessage(Component.literal(mob.getName().getString() + " cooked you a meal: " + total + " x " + first.getHoverName().getString()
				+ (total > 1 && !names.toString().equals(first.getHoverName().getString()) ? " and more" : "") + " ♥")
				.withStyle(ChatFormatting.LIGHT_PURPLE), true);
		stage = null;
	}
}
