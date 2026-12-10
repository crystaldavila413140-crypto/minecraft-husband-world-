package com.hearthfolk.world;

import com.hearthfolk.HearthfolkMod;
import com.hearthfolk.entity.MarauderEntity;
import com.hearthfolk.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.HashSet;
import java.util.Set;

/**
 * A Marauder outpost: a palisade camp around a tall watchtower, with tents, a campfire and an iron cage
 * (open to the sky) where kidnapped women are held. The cage stands at local (8,8), which is the middle of
 * the start chunk, so raiders can find it from the structure's chunk alone.
 */
public class OutpostPiece extends ScatteredFeaturePiece {
	public static final int SIZE = 27;
	private static final ResourceKey<LootTable> CACHE_LOOT =
			ResourceKey.create(Registries.LOOT_TABLE, HearthfolkMod.id("chests/marauder_cache"));

	private WorldGenLevel level;
	private BoundingBox clip;
	private RandomSource rand;
	private int ox, oy, oz;

	public OutpostPiece(RandomSource random, int x, int z) {
		super(ModStructures.OUTPOST_PIECE, x, 64, z, SIZE, 24, SIZE, Direction.NORTH);
	}

	public OutpostPiece(CompoundTag tag) {
		super(ModStructures.OUTPOST_PIECE, tag);
	}

	private BlockPos at(int x, int y, int z) {
		return new BlockPos(ox + x, oy + y, oz + z);
	}

	private void set(int x, int y, int z, BlockState s) {
		BlockPos p = at(x, y, z);
		if (clip.isInside(p)) level.setBlock(p, s, 2);
	}

	private void set(int x, int y, int z, Block b) {
		set(x, y, z, b.defaultBlockState());
	}

	private BlockState get(int x, int y, int z) {
		BlockPos p = at(x, y, z);
		return clip.isInside(p) ? level.getBlockState(p) : Blocks.AIR.defaultBlockState();
	}

	private boolean inClip(int x, int z) {
		return clip.isInside(at(x, 0, z));
	}

	private void box(int x0, int y0, int z0, int x1, int y1, int z1, Block b) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++)
			for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++)
				for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) set(x, y, z, b);
	}

	private static BlockState stairs(Block b, Direction d) {
		return b.defaultBlockState().setValue(StairBlock.FACING, d);
	}

	private static BlockState hang() {
		return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
	}

	private static BlockState banner(Direction d) {
		return Blocks.RED_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, d);
	}

	private void chest(int x, int y, int z, Direction facing) {
		set(x, y, z, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing));
		BlockPos p = at(x, y, z);
		if (clip.isInside(p)) RandomizableContainer.setBlockEntityLootTable(level, rand, p, CACHE_LOOT);
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
							RandomSource random, BoundingBox box, ChunkPos chunkPos, BlockPos pos) {
		if (!updateAverageGroundHeight(level, box, 0)) return;
		this.level = level;
		this.clip = box;
		this.rand = random;
		this.ox = boundingBox.minX();
		this.oy = boundingBox.minY();
		this.oz = boundingBox.minZ();

		prepareGround();
		palisade();
		cage();
		tower(16, 3);
		tent(3, 14, 7, Blocks.BLACK_WOOL, Blocks.RED_WOOL);
		tent(18, 14, 7, Blocks.RED_WOOL, Blocks.BLACK_WOOL);
		camp();
		spawnGuards();
	}

	private void prepareGround() {
		for (int x = 0; x < SIZE; x++) {
			for (int z = 0; z < SIZE; z++) {
				if (!inClip(x, z)) continue;
				for (int y = 0; y <= 22; y++) {
					if (!get(x, y, z).isAir()) set(x, y, z, Blocks.AIR);
				}
				set(x, -1, z, switch (rand.nextInt(6)) {
					case 0 -> Blocks.COARSE_DIRT.defaultBlockState();
					case 1 -> Blocks.PODZOL.defaultBlockState();
					default -> Blocks.GRASS_BLOCK.defaultBlockState();
				});
				for (int y = -2; y >= -9; y--) {
					BlockState s = get(x, y, z);
					boolean hollow = s.isAir() || !s.getFluidState().isEmpty() || s.is(BlockTags.LEAVES)
							|| s.is(BlockTags.REPLACEABLE) || s.is(BlockTags.LOGS);
					if (!hollow) break;
					set(x, y, z, Blocks.DIRT);
				}
			}
		}
		// a trampled road from the gate up to the camp
		for (int z = 14; z <= 26; z++) {
			for (int x = 12; x <= 14; x++) set(x, -1, z, rand.nextInt(4) == 0 ? Blocks.COARSE_DIRT : Blocks.DIRT_PATH);
		}
	}

	/** A spiked log wall all the way round, with a gate on the south side. */
	private void palisade() {
		for (int i = 1; i <= SIZE - 2; i++) {
			for (int[] c : new int[][]{{i, 1}, {i, SIZE - 2}, {1, i}, {SIZE - 2, i}}) {
				if (c[1] == SIZE - 2 && c[0] >= 12 && c[0] <= 14) continue; // the gate
				int h = 3 + (rand.nextInt(3) == 0 ? 1 : 0);
				for (int y = 0; y < h; y++) set(c[0], y, c[1], Blocks.DARK_OAK_LOG);
				set(c[0], h, c[1], Blocks.DARK_OAK_FENCE);
			}
		}
		// the gate: skull posts, lanterns and banners
		for (int x : new int[]{11, 15}) {
			for (int y = 0; y <= 4; y++) set(x, y, SIZE - 2, Blocks.DARK_OAK_LOG);
			set(x, 5, SIZE - 2, Blocks.SKELETON_SKULL);
			set(x, 3, SIZE - 3, Blocks.LANTERN);
		}
		for (int x = 11; x <= 15; x++) set(x, 5, SIZE - 3, Blocks.DARK_OAK_SLAB);
		set(10, 2, SIZE - 3, banner(Direction.NORTH));
		set(16, 2, SIZE - 3, banner(Direction.NORTH));
	}

	/** The cage: iron bars, a gate and a bed of straw, open to the sky. */
	private void cage() {
		Set<Long> ring = new HashSet<>();
		for (int i = 6; i <= 10; i++) {
			ring.add(key(i, 6));
			ring.add(key(i, 10));
			ring.add(key(6, i));
			ring.add(key(10, i));
		}
		for (int x = 6; x <= 10; x++) {
			for (int z = 6; z <= 10; z++) {
				set(x, -1, z, Blocks.GRAVEL);
				boolean wall = x == 6 || x == 10 || z == 6 || z == 10;
				if (!wall) continue;
				if (x == 8 && z == 10) continue; // gate
				BlockState bars = Blocks.IRON_BARS.defaultBlockState()
						.setValue(IronBarsBlock.NORTH, ring.contains(key(x, z - 1)))
						.setValue(IronBarsBlock.SOUTH, ring.contains(key(x, z + 1)))
						.setValue(IronBarsBlock.EAST, ring.contains(key(x + 1, z)))
						.setValue(IronBarsBlock.WEST, ring.contains(key(x - 1, z)));
				for (int y = 0; y <= 3; y++) set(x, y, z, bars);
			}
		}
		set(8, 0, 10, Blocks.DARK_OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Direction.SOUTH));
		for (int y = 1; y <= 3; y++) set(8, y, 10, Blocks.IRON_BARS);
		set(7, 0, 7, Blocks.HAY_BLOCK);
		set(9, 0, 7, Blocks.HAY_BLOCK);
		set(7, 0, 9, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 2));
		// a lantern post and a warning by the gate
		set(8, 0, 12, Blocks.DARK_OAK_FENCE);
		set(8, 1, 12, Blocks.DARK_OAK_FENCE);
		set(8, 2, 12, Blocks.LANTERN);
	}

	private static long key(int x, int z) {
		return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
	}

	/** The watchtower: three floors and a lookout roof, dark oak and spruce. */
	private void tower(int fx, int fz) {
		for (int x = 0; x <= 6; x++) {
			for (int z = 0; z <= 6; z++) {
				set(fx + x, -1, fz + z, Blocks.COBBLESTONE);
				boolean edge = x == 0 || x == 6 || z == 0 || z == 6;
				boolean corner = (x == 0 || x == 6) && (z == 0 || z == 6);
				boolean ladderHole = x == 5 && z == 3;
				if (edge) {
					for (int y = 0; y <= 13; y++) {
						set(fx + x, y, fz + z, corner ? Blocks.DARK_OAK_LOG : (y == 0 ? Blocks.COBBLESTONE : Blocks.SPRUCE_PLANKS));
					}
				} else {
					for (int y : new int[]{4, 9}) if (!ladderHole) set(fx + x, y, fz + z, Blocks.SPRUCE_PLANKS);
				}
				// roof platform
				if (!ladderHole) set(fx + x, 14, fz + z, edge ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : Blocks.SPRUCE_PLANKS.defaultBlockState());
				// parapet
				if (edge) {
					set(fx + x, 15, fz + z, corner ? Blocks.DARK_OAK_LOG.defaultBlockState() : Blocks.DARK_OAK_FENCE.defaultBlockState());
				}
			}
		}
		// the upper floor juts out wider: a hanging ring of beams
		for (int x = -1; x <= 7; x++) {
			set(fx + x, 13, fz - 1, Blocks.DARK_OAK_SLAB);
			set(fx + x, 13, fz + 7, Blocks.DARK_OAK_SLAB);
		}
		for (int z = 0; z <= 6; z++) {
			set(fx - 1, 13, fz + z, Blocks.DARK_OAK_SLAB);
			set(fx + 7, 13, fz + z, Blocks.DARK_OAK_SLAB);
		}
		// corner posts above the roof with lanterns, a flagpole in the middle
		for (int[] c : new int[][]{{0, 0}, {6, 0}, {0, 6}, {6, 6}}) {
			set(fx + c[0], 16, fz + c[1], Blocks.DARK_OAK_FENCE);
			set(fx + c[0], 17, fz + c[1], Blocks.LANTERN);
		}
		for (int y = 15; y <= 21; y++) set(fx + 3, y, fz + 3, Blocks.DARK_OAK_FENCE);
		set(fx + 4, 21, fz + 3, Blocks.BLACK_WOOL);
		set(fx + 5, 21, fz + 3, Blocks.RED_WOOL);
		set(fx + 4, 20, fz + 3, Blocks.BLACK_WOOL);
		set(fx + 5, 20, fz + 3, Blocks.RED_WOOL);
		// ladder up the east wall inside, with holes in each floor
		for (int y = 0; y <= 15; y++) set(fx + 5, y, fz + 3, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
		// door on the west side, slits and lanterns
		BlockState door = Blocks.DARK_OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.WEST);
		set(fx, 0, fz + 3, door.setValue(DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER));
		set(fx, 1, fz + 3, door.setValue(DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
		set(fx - 1, 0, fz + 3, stairs(Blocks.SPRUCE_STAIRS, Direction.WEST));
		for (int[] w : new int[][]{{3, 6, 0}, {3, 6, 6}, {6, 6, 3}, {3, 11, 0}, {3, 11, 6}, {6, 11, 3}, {0, 11, 3}, {3, 2, 6}}) {
			set(fx + w[0], w[1], fz + w[2], Blocks.IRON_BARS);
		}
		set(fx + 3, 3, fz + 3, hang());
		set(fx + 3, 8, fz + 3, hang());
		set(fx + 3, 13, fz + 3, hang());
		// ground floor: a stash and a weapon rack of barrels
		chest(fx + 1, 0, fz + 1, Direction.SOUTH);
		set(fx + 2, 0, fz + 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		set(fx + 1, 0, fz + 5, Blocks.CRAFTING_TABLE);
		set(fx + 2, 0, fz + 5, Blocks.ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, Direction.NORTH));
		// first floor: bunks
		for (int i = 0; i < 2; i++) {
			Block bed = i == 0 ? Blocks.BLACK_BED : Blocks.RED_BED;
			set(fx + 1 + i * 2, 5, fz + 1, bed.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD));
			set(fx + 1 + i * 2, 5, fz + 2, bed.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT));
		}
		chest(fx + 1, 5, fz + 5, Direction.EAST);
		// second floor: a war table
		set(fx + 2, 10, fz + 3, Blocks.CARTOGRAPHY_TABLE);
		set(fx + 1, 10, fz + 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		set(fx + 1, 10, fz + 5, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.EAST));
		set(fx + 3, 12, fz + 1, banner(Direction.SOUTH));
		set(fx + 3, 6, fz + 1, banner(Direction.SOUTH));
		set(fx + 7, 6, fz + 3, banner(Direction.EAST));
		set(fx - 1, 6, fz + 3, banner(Direction.WEST));
	}

	/** A black-and-red wool A-frame tent, open at the front (south). */
	private void tent(int x0, int z0, int len, Block wool1, Block wool2) {
		for (int dz = 0; dz < len; dz++) {
			Block w = dz % 2 == 0 ? wool1 : wool2;
			set(x0, 0, z0 + dz, w);
			set(x0 + 4, 0, z0 + dz, w);
			set(x0 + 1, 1, z0 + dz, w);
			set(x0 + 3, 1, z0 + dz, w);
			set(x0 + 2, 2, z0 + dz, w);
			set(x0, 1, z0 + dz, Blocks.AIR);
			set(x0 + 4, 1, z0 + dz, Blocks.AIR);
			for (int dx = 1; dx <= 3; dx++) set(x0 + dx, -1, z0 + dz, Blocks.HAY_BLOCK);
		}
		// close the back
		for (int dx = 1; dx <= 3; dx++) set(x0 + dx, 0, z0, wool1);
		set(x0 + 2, 1, z0, wool1);
		// inside: a bunk and a stash
		set(x0 + 2, 0, z0 + 2, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD));
		set(x0 + 2, 0, z0 + 3, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT));
		chest(x0 + 1, 0, z0 + 1, Direction.SOUTH);
		set(x0 + 3, 0, z0 + 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
	}

	/** The campfire, with log seats, a drying rack and a straw dummy. */
	private void camp() {
		set(13, 0, 18, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
		set(11, 0, 18, stairs(Blocks.DARK_OAK_STAIRS, Direction.WEST));
		set(15, 0, 18, stairs(Blocks.DARK_OAK_STAIRS, Direction.EAST));
		set(13, 0, 20, stairs(Blocks.DARK_OAK_STAIRS, Direction.SOUTH));
		set(13, 0, 16, stairs(Blocks.DARK_OAK_STAIRS, Direction.NORTH));
		set(10, 0, 22, Blocks.HAY_BLOCK);
		set(10, 0, 23, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		set(16, 0, 23, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		chest(17, 0, 23, Direction.SOUTH);
		// straw training dummy
		set(22, 0, 8, Blocks.OAK_FENCE);
		set(22, 1, 8, Blocks.HAY_BLOCK);
		set(22, 2, 8, Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(CarvedPumpkinBlock.FACING, Direction.WEST));
		set(5, 0, 12, Blocks.DARK_OAK_FENCE);
		set(5, 1, 12, Blocks.DARK_OAK_FENCE);
		set(5, 2, 12, Blocks.LANTERN);
	}

	private void spawnGuards() {
		BlockPos cell = at(8, 0, 8);
		int[][] spots = {{12, 14}, {14, 20}, {8, 13}, {20, 12}, {19, 18}, {4, 18}};
		for (int[] s : spots) {
			BlockPos p = at(s[0], 0, s[1]);
			if (!clip.isInside(p)) continue;
			MarauderEntity m = ModEntities.MARAUDER.create(level.getLevel());
			if (m == null) continue;
			m.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, rand.nextFloat() * 360f, 0f);
			m.finalizeSpawn(level, level.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null);
			m.setOutpost(cell);
			m.setPersistenceRequired();
			level.addFreshEntityWithPassengers(m);
		}
	}
}
