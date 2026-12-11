package com.hearthfolk.registry;

import com.hearthfolk.entity.HearthmanEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * A baby's crib. Right-click it while carrying one of your babies (or with one of your little ones nearby) to tuck
 * them in: they stay by the crib instead of following you. Right-click the crib again to let them out.
 */
public class CribBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<CribBlock> CODEC = simpleCodec(CribBlock::new);
	private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 14.0, 16.0);
	private static final VoxelShape FLOOR = Block.box(0.0, 0.0, 0.0, 16.0, 6.0, 16.0);

	public CribBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return FLOOR;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide) return InteractionResult.SUCCESS;
		List<HearthmanEntity> mine = new ArrayList<>();
		for (HearthmanEntity e : level.getEntitiesOfClass(HearthmanEntity.class, new AABB(pos).inflate(8.0), e -> e.isAlive() && e.isChildOf(player))) {
			mine.add(e);
		}
		// anyone already in this crib? let them out
		boolean released = false;
		for (HearthmanEntity e : mine) {
			if (pos.equals(e.getCrib())) {
				e.releaseCrib();
				released = true;
				player.displayClientMessage(Component.literal(e.getName().getString() + " is up and will follow you again.")
						.withStyle(ChatFormatting.LIGHT_PURPLE), true);
			}
		}
		if (released) return InteractionResult.CONSUME;
		// a baby in your arms?
		for (Entity passenger : new ArrayList<>(player.getPassengers())) {
			if (passenger instanceof HearthmanEntity h && h.isChildOf(player)) {
				h.tuckIn(pos);
				player.displayClientMessage(Component.literal(h.getName().getString() + " is tucked into the crib. Right-click it again to pick "
						+ "them up.").withStyle(ChatFormatting.LIGHT_PURPLE), true);
				return InteractionResult.CONSUME;
			}
		}
		// otherwise the nearest of your little ones
		HearthmanEntity best = null;
		double bd = Double.MAX_VALUE;
		for (HearthmanEntity e : mine) {
			if (e.getCrib() != null) continue;
			double d = e.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
			if (d < bd) {
				bd = d;
				best = e;
			}
		}
		if (best != null) {
			best.tuckIn(pos);
			player.displayClientMessage(Component.literal(best.getName().getString() + " is settled by the crib and will stay here. "
					+ "Remember to feed them!").withStyle(ChatFormatting.LIGHT_PURPLE), true);
		} else {
			player.displayClientMessage(Component.literal("Carry a baby (sneak-click one) or bring your little ones close, then right-click the crib.")
					.withStyle(ChatFormatting.GRAY), true);
		}
		return InteractionResult.CONSUME;
	}
}
