package com.hearthfolk.entity.goal;

import com.hearthfolk.entity.HearthmanEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

/** He won't attack creepers (they explode) but he does step between one and his player, hissing a warning. */
public class StalkerCreeperGuardGoal extends Goal {
	private final HearthmanEntity mob;
	private Player owner;
	private Creeper creeper;
	private int repath;
	private int warnCooldown;

	public StalkerCreeperGuardGoal(HearthmanEntity mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (!mob.isStalker() || mob.isStalkerAngry() || mob.isSleeping()) return false;
		if (warnCooldown > 0) warnCooldown--;
		if (mob.tickCount % 5 != 0) return false;
		owner = mob.stalkerPlayer();
		if (owner == null || owner.isSpectator()) return false;
		List<Creeper> list = mob.level().getEntitiesOfClass(Creeper.class, owner.getBoundingBox().inflate(9.0), Creeper::isAlive);
		creeper = list.stream().min(Comparator.comparingDouble(owner::distanceToSqr)).orElse(null);
		return creeper != null;
	}

	@Override
	public boolean canContinueToUse() {
		return creeper != null && creeper.isAlive() && owner != null && owner.isAlive()
				&& owner.distanceToSqr(creeper) < 14.0 * 14.0 && !mob.isStalkerAngry();
	}

	@Override
	public void start() {
		repath = 0;
		if (warnCooldown <= 0) {
			warnCooldown = 400;
			mob.playSound(SoundEvents.CAT_HISS, 0.7f, 0.8f);
			owner.displayClientMessage(Component.literal(mob.getName().getString() + " steps between you and a creeper!")
					.withStyle(ChatFormatting.YELLOW), true);
		}
	}

	@Override
	public void stop() {
		mob.getNavigation().stop();
		creeper = null;
		owner = null;
	}

	@Override
	public void tick() {
		mob.getLookControl().setLookAt(creeper, 30.0f, 30.0f);
		if (--repath > 0) return;
		repath = 5;
		Vec3 dir = creeper.position().subtract(owner.position());
		dir = new Vec3(dir.x, 0.0, dir.z);
		if (dir.lengthSqr() < 1.0E-4) return;
		Vec3 spot = owner.position().add(dir.normalize().scale(2.0));
		mob.getNavigation().moveTo(spot.x, spot.y, spot.z, 1.5);
	}
}
