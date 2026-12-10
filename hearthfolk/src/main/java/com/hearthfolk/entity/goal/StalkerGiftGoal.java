package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.EnumSet;

/** Every few minutes the stalker walks up to his player and leaves a gift: a flower, some food, or loot from his kills. */
public class StalkerGiftGoal extends Goal {
	private static final Item[] FLOWERS = {Items.POPPY, Items.DANDELION, Items.CORNFLOWER, Items.AZURE_BLUET,
			Items.OXEYE_DAISY, Items.ALLIUM, Items.LILY_OF_THE_VALLEY, Items.BLUE_ORCHID, Items.PINK_TULIP, Items.RED_TULIP};

	private final HearthmanEntity mob;
	private Player target;
	private int cooldown;
	private int timer;
	private int careCooldown = 600;
	private int mode; // 0 = ordinary gift, 1 = you looked hungry or hurt, 2 = good morning

	public StalkerGiftGoal(HearthmanEntity mob) {
		this.mob = mob;
		this.cooldown = 1200 + mob.getRandom().nextInt(1200);
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (!mob.isStalker() || mob.isSleeping() || mob.isStalkerAngry()) return false;
		if (mob.takeMorningGift()) {
			target = mob.stalkerPlayer();
			if (target != null && !target.isSpectator() && mob.distanceToSqr(target) < 900.0) {
				mode = 2;
				return true;
			}
		}
		if (careCooldown > 0) {
			careCooldown--;
		} else {
			careCooldown = 40;
			target = mob.stalkerPlayer();
			if (target != null && !target.isSpectator() && mob.distanceToSqr(target) < 900.0
					&& (target.getHealth() <= 10.0f || target.getFoodData().getFoodLevel() <= 6) && findSlot(true) >= 0) {
				careCooldown = 1200;
				mode = 1;
				return true;
			}
		}
		if (mob.getStalkerMood() < 1) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 400;
		target = mob.stalkerPlayer();
		if (target == null || target.isSpectator() || mob.distanceToSqr(target) > 900.0) return false;
		cooldown = 2400 + mob.getRandom().nextInt(2400);
		mode = 0;
		return true;
	}

	@Override
	public boolean canContinueToUse() {
		return target != null && target.isAlive() && timer < 300 && !mob.isStalkerAngry() && mob.getTarget() == null;
	}

	@Override
	public void start() {
		timer = 0;
	}

	@Override
	public void stop() {
		target = null;
		mob.getNavigation().stop();
	}

	@Override
	public void tick() {
		timer++;
		mob.getLookControl().setLookAt(target, 30.0f, 30.0f);
		if (mob.distanceToSqr(target) > 4.0) {
			if (timer % 10 == 0 || mob.getNavigation().isDone()) mob.getNavigation().moveTo(target, 1.2);
			return;
		}
		give();
		target = null;
	}

	private int findSlot(boolean wantFood) {
		var inv = mob.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.isEmpty()) continue;
			boolean food = s.has(DataComponents.FOOD);
			boolean flower = s.is(net.minecraft.tags.ItemTags.FLOWERS);
			if (wantFood ? (food && mob.cookResult(s).isEmpty()) : (!food && !flower)) return i;
		}
		return -1;
	}

	private void give() {
		var inv = mob.getInventory();
		int roll = mode == 1 ? 100 : mob.getRandom().nextInt(100);
		ItemStack gift = ItemStack.EMPTY;
		if (roll >= 45) { // food, or loot from his fights
			int slot = findSlot(mode == 1 || roll < 75);
			if (slot < 0 && mode != 1) slot = findSlot(roll >= 75);
			if (slot >= 0) gift = inv.removeItem(slot, 1);
		}
		if (gift.isEmpty()) { // a flower: one from his pockets, or one he picked on the way
			for (int i = 0; i < inv.getContainerSize() && gift.isEmpty(); i++) {
				if (inv.getItem(i).is(net.minecraft.tags.ItemTags.FLOWERS)) gift = inv.removeItem(i, 1);
			}
			if (gift.isEmpty()) gift = new ItemStack(FLOWERS[mob.getRandom().nextInt(FLOWERS.length)]);
		}
		String name = gift.getHoverName().getString();
		ItemStack left = gift.copy();
		if (!target.getInventory().add(left)) target.drop(left, false);
		mob.swing(InteractionHand.MAIN_HAND);
		mob.hearts(3);
		mob.level().playSound(null, target.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.NEUTRAL, 0.5f, 1.3f);
		String intro = mode == 1 ? " noticed you looked worn out and brought you " : mode == 2 ? " stood watch all night. Good morning: " : " left you a gift: ";
		target.displayClientMessage(Component.literal(mob.getName().getString() + intro + name + " \u2665")
				.withStyle(ChatFormatting.LIGHT_PURPLE), true);
	}
}
