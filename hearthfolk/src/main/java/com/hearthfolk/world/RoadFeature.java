package com.hearthfolk.world;

import com.hearthfolk.HearthfolkMod;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stone roads between neighbouring villages. Every chunk works out, from the world seed alone, where the villages are and which
 * pairs are joined, then draws only its own piece of each road, so the road is the same whichever chunk is generated first.
 */
public class RoadFeature extends Feature<NoneFeatureConfiguration> {
	public static final Feature<NoneFeatureConfiguration> ROAD = Registry.register(BuiltInRegistries.FEATURE, HearthfolkMod.id("road"),
			new RoadFeature(NoneFeatureConfiguration.CODEC));

	private static final RandomSpreadStructurePlacement SPREAD = new RandomSpreadStructurePlacement(20, 9, RandomSpreadType.LINEAR, 1829374651);
	private static final TagKey<Biome> HAS_HAMLET = TagKey.create(Registries.BIOME, HearthfolkMod.id("has_hamlet"));
	private static final int LINK_RANGE = 420;

	/** Per world seed: region cell -> {ox, oz} of the village there, or an empty array when no village can stand there. */
	private static final Map<Long, Map<Long, int[]>> SITES = new ConcurrentHashMap<>();

	public static void init() {
		BiomeModifications.addFeature(BiomeSelectors.all(), GenerationStep.Decoration.TOP_LAYER_MODIFICATION,
				ResourceKey.create(Registries.PLACED_FEATURE, HearthfolkMod.id("road")));
	}

	public RoadFeature(com.mojang.serialization.Codec<NoneFeatureConfiguration> codec) {
		super(codec);
	}

	private static long ck(int x, int z) {
		return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
	}

	/** The village in region cell (cx, cz), or null. */
	private static int[] site(WorldGenLevel level, long seed, int cx, int cz) {
		Map<Long, int[]> map = SITES.computeIfAbsent(seed, s -> new ConcurrentHashMap<>());
		if (SITES.size() > 6) {
			SITES.keySet().removeIf(k -> k != seed);
		}
		int[] cached = map.get(ck(cx, cz));
		if (cached == null) {
			ChunkPos pc = SPREAD.getPotentialStructureChunk(seed, cx * 20, cz * 20);
			int ox = pc.getMinBlockX();
			int oz = pc.getMinBlockZ();
			var cs = level.getLevel().getChunkSource();
			ChunkGenerator gen = cs.getGenerator();
			RandomState rs = cs.randomState();
			var biome = gen.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(ox + 8), QuartPos.fromBlock(64), QuartPos.fromBlock(oz + 8), rs.sampler());
			cached = biome.is(HAS_HAMLET) ? new int[]{ox, oz} : new int[0];
			map.put(ck(cx, cz), cached);
		}
		return cached.length == 0 ? null : cached;
	}

	private static List<int[]> villagesAround(WorldGenLevel level, long seed, int cellX, int cellZ, int r) {
		List<int[]> out = new ArrayList<>();
		for (int a = -r; a <= r; a++) {
			for (int b = -r; b <= r; b++) {
				int[] s = site(level, seed, cellX + a, cellZ + b);
				if (s != null) out.add(s);
			}
		}
		return out;
	}

	private static double dist(int[] a, int[] b) {
		return Math.hypot(a[0] - b[0], a[1] - b[1]);
	}

	/** Is b one of a's two nearest neighbours (within link range)? */
	private static boolean among2Nearest(WorldGenLevel level, long seed, int[] a, int[] b) {
		int cellX = Math.floorDiv(Math.floorDiv(a[0], 16), 20);
		int cellZ = Math.floorDiv(Math.floorDiv(a[1], 16), 20);
		List<int[]> near = new ArrayList<>();
		for (int[] s : villagesAround(level, seed, cellX, cellZ, 2)) {
			if (s[0] == a[0] && s[1] == a[1]) continue;
			if (dist(a, s) <= LINK_RANGE) near.add(s);
		}
		near.sort(Comparator.comparingDouble(s -> dist(a, s)));
		for (int i = 0; i < Math.min(2, near.size()); i++) {
			if (near.get(i)[0] == b[0] && near.get(i)[1] == b[1]) return true;
		}
		return false;
	}

	private static double[] gate(int[] v, boolean east) {
		return east ? new double[]{v[0] + 118, v[1] + 9} : new double[]{v[0] - 76, v[1] + 13};
	}

	private static boolean inVillage(List<int[]> villages, int x, int z) {
		for (int[] v : villages) {
			if (x >= v[0] - 80 && x <= v[0] + 119 && z >= v[1] - 8 && z <= v[1] + 73) return true;
			if (x >= v[0] + 46 && x <= v[0] + 77 && z >= v[1] - 98 && z <= v[1] - 67) return true;   // the raiders' camp
		}
		return false;
	}

	@Override
	public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
		WorldGenLevel level = ctx.level();
		if (level.getLevel().dimension() != Level.OVERWORLD) return false;
		long seed = level.getSeed();
		int x0 = ctx.origin().getX() & ~15;
		int z0 = ctx.origin().getZ() & ~15;
		int cellX = Math.floorDiv(x0 >> 4, 20);
		int cellZ = Math.floorDiv(z0 >> 4, 20);
		List<int[]> vs = villagesAround(level, seed, cellX, cellZ, 3);
		if (vs.size() < 2) return false;
		boolean placed = false;
		for (int i = 0; i < vs.size(); i++) {
			for (int j = i + 1; j < vs.size(); j++) {
				int[] a = vs.get(i);
				int[] b = vs.get(j);
				if (dist(a, b) > LINK_RANGE) continue;
				boolean aWest = b[0] < a[0];
				double[] pa = gate(a, !aWest);
				double[] pb = gate(b, aWest);
				if (Math.max(pa[0], pb[0]) + 16 < x0 || Math.min(pa[0], pb[0]) - 16 > x0 + 15
						|| Math.max(pa[1], pb[1]) + 16 < z0 || Math.min(pa[1], pb[1]) - 16 > z0 + 15) continue;
				if (!among2Nearest(level, seed, a, b) && !among2Nearest(level, seed, b, a)) continue;
				gateArch(level, pa, aWest ? 1 : -1, x0, z0);
				gateArch(level, pb, aWest ? -1 : 1, x0, z0);
				placed |= road(level, vs, pa, pb, x0, z0, (a[0] * 31 + a[1] * 17 + b[0] * 13 + b[1] * 7));
			}
		}
		return placed;
	}

	private static double[] along(double[] p0, double[] p1, double len, double nx, double nz, double phase, double d) {
		double t = d / len;
		double ramp = Math.min(1.0, Math.min(d, len - d) / 40.0);
		double w = Math.sin(d / 41.0 + phase) * 6.0 * ramp;
		return new double[]{p0[0] + (p1[0] - p0[0]) * t + nx * w, p0[1] + (p1[1] - p0[1]) * t + nz * w};
	}

	/** Called every so often for a player: sets a traveller walking along a nearby road, if there is one. */
	public static void spawnTraveler(net.minecraft.server.level.ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
		if (level.dimension() != Level.OVERWORLD) return;
		var existing = level.getEntitiesOfClass(com.hearthfolk.entity.HearthmanEntity.class, player.getBoundingBox().inflate(160.0),
				e -> e.getJob() == com.hearthfolk.entity.Job.TRAVELER);
		if (existing.size() >= 2) return;
		List<int[]> routes = routesNear(level, player);
		if (routes.isEmpty()) return;
		spawnTravelerOn(level, player, routes);
	}

	/** Road routes (waypoints every 12 blocks) linking the villages around the player. */
	private static List<int[]> routesNear(net.minecraft.server.level.ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
		long seed = level.getSeed();
		int cellX = Math.floorDiv(player.blockPosition().getX() >> 4, 20);
		int cellZ = Math.floorDiv(player.blockPosition().getZ() >> 4, 20);
		List<int[]> vs = villagesAround(level, seed, cellX, cellZ, 2);
		List<int[]> routes = new ArrayList<>();
		for (int i = 0; i < vs.size(); i++) {
			for (int j = i + 1; j < vs.size(); j++) {
				int[] a = vs.get(i);
				int[] b = vs.get(j);
				if (dist(a, b) > LINK_RANGE) continue;
				if (!among2Nearest(level, seed, a, b) && !among2Nearest(level, seed, b, a)) continue;
				boolean aWest = b[0] < a[0];
				double[] pa = gate(a, !aWest);
				double[] pb = gate(b, aWest);
				double dx = pb[0] - pa[0];
				double dz = pb[1] - pa[1];
				double len = Math.hypot(dx, dz);
				if (len < 24) continue;
				double nx = -dz / len;
				double nz = dx / len;
				double phase = ((a[0] * 31 + a[1] * 17 + b[0] * 13 + b[1] * 7) & 255) / 40.0;
				List<Integer> pts = new ArrayList<>();
				for (double d = 0; d < len; d += 12.0) {
					double[] c = along(pa, pb, len, nx, nz, phase, d);
					pts.add((int) Math.round(c[0]));
					pts.add((int) Math.round(c[1]));
				}
				pts.add((int) Math.round(pb[0]));
				pts.add((int) Math.round(pb[1]));
				int[] arr = new int[pts.size()];
				for (int k = 0; k < arr.length; k++) arr[k] = pts.get(k);
				routes.add(arr);
			}
		}
		return routes;
	}

	/** Which style of village stands at this site (the biome at its middle): 0 maple, 1 coast, 2 frost, 3 fairy. */
	private static int styleOf(net.minecraft.server.level.ServerLevel level, int[] v) {
		var gen = level.getChunkSource().getGenerator();
		var biome = gen.getBiomeSource().getNoiseBiome(net.minecraft.core.QuartPos.fromBlock(v[0] + 8), net.minecraft.core.QuartPos.fromBlock(64),
				net.minecraft.core.QuartPos.fromBlock(v[1] + 8), level.getChunkSource().randomState().sampler());
		return biome.is(MapleRegion.FAIRY_GLEN) ? 3 : 0;
	}

	/** Takes up to max mushroom stews out of the fairy village's shed chest (if that part of the world is loaded). */
	private static int takeStew(net.minecraft.server.level.ServerLevel level, int[] v, int max) {
		int x = v[0] + 27;
		int z = v[1] + 26;
		if (!level.hasChunk(x >> 4, z >> 4)) return 0;
		int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
		for (int y = top; y >= top - 8; y--) {
			if (level.getBlockEntity(new BlockPos(x, y, z)) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity ch) {
				int got = 0;
				for (int i = 0; i < ch.getContainerSize() && got < max; i++) {
					var s = ch.getItem(i);
					if (!s.is(net.minecraft.world.item.Items.MUSHROOM_STEW)) continue;
					int take = Math.min(max - got, s.getCount());
					s.shrink(take);
					got += take;
				}
				ch.setChanged();
				return got;
			}
		}
		return 0;
	}

	/**
	 * Fairy caravans: a little group of travellers leaves a Fairy Glen village with soup from its chest,
	 * walks the road to a neighbouring village to trade, and walks home again.
	 */
	public static void spawnFairyCaravan(net.minecraft.server.level.ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
		if (level.dimension() != Level.OVERWORLD) return;
		var existing = level.getEntitiesOfClass(com.hearthfolk.entity.HearthmanEntity.class, player.getBoundingBox().inflate(200.0),
				e -> e.getJob() == com.hearthfolk.entity.Job.TRAVELER && e.getRegion() == 3);
		if (existing.size() >= 3) return;
		long seed = level.getSeed();
		int cellX = Math.floorDiv(player.blockPosition().getX() >> 4, 20);
		int cellZ = Math.floorDiv(player.blockPosition().getZ() >> 4, 20);
		List<int[]> vs = villagesAround(level, seed, cellX, cellZ, 2);
		for (int[] a : vs) {
			if (Math.hypot(a[0] + 60 - player.getX(), a[1] + 20 - player.getZ()) > 150) continue;
			if (styleOf(level, a) != 3) continue;
			List<int[]> others = new ArrayList<>();
			for (int[] b : vs) {
				if (b == a || dist(a, b) > LINK_RANGE || dist(a, b) < 30) continue;
				if (!among2Nearest(level, seed, a, b) && !among2Nearest(level, seed, b, a)) continue;
				others.add(b);
			}
			if (others.isEmpty()) continue;
			int[] b = others.get(level.random.nextInt(others.size()));
			boolean bWest = b[0] < a[0];
			double[] pa = gate(a, !bWest);
			double[] pb = gate(b, bWest);
			double dx = pb[0] - pa[0];
			double dz = pb[1] - pa[1];
			double len = Math.hypot(dx, dz);
			if (len < 24) continue;
			double nx = -dz / len;
			double nz = dx / len;
			double phase = ((a[0] * 31 + a[1] * 17 + b[0] * 13 + b[1] * 7) & 255) / 40.0;
			List<Integer> pts = new ArrayList<>();
			for (double d = 0; d < len; d += 12.0) {
				double[] c = along(pa, pb, len, nx, nz, phase, d);
				pts.add((int) Math.round(c[0]));
				pts.add((int) Math.round(c[1]));
			}
			pts.add((int) Math.round(pb[0]));
			pts.add((int) Math.round(pb[1]));
			int[] route = new int[pts.size()];
			for (int k = 0; k < route.length; k++) route[k] = pts.get(k);
			int stew = takeStew(level, a, 8);
			int members = 2 + level.random.nextInt(2);
			boolean any = false;
			for (int m = 0; m < members; m++) {
				int idx = Math.min(route.length / 2 - 1, 1 + m);
				int x = route[idx * 2] + level.random.nextInt(3) - 1;
				int z = route[idx * 2 + 1] + level.random.nextInt(3) - 1;
				if (!level.hasChunk(x >> 4, z >> 4)) continue;
				int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				BlockPos pos = new BlockPos(x, y, z);
				if (!level.getFluidState(pos).isEmpty() || !level.getBlockState(pos.below()).getFluidState().isEmpty()) continue;
				var e = com.hearthfolk.registry.ModEntities.HEARTHMAN.create(level);
				if (e == null) continue;
				e.moveTo(x + 0.5, y, z + 0.5, level.random.nextFloat() * 360f, 0f);
				e.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), net.minecraft.world.entity.MobSpawnType.EVENT, null);
				e.assignJob(com.hearthfolk.entity.Job.TRAVELER, pos, level.random.nextBoolean());
				e.setRegion(3);
				e.setRoute(route, Math.min(route.length / 2 - 1, 2 + m), 1);
				int mine = stew / members + (m == 0 ? stew % members : 0);
				if (mine > 0) e.getInventory().addItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.MUSHROOM_STEW, mine));
				level.addFreshEntity(e);
				any = true;
			}
			if (any) return;
		}
	}

	/** Bramble Bandits lie in wait beside the roads: one or two of them, never more than three near the player. */
	public static void spawnBandits(net.minecraft.server.level.ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
		if (level.dimension() != Level.OVERWORLD) return;
		var existing = level.getEntitiesOfClass(com.hearthfolk.entity.BanditEntity.class, player.getBoundingBox().inflate(160.0));
		if (existing.size() >= 3) return;
		List<int[]> routes = routesNear(level, player);
		if (routes.isEmpty()) return;
		int[] route = routes.get(level.random.nextInt(routes.size()));
		List<Integer> near = new ArrayList<>();
		for (int k = 0; k < route.length / 2; k++) {
			double d = Math.hypot(route[k * 2] - player.getX(), route[k * 2 + 1] - player.getZ());
			if (d >= 50 && d <= 100 && level.hasChunk(route[k * 2] >> 4, route[k * 2 + 1] >> 4)) near.add(k);
		}
		if (near.isEmpty()) return;
		int k = near.get(level.random.nextInt(near.size()));
		int count = 1 + level.random.nextInt(2);
		for (int n = 0; n < count; n++) {
			int x = route[k * 2] + level.random.nextInt(7) - 3;
			int z = route[k * 2 + 1] + level.random.nextInt(7) - 3;
			if (!level.hasChunk(x >> 4, z >> 4)) continue;
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			BlockPos pos = new BlockPos(x, y, z);
			if (!level.getBlockState(pos.below()).getFluidState().isEmpty() || !level.getFluidState(pos).isEmpty()) continue;
			var b = com.hearthfolk.registry.ModEntities.BANDIT.create(level);
			if (b == null) continue;
			b.moveTo(x + 0.5, y, z + 0.5, level.random.nextFloat() * 360f, 0f);
			b.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), net.minecraft.world.entity.MobSpawnType.EVENT, null);
			level.addFreshEntity(b);
		}
	}

	private static void spawnTravelerOn(net.minecraft.server.level.ServerLevel level, net.minecraft.server.level.ServerPlayer player, List<int[]> routes) {
		int[] route = routes.get(level.random.nextInt(routes.size()));
		List<Integer> near = new ArrayList<>();
		for (int k = 0; k < route.length / 2; k++) {
			double d = Math.hypot(route[k * 2] - player.getX(), route[k * 2 + 1] - player.getZ());
			if (d >= 40 && d <= 90 && level.hasChunk(route[k * 2] >> 4, route[k * 2 + 1] >> 4)) near.add(k);
		}
		if (near.isEmpty()) return;
		int k = near.get(level.random.nextInt(near.size()));
		int x = route[k * 2];
		int z = route[k * 2 + 1];
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		BlockPos pos = new BlockPos(x, y, z);
		if (!level.getBlockState(pos.below()).getFluidState().isEmpty() || !level.getFluidState(pos).isEmpty()) return;
		var e = com.hearthfolk.registry.ModEntities.HEARTHMAN.create(level);
		if (e == null) return;
		e.moveTo(x + 0.5, y, z + 0.5, level.random.nextFloat() * 360f, 0f);
		e.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), net.minecraft.world.entity.MobSpawnType.EVENT, null);
		e.assignJob(com.hearthfolk.entity.Job.TRAVELER, pos, level.random.nextBoolean());
		e.setRoute(route, k, level.random.nextBoolean() ? 1 : -1);
		level.addFreshEntity(e);
	}

	private boolean road(WorldGenLevel level, List<int[]> villages, double[] p0, double[] p1, int x0, int z0, int salt) {
		double dx = p1[0] - p0[0];
		double dz = p1[1] - p0[1];
		double len = Math.hypot(dx, dz);
		if (len < 4) return false;
		double nx = -dz / len;
		double nz = dx / len;
		double phase = (salt & 255) / 40.0;
		boolean any = false;
		int count = 0;
		for (double d = 0; d <= len; d += 0.5, count++) {
			double[] c = along(p0, p1, len, nx, nz, phase, d);
			double[] c2 = along(p0, p1, len, nx, nz, phase, Math.min(len, d + 1.0));
			double tx = c2[0] - c[0];
			double tz = c2[1] - c[1];
			double tl = Math.hypot(tx, tz);
			if (tl < 1.0e-6) continue;
			double px = -tz / tl;
			double pz = tx / tl;
			if (c[0] < x0 - 4 || c[0] > x0 + 20 || c[1] < z0 - 4 || c[1] > z0 + 20) continue;
			for (int o = -2; o <= 2; o++) {
				int bx = (int) Math.floor(c[0] + px * o + 0.5);
				int bz = (int) Math.floor(c[1] + pz * o + 0.5);
				if (bx < x0 || bx > x0 + 15 || bz < z0 || bz > z0 + 15) continue;
				if (inVillage(villages, bx, bz)) continue;
				any |= column(level, bx, bz, o, count);
			}
		}
		return any;
	}

	private boolean column(WorldGenLevel level, int bx, int bz, int o, int count) {
		int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, bx, bz) - 1;
		int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, bx, bz) - 1;
		boolean water = top > floor;
		int hash = Math.floorMod(bx * 73856093 ^ bz * 19349663, 100);
		BlockPos deck = new BlockPos(bx, top, bz);
		if (Math.abs(o) == 2) {
			if (water) {
				// bridge rails: stone posts with a lantern now and then
				for (int y = 1; y <= 3; y++) clear(level, bx, top + y, bz);
				if (Math.floorMod(bx + bz, 2) == 0) level.setBlock(deck.above(), Blocks.COBBLESTONE_WALL.defaultBlockState(), 2);
				if (count % 60 == 0) level.setBlock(deck.above(2), Blocks.LANTERN.defaultBlockState(), 2);
				return true;
			}
			if (hash < 55) {
				// ragged shoulder on land
				for (int y = 1; y <= 3; y++) clear(level, bx, top + y, bz);
				if (level.getBlockState(deck).is(Blocks.GRASS_BLOCK) || level.getBlockState(deck).is(Blocks.DIRT) || level.getBlockState(deck).is(Blocks.SAND)) {
					level.setBlock(deck, hash < 28 ? Blocks.GRAVEL.defaultBlockState() : Blocks.DIRT_PATH.defaultBlockState(), 2);
				}
				if (count % 100 == 0) {
					level.setBlock(deck.above(), Blocks.OAK_FENCE.defaultBlockState(), 2);
					level.setBlock(deck.above(2), Blocks.LANTERN.defaultBlockState(), 2);
				}
			}
			return true;
		}
		for (int y = 1; y <= 4; y++) clear(level, bx, top + y, bz);
		BlockState surface;
		if (water) {
			surface = Blocks.STONE_BRICKS.defaultBlockState();
			// pillars down to the sea floor every few blocks
			if (Math.floorMod(bx + bz, 6) == 0 && Math.abs(o) == 1) {
				for (int y = top - 1; y > floor && y > top - 40; y--) level.setBlock(new BlockPos(bx, y, bz), Blocks.STONE_BRICKS.defaultBlockState(), 2);
			}
		} else {
			surface = hash < 50 ? Blocks.COBBLESTONE.defaultBlockState()
					: hash < 75 ? Blocks.GRAVEL.defaultBlockState()
					: hash < 90 ? Blocks.STONE_BRICKS.defaultBlockState()
					: Blocks.MOSSY_COBBLESTONE.defaultBlockState();
			// keep a solid footing under the road
			BlockPos below = deck.below();
			if (level.getBlockState(below).isAir()) level.setBlock(below, Blocks.COBBLESTONE.defaultBlockState(), 2);
		}
		level.setBlock(deck, surface, 2);
		return true;
	}

	/** A little stone archway with hanging lanterns where a road meets a village. dir = +1 if the village lies to the east of the gate. */
	private static void gateArch(WorldGenLevel level, double[] g, int dir, int x0, int z0) {
		int gx = (int) g[0] + dir * 2;
		int gz = (int) g[1];
		for (int dz = -3; dz <= 3; dz++) {
			int bx = gx;
			int bz = gz + dz;
			if (bx < x0 || bx > x0 + 15 || bz < z0 || bz > z0 + 15) continue;
			int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, gx, gz) - 1;
			boolean post = Math.abs(dz) == 3;
			for (int y = 1; y <= 4; y++) {
				if (post) {
					level.setBlock(new BlockPos(bx, top + y, bz), y == 4 ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICK_WALL.defaultBlockState(), 2);
				} else if (y == 4) {
					level.setBlock(new BlockPos(bx, top + y, bz), Blocks.STONE_BRICK_SLAB.defaultBlockState(), 2);
				} else if (y <= 3 && Math.abs(dz) <= 2 && level.getBlockState(new BlockPos(bx, top + y, bz)).getFluidState().isEmpty()) {
					clear(level, bx, top + y, bz);
				}
			}
			if (Math.abs(dz) == 2) {
				level.setBlock(new BlockPos(bx, top + 3, bz), Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true), 2);
			}
			if (post) level.setBlock(new BlockPos(bx, top, bz), Blocks.STONE_BRICKS.defaultBlockState(), 2);
		}
	}

	private static void clear(WorldGenLevel level, int x, int y, int z) {
		BlockPos p = new BlockPos(x, y, z);
		BlockState s = level.getBlockState(p);
		if (!s.isAir() && s.getFluidState().isEmpty()) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
	}
}
