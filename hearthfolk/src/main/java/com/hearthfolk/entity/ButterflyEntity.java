package com.hearthfolk.entity;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.level.Level;

/**
 * A little butterfly. It borrows the bat's fluttering flight and model (drawn small and coloured by the client),
 * but never roosts, makes no sound and goes to bed when the sun goes down.
 */
public class ButterflyEntity extends Bat {
	public ButterflyEntity(EntityType<? extends Bat> type, Level level) {
		super(type, level);
	}

	@Override
	public boolean isResting() {
		return false;
	}

	@Override
	public void setResting(boolean resting) {
		// butterflies never hang from the ceiling
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return null;
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!level().isClientSide && (!level().isDay() || level().isThundering()) && random.nextInt(300) == 0) {
			discard();
		}
	}
}
