package com.hearthfolk.registry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/** White maple leaves that let a few snowflakes drift down. */
public class FrostLeavesBlock extends LeavesBlock {
	public FrostLeavesBlock(Properties properties) {
		super(properties);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		super.animateTick(state, level, pos, random);
		if (random.nextInt(14) != 0) return;
		BlockPos below = pos.below();
		if (level.getBlockState(below).isFaceSturdy(level, below, net.minecraft.core.Direction.UP)) return;
		level.addParticle(ParticleTypes.SNOWFLAKE,
				pos.getX() + random.nextDouble(), pos.getY() - 0.05, pos.getZ() + random.nextDouble(),
				0.0, -0.02, 0.0);
	}
}
