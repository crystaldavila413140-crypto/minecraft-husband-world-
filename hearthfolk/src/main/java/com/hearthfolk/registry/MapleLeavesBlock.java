package com.hearthfolk.registry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Maple leaves that let a few pink petals drift down. */
public class MapleLeavesBlock extends LeavesBlock {
	public MapleLeavesBlock(Properties properties) {
		super(properties);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		super.animateTick(state, level, pos, random);
		if (random.nextInt(12) != 0) return;
		BlockPos below = pos.below();
		if (level.getBlockState(below).isFaceSturdy(level, below, net.minecraft.core.Direction.UP)) return;
		level.addParticle(ParticleTypes.CHERRY_LEAVES,
				pos.getX() + random.nextDouble(), pos.getY() - 0.05, pos.getZ() + random.nextDouble(),
				0.0, 0.0, 0.0);
	}
}
