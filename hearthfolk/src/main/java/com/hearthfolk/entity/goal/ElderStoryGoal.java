package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

/** Elders wander over to a child and tell a story or share a bit of wisdom. */
public class ElderStoryGoal extends Goal {
	private static final String[] WISDOM = {
			"\"A hurt Hearthman heals by eating, so keep the larder full.\"",
			"\"The knight keeps watch all night, so sleep easy.\"",
			"\"Gifts they love are worth three they merely like.\"",
			"\"Never offer a farmer meat, or a woodcutter flowers!\"",
			"\"A Hearthman with friends is a happy Hearthman.\"",
			"\"Wedding rings are for the young. I prefer a good pie.\"",
			"\"Maple wood is warm in winter and the leaves are white as snow.\"",
			"\"In my day we walked to the shrine and back, uphill both ways.\""};

	private final HearthmanEntity mob;
	private HearthmanEntity kid;
	private int cooldown;
	private int timer;
	private int talk;

	public ElderStoryGoal(HearthmanEntity mob) {
		this.mob = mob;
		this.cooldown = 600 + mob.getRandom().nextInt(1200);
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (!mob.isElder() || mob.isSleeping() || !mob.isWorkTime()) return false;
		if (cooldown > 0) {
			cooldown--;
			return false;
		}
		cooldown = 500 + mob.getRandom().nextInt(900);
		List<HearthmanEntity> kids = mob.level().getEntitiesOfClass(HearthmanEntity.class,
				mob.getBoundingBox().inflate(20.0, 4.0, 20.0), e -> e.isKid() && e.isAlive() && !e.isSleeping());
		kid = kids.stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
		return kid != null;
	}

	@Override
	public boolean canContinueToUse() {
		return kid != null && kid.isAlive() && timer < 500 && mob.isWorkTime();
	}

	@Override
	public void start() {
		timer = 0;
		talk = 0;
		mob.getNavigation().moveTo(kid, 0.9);
	}

	@Override
	public void stop() {
		kid = null;
		mob.getNavigation().stop();
		cooldown = 2400 + mob.getRandom().nextInt(2400);
	}

	@Override
	public void tick() {
		timer++;
		mob.getLookControl().setLookAt(kid, 30.0f, 30.0f);
		if (mob.distanceToSqr(kid) > 6.25) {
			if (timer % 20 == 0 || mob.getNavigation().isDone()) mob.getNavigation().moveTo(kid, 0.9);
			return;
		}
		mob.getNavigation().stop();
		kid.getNavigation().stop();
		kid.getLookControl().setLookAt(mob, 30.0f, 30.0f);
		talk++;
		if (talk % 20 == 0) {
			mob.sparks(ParticleTypes.NOTE, 1);
			kid.sparks(ParticleTypes.HAPPY_VILLAGER, 1);
		}
		if (talk >= 80) {
			mob.addFeeling(kid.getUUID(), 2);
			kid.addFeeling(mob.getUUID(), 2);
			mob.hearts(3);
			kid.hearts(3);
			Component msg = Component.literal(mob.getName().getString() + " is telling " + kid.getName().getString()
					+ " a story.").withStyle(ChatFormatting.YELLOW);
			Component tip = Component.literal(mob.getName().getString() + " says: "
					+ WISDOM[mob.getRandom().nextInt(WISDOM.length)]).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
			for (Player p : mob.level().getEntitiesOfClass(Player.class, mob.getBoundingBox().inflate(16.0))) {
				p.displayClientMessage(msg, true);
				p.sendSystemMessage(tip);
			}
			kid = null;
		}
	}
}
