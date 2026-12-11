package com.hearthfolk.entity;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** When a Marauder would finish off a player, they are dragged to the outpost cage instead of dying. */
public final class Kidnap {
	private static final Map<UUID, Long> LAST = new HashMap<>();

	/** Fabric ALLOW_DEATH hook: return false to cancel the death. */
	public static boolean allowDeath(LivingEntity entity, DamageSource source, float amount) {
		if (!(entity instanceof ServerPlayer p) || !(p.level() instanceof ServerLevel level)) return true;
		MarauderEntity captor = source.getEntity() instanceof MarauderEntity m ? m : null;
		if (captor == null) {
			for (MarauderEntity m : level.getEntitiesOfClass(MarauderEntity.class, p.getBoundingBox().inflate(12.0))) {
				if (!m.isKidMarauder() && m.getTarget() == p) {
					captor = m;
					break;
				}
			}
		}
		if (captor == null || captor.isKidMarauder()) return true;
		BlockPos cage = captor.getOutpost();
		if (cage == null) return true;
		long now = level.getGameTime();
		Long last = LAST.get(p.getUUID());
		if (last != null && now - last < 6000L) return true;   // already dragged off once recently: this time it's for real
		LAST.put(p.getUUID(), now);

		// they take some of the gold
		int stolen = 0;
		for (ItemStack s : p.getInventory().items) {
			if (s.is(Items.GOLD_INGOT) || s.is(Items.GOLD_NUGGET) || s.is(Items.EMERALD) || s.is(Items.DIAMOND)) {
				int take = s.getCount() / 2;
				s.shrink(take);
				stolen += take;
			}
		}
		captor.bark(p, "Throw this one in the cage!");
		long until = now + 2400L;
		for (MarauderEntity m : level.getEntitiesOfClass(MarauderEntity.class, new net.minecraft.world.phys.AABB(cage).inflate(40.0))) {
			if (!m.isKidMarauder()) m.grantTruce(p.getUUID(), until);
		}
		captor.grantTruce(p.getUUID(), until);
		p.clearFire();
		p.removeAllEffects();
		p.setHealth(8.0f);
		p.getFoodData().setFoodLevel(Math.max(p.getFoodData().getFoodLevel(), 10));
		p.fallDistance = 0;
		p.teleportTo(level, cage.getX() + 0.5, cage.getY(), cage.getZ() + 0.5, p.getYRot(), 0.0f);
		p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 600, 1));
		p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 600, 0));
		p.sendSystemMessage(Component.literal("You were beaten and dragged to the Marauder cage. Nobody is coming... but the gate is only latched.")
				.withStyle(ChatFormatting.DARK_RED));
		if (stolen > 0) {
			p.sendSystemMessage(Component.literal("They went through your pockets and took some of your gold, emeralds and diamonds.").withStyle(ChatFormatting.GRAY));
		}
		p.sendSystemMessage(Component.literal("The guards will leave you be for about two minutes. Slip away quietly.").withStyle(ChatFormatting.GRAY));
		return false;
	}

	private Kidnap() {}
}
