package com.hearthfolk.raid;

import com.hearthfolk.HearthfolkMod;
import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Job;
import com.hearthfolk.entity.MarauderEntity;
import com.hearthfolk.registry.ModEntities;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.List;

/** Every so often at dusk, marauders march on a village that has enough residents. */
public final class RaidManager {
	public static final GameRules.Key<GameRules.BooleanValue> RAIDS_RULE =
			GameRuleRegistry.register("hearthfolkRaids", GameRules.Category.MOBS, GameRuleFactory.createBooleanRule(true));
	private static final TagKey<Structure> OUTPOSTS =
			TagKey.create(Registries.STRUCTURE, HearthfolkMod.id("marauder_outpost"));

	private static final TagKey<Structure> HAMLETS =
			TagKey.create(Registries.STRUCTURE, HearthfolkMod.id("hamlet"));

	private static long lastDay = -1;

	public static void init() {
		ServerLifecycleEvents.SERVER_STARTING.register(server -> lastDay = -1);
		ServerTickEvents.END_WORLD_TICK.register(RaidManager::tick);
	}

	private static void tick(ServerLevel level) {
		if (level.dimension() != Level.OVERWORLD || level.getGameTime() % 20 != 0) return;
		long dayTime = level.getDayTime();
		long day = dayTime / 24000L;
		if (dayTime % 24000L < 13000L || day == lastDay) return;
		lastDay = day;
		if (day < 2 || level.getDifficulty() == Difficulty.PEACEFUL) return;
		if (!level.getGameRules().getBoolean(RAIDS_RULE)) return;
		if (level.random.nextInt(100) >= 30) return;
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator()) continue;
			if (tryRaid(level, player)) return; // at most one raid a night
		}
	}

	private static boolean tryRaid(ServerLevel level, ServerPlayer player) {
		List<HearthmanEntity> folk = level.getEntitiesOfClass(HearthmanEntity.class, player.getBoundingBox().inflate(80.0, 40.0, 80.0),
				h -> h.getJob() != Job.STALKER && !h.isCaptive());
		if (folk.size() < 4) return false;
		double cx = 0, cz = 0;
		for (HearthmanEntity h : folk) {
			cx += h.getX();
			cz += h.getZ();
		}
		cx /= folk.size();
		cz /= folk.size();
		int cy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) cx, (int) cz);
		BlockPos village = new BlockPos((int) cx, cy, (int) cz);

		BlockPos found = level.findNearestMapStructure(OUTPOSTS, village, 64, false);
		// each hamlet has its own camp built in beside it: use that one if it is closer
		BlockPos hamlet = level.findNearestMapStructure(HAMLETS, village, 12, false);
		if (hamlet != null) {
			BlockPos own = new BlockPos(hamlet.getX() + com.hearthfolk.world.HamletStructure.OUTPOST_DX, 0,
					hamlet.getZ() + com.hearthfolk.world.HamletStructure.OUTPOST_DZ);
			if (found == null || own.distSqr(new BlockPos(village.getX(), 0, village.getZ()))
					< found.distSqr(new BlockPos(village.getX(), 0, village.getZ()))) {
				found = own;
			}
		}
		BlockPos cage = null;
		if (found != null) {
			int x = (found.getX() >> 4 << 4) + 8;
			int z = (found.getZ() >> 4 << 4) + 8;
			cage = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
		}

		int count = Mth.clamp(3 + folk.size() / 3, 3, 10);
		for (int attempt = 0; attempt < 10; attempt++) {
			double angle = level.random.nextDouble() * Math.PI * 2;
			int sx = (int) (cx + Math.cos(angle) * 42);
			int sz = (int) (cz + Math.sin(angle) * 42);
			if (!level.hasChunk(sx >> 4, sz >> 4)) continue;
			int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sx, sz);
			if (!level.getFluidState(new BlockPos(sx, sy - 1, sz)).isEmpty()) continue;
			for (int i = 0; i < count; i++) {
				MarauderEntity m = ModEntities.MARAUDER.create(level);
				if (m == null) continue;
				int x = sx + level.random.nextInt(7) - 3;
				int z = sz + level.random.nextInt(7) - 3;
				int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				m.moveTo(x + 0.5, y, z + 0.5, level.random.nextFloat() * 360f, 0f);
				m.finalizeSpawn(level, level.getCurrentDifficultyAt(m.blockPosition()), MobSpawnType.EVENT, null);
				m.joinRaid(village, cage);
				level.addFreshEntity(m);
			}
			level.playSound(null, village, SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 4.0f, 0.7f);
			level.playSound(null, village, SoundEvents.PILLAGER_CELEBRATE, SoundSource.HOSTILE, 4.0f, 1.0f);
			Component msg = Component.literal("Marauders are marching on the village! Defend it before they take everyone.")
					.withStyle(ChatFormatting.DARK_RED);
			for (ServerPlayer p : level.players()) {
				if (p.distanceToSqr(village.getX(), p.getY(), village.getZ()) < 160.0 * 160.0) p.sendSystemMessage(msg);
			}
			HearthfolkMod.LOGGER.info("A marauder raid of {} approaches {}", count, village);
			return true;
		}
		return false;
	}

	private RaidManager() {}
}
