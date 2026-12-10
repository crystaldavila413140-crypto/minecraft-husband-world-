package com.hearthfolk.registry;

import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Job;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Spawn egg that always makes a Stalker. */
public class StalkerSpawnItem extends Item {
	public StalkerSpawnItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		if (!(ctx.getLevel() instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
		BlockPos pos = ctx.getClickedPos().relative(ctx.getClickedFace());
		HearthmanEntity e = ModEntities.HEARTHMAN.create(sl);
		if (e == null) return InteractionResult.FAIL;
		e.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, sl.random.nextFloat() * 360f, 0f);
		e.finalizeSpawn(sl, sl.getCurrentDifficultyAt(pos), MobSpawnType.SPAWN_EGG, null);
		e.assignJob(Job.STALKER, pos, false);
		e.setPersistenceRequired();
		sl.addFreshEntity(e);
		if (ctx.getPlayer() == null || !ctx.getPlayer().getAbilities().instabuild) ctx.getItemInHand().shrink(1);
		return InteractionResult.CONSUME;
	}
}
