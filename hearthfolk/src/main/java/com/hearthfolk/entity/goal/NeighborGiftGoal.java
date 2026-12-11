package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

/**
 * Now and then (during the day, when there is nothing urgent) a Hearthman walks over to a neighbour of the
 * other gender and hands over a small gift: a bit of food he has on him, or a wildflower.
 */
public class NeighborGiftGoal extends Goal {
	private static final Item[] FLOWERS = {Items.POPPY, Items.DANDELION, Items.CORNFLOWER, Items.AZURE_BLUET,
			Items.OXEYE_DAISY, Items.ALLIUM, Items.LILY_OF_THE_VALLEY};

	private final HearthmanEntity mob;
	private HearthmanEntity friend;
	private int cooldown;
	private int timer;

	public NeighborGiftGoal(HearthmanEntity mob) {
		this.mob = mob;
		this.cooldown = 600 + mob.getRandom().nextInt(1200);
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (!mob.canMingle()) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 400 + mob.getRandom().nextInt(800);
		if (mob.getRandom().nextInt(3) == 0) return false;
		List<HearthmanEntity> near = mob.level().getEntitiesOfClass(HearthmanEntity.class,
				mob.getBoundingBox().inflate(20.0, 4.0, 20.0),
				e -> e != mob && e.isAlive() && !e.isKid() && !e.isSleeping() && e.isFemale() != mob.isFemale()
						&& mob.getFeeling(e.getUUID()) > -4);
		friend = near.stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
		return friend != null;
	}

	@Override
	public boolean canContinueToUse() {
		return friend != null && friend.isAlive() && timer < 400 && mob.canMingle();
	}

	@Override
	public void start() {
		timer = 0;
		prepared = chooseGift();
		mob.holdItem(prepared.copy());
		mob.getNavigation().moveTo(friend, 1.0);
	}

	@Override
	public void stop() {
		if (!prepared.isEmpty()) {
			ItemStack rest = mob.getInventory().addItem(prepared);
			if (!rest.isEmpty()) mob.spawnAtLocation(rest);
			prepared = ItemStack.EMPTY;
		}
		mob.restoreGear();
		friend = null;
		mob.getNavigation().stop();
		cooldown = 1200 + mob.getRandom().nextInt(1800);
	}

	@Override
	public void tick() {
		timer++;
		mob.getLookControl().setLookAt(friend, 30.0f, 30.0f);
		if (mob.distanceToSqr(friend) < 6.25) {
			giveGift();
			friend = null;
			return;
		}
		if (timer % 20 == 0 || mob.getNavigation().isDone()) {
			mob.getNavigation().moveTo(friend, 1.0);
		}
	}

	private ItemStack prepared = ItemStack.EMPTY;

	private ItemStack chooseGift() {
		ItemStack gift = ItemStack.EMPTY;
		var inv = mob.getInventory();
		boolean careful = mob.getRandom().nextInt(10) < 7; // 3 in 10 gifts are picked without thinking
		int pick = -1;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.isEmpty() || !s.has(DataComponents.FOOD)) continue;
			if (careful && friend.dislikesItem(s)) continue;
			if (pick < 0 || friend.likesItem(s)) pick = i;
			if (friend.likesItem(s)) break;
		}
		if (pick >= 0) gift = inv.removeItem(pick, 1);
		if (gift.isEmpty()) {
			gift = new ItemStack(FLOWERS[mob.getRandom().nextInt(FLOWERS.length)]);
		}
		return gift;
	}

	private void giveGift() {
		ItemStack gift = prepared.isEmpty() ? chooseGift() : prepared;
		prepared = ItemStack.EMPTY;
		String giver = mob.getName().getString();
		String taker = friend.getName().getString();
		String item = gift.getHoverName().getString();
		Component msg;
		mob.swing(InteractionHand.MAIN_HAND);
		friend.getLookControl().setLookAt(mob, 30.0f, 30.0f);
		if (friend.dislikesItem(gift)) {
			// not wanted: it lands on the ground and the feelings turn sour
			friend.spawnAtLocation(gift);
			friend.addFeeling(mob.getUUID(), -3);
			mob.addFeeling(friend.getUUID(), -1);
			mob.sparks(ParticleTypes.ANGRY_VILLAGER, 3);
			friend.sparks(ParticleTypes.ANGRY_VILLAGER, 4);
			mob.level().playSound(null, friend.blockPosition(), SoundEvents.PLAYER_BREATH, SoundSource.NEUTRAL, 0.6f, 0.8f);
			msg = Component.literal(giver + " offered " + taker + " " + item + ", but " + taker + " didn't want it. \u2717")
					.withStyle(ChatFormatting.RED);
		} else {
			boolean loved = friend.likesItem(gift);
			ItemStack rest = friend.getInventory().addItem(gift.copy());
			if (!rest.isEmpty()) friend.spawnAtLocation(rest);
			friend.showHeld(gift.copy(), 50);
			int plus = loved ? 3 : 1;
			friend.addFeeling(mob.getUUID(), plus);
			mob.addFeeling(friend.getUUID(), plus);
			mob.hearts(loved ? 6 : 3);
			friend.hearts(loved ? 6 : 3);
			mob.level().playSound(null, friend.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.NEUTRAL, 0.5f, 1.4f);
			msg = Component.literal(giver + " gave " + taker + " a gift: " + item + (loved ? " \u2665\u2665" : " \u2665"))
					.withStyle(ChatFormatting.LIGHT_PURPLE);
		}
		for (Player p : mob.level().getEntitiesOfClass(Player.class, mob.getBoundingBox().inflate(16.0))) {
			p.displayClientMessage(msg, true);
		}
	}
}
