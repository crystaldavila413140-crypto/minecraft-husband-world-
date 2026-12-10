package com.hearthfolk.world;

import com.hearthfolk.HearthfolkMod;
import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Job;
import com.hearthfolk.registry.ModBlocks;
import com.hearthfolk.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.RandomizableContainer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The whole hamlet is built from code in one 31x31 piece, so there are no .nbt files to ship.
 *
 * Local coordinates: x/z run 0..30 from the north-west corner, y=0 is the first air layer above the ground,
 * y=-1 is the ground surface row.
 *
 *   NW: Cottage 1 (woodcutter)     N: Hearth Shrine (temple)     NE: Farm
 *   centre: campfire plaza + larder chest
 *   SW: Cottage 2 (hunter)                                      E: Cottage 3 (cook + gardener)
 */
public class HamletPiece extends ScatteredFeaturePiece {
	public static final int SIZE = 31;
	/** The hamlet is wider than it is deep: three extra cottages stand on the east side. */
	public static final int SIZE_X = 47;
	private static final ResourceKey<LootTable> SHRINE_LOOT =
			ResourceKey.create(Registries.LOOT_TABLE, HearthfolkMod.id("chests/shrine_offering"));
	private static final ResourceKey<LootTable> LARDER_LOOT =
			ResourceKey.create(Registries.LOOT_TABLE, HearthfolkMod.id("chests/larder"));

	// Per-chunk working state (set at the start of every postProcess call).
	private WorldGenLevel level;
	private BoundingBox clip;
	private RandomSource rand;
	private int ox, oy, oz;
	private final List<int[]> fenceCells = new ArrayList<>();

	public HamletPiece(RandomSource random, int x, int z) {
		super(ModStructures.HAMLET_PIECE, x, 64, z, SIZE_X, 14, SIZE, Direction.NORTH);
	}

	public HamletPiece(CompoundTag tag) {
		super(ModStructures.HAMLET_PIECE, tag);
	}

	// ------------------------------------------------------------------ low level helpers

	private BlockPos at(int x, int y, int z) {
		return new BlockPos(ox + x, oy + y, oz + z);
	}

	private void set(int x, int y, int z, BlockState state) {
		BlockPos p = at(x, y, z);
		if (clip.isInside(p)) level.setBlock(p, state, 2);
	}

	private void set(int x, int y, int z, Block block) {
		set(x, y, z, block.defaultBlockState());
	}

	private BlockState get(int x, int y, int z) {
		BlockPos p = at(x, y, z);
		return clip.isInside(p) ? level.getBlockState(p) : Blocks.AIR.defaultBlockState();
	}

	private boolean inClip(int x, int z) {
		return clip.isInside(at(x, 0, z));
	}

	private static BlockState rotated(BlockState s, Rotation rot) {
		if (rot != Rotation.NONE && s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
			return s.setValue(BlockStateProperties.HORIZONTAL_FACING, rot.rotate(s.getValue(BlockStateProperties.HORIZONTAL_FACING)));
		}
		return s;
	}

	/** Lets us design a 7x7 building facing south, then drop it down rotated at any spot. */
	private final class Frame {
		final int fx, fz;
		final Rotation rot;

		Frame(int fx, int fz, Rotation rot) {
			this.fx = fx;
			this.fz = fz;
			this.rot = rot;
		}

		void set(int x, int y, int z, BlockState s) {
			int rx, rz;
			switch (rot) {
				case CLOCKWISE_90 -> { rx = 6 - z; rz = x; }
				case CLOCKWISE_180 -> { rx = 6 - x; rz = 6 - z; }
				case COUNTERCLOCKWISE_90 -> { rx = z; rz = 6 - x; }
				default -> { rx = x; rz = z; }
			}
			HamletPiece.this.set(fx + rx, y, fz + rz, rotated(s, rot));
		}

		void set(int x, int y, int z, Block b) {
			set(x, y, z, b.defaultBlockState());
		}

		BlockPos world(int x, int y, int z) {
			int rx, rz;
			switch (rot) {
				case CLOCKWISE_90 -> { rx = 6 - z; rz = x; }
				case CLOCKWISE_180 -> { rx = 6 - x; rz = 6 - z; }
				case COUNTERCLOCKWISE_90 -> { rx = z; rz = 6 - x; }
				default -> { rx = x; rz = z; }
			}
			return at(fx + rx, y, fz + rz);
		}
	}

	// ------------------------------------------------------------------ generation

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
		this.fenceCells.clear();

		prepareGround();
		paths();
		plaza();
		shrine(12, 2);
		farm();
		pigPen();
		// Cottage 1 (NW, door south), 2 (SW, door north), 3 (E, door west) - three different roof colours.
		house(2, 2, Rotation.NONE, Blocks.BRICK_STAIRS, Blocks.BRICKS, Blocks.RED_BED, Blocks.PINK_BED);
		house(2, 22, Rotation.CLOCKWISE_180, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_PLANKS, Blocks.BLUE_BED, Blocks.LIGHT_BLUE_BED);
		house(23, 13, Rotation.CLOCKWISE_90, Blocks.ACACIA_STAIRS, Blocks.ACACIA_PLANKS, Blocks.ORANGE_BED, Blocks.YELLOW_BED);
		house(33, 2, Rotation.NONE, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS, Blocks.GREEN_BED, Blocks.LIME_BED);
		house(33, 22, Rotation.CLOCKWISE_180, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICKS, Blocks.PURPLE_BED, Blocks.MAGENTA_BED);
		house(40, 13, Rotation.CLOCKWISE_90, Blocks.BIRCH_STAIRS, Blocks.BIRCH_PLANKS, Blocks.CYAN_BED, Blocks.WHITE_BED);
		lamps();
		placeFences();
		spawnFolk();
	}

	/** Flatten the whole 31x31 plot: clear trees and bumps, lay grass, fill dips with dirt. */
	private void prepareGround() {
		for (int x = 0; x < SIZE_X; x++) {
			for (int z = 0; z < SIZE; z++) {
				if (!inClip(x, z)) continue;
				for (int y = 0; y <= 10; y++) {
					if (!get(x, y, z).isAir()) set(x, y, z, Blocks.AIR);
				}
				set(x, -1, z, Blocks.GRASS_BLOCK);
				for (int y = -2; y >= -9; y--) {
					BlockState s = get(x, y, z);
					boolean hollow = s.isAir() || !s.getFluidState().isEmpty() || s.is(BlockTags.LEAVES)
							|| s.is(BlockTags.REPLACEABLE) || s.is(BlockTags.LOGS);
					if (!hollow) break;
					set(x, y, z, Blocks.DIRT);
				}
			}
		}
	}

	private void pathAt(int x, int z) {
		if (x < 0 || z < 0 || x >= SIZE_X || z >= SIZE) return;
		if (get(x, -1, z).is(Blocks.GRASS_BLOCK)) set(x, -1, z, Blocks.DIRT_PATH);
	}

	private void pathLine(int x0, int z0, int x1, int z1) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
			for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) pathAt(x, z);
		}
	}

	private void paths() {
		pathLine(15, 9, 15, 29);   // shrine <-> plaza <-> south
		pathLine(1, 15, 39, 15);   // west <-> east (now all the way to the new east cottages)
		pathLine(5, 9, 5, 14);     // cottage 1 door
		pathLine(5, 16, 5, 21);    // cottage 2 door
		pathLine(18, 16, 22, 16);  // cottage 3 door
		pathLine(24, 11, 24, 14);  // farm gate
		pathLine(36, 9, 36, 14);   // cottage 4 door
		pathLine(36, 16, 36, 21);  // cottage 5 door
		pathLine(37, 16, 39, 16);  // cottage 6 (grandparents) door
	}

	private void plaza() {
		for (int x = 12; x <= 18; x++) {
			for (int z = 12; z <= 18; z++) {
				if (Math.abs(x - 15) + Math.abs(z - 15) <= 4) {
					BlockState s = switch (rand.nextInt(4)) {
						case 0 -> Blocks.COBBLESTONE.defaultBlockState();
						case 1 -> Blocks.GRAVEL.defaultBlockState();
						case 2 -> Blocks.COARSE_DIRT.defaultBlockState();
						default -> Blocks.DIRT_PATH.defaultBlockState();
					};
					set(x, -1, z, s);
				}
			}
		}
		set(15, -1, 15, Blocks.COBBLESTONE);
		set(15, 0, 15, Blocks.CAMPFIRE.defaultBlockState()
				.setValue(CampfireBlock.LIT, true).setValue(CampfireBlock.FACING, Direction.NORTH));
		// benches looking at the fire
		set(13, 0, 15, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST));
		set(17, 0, 15, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
		set(15, 0, 13, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
		set(15, 0, 17, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
		// kitchen corner: smoker, barrel, and the shared larder chest
		set(13, 0, 13, Blocks.SMOKER.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, Direction.SOUTH));
		set(14, 0, 13, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		set(17, 0, 13, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
		BlockPos chest = at(17, 0, 13);
		if (clip.isInside(chest)) RandomizableContainer.setBlockEntityLootTable(level, rand, chest, LARDER_LOOT);
		// lantern posts
		for (int[] c : new int[][]{{12, 12}, {18, 12}, {12, 18}, {18, 18}}) {
			set(c[0], 0, c[1], Blocks.OAK_FENCE);
			set(c[0], 1, c[1], Blocks.OAK_FENCE);
			set(c[0], 2, c[1], Blocks.LANTERN);
		}
		// a little welcome: maple saplings and flowers
		set(11, 0, 14, ModBlocks.MAPLE_SAPLING);
		set(19, 0, 16, ModBlocks.MAPLE_SAPLING);
		set(14, 0, 19, Blocks.POPPY);
		set(16, 0, 19, Blocks.DANDELION);
	}

	// ------------------------------------------------------------------ farm

	private void farm() {
		for (int x = 21; x <= 27; x++) {
			for (int z = 3; z <= 9; z++) {
				boolean water = x == 24 && z == 6;
				if (water) {
					set(x, -1, z, Blocks.WATER);
					continue;
				}
				set(x, -1, z, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
				Block crop = switch (x % 3) {
					case 0 -> Blocks.WHEAT;
					case 1 -> Blocks.CARROTS;
					default -> Blocks.POTATOES;
				};
				int age = rand.nextBoolean() ? 7 : rand.nextInt(7);
				set(x, 0, z, crop.defaultBlockState().setValue(BlockStateProperties.AGE_7, age));
			}
		}
		// fence around it, with a gap at the south gate (24,10)
		for (int x = 20; x <= 28; x++) {
			fence(x, 2);
			if (x != 24) fence(x, 10);
		}
		for (int z = 3; z <= 9; z++) {
			fence(20, z);
			fence(28, z);
		}
		// scarecrow
		set(19, 0, 2, Blocks.OAK_FENCE);
		set(19, 1, 2, Blocks.HAY_BLOCK);
		set(19, 2, 2, Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(CarvedPumpkinBlock.FACING, Direction.SOUTH));
		set(24, 0, 11, Blocks.LANTERN);
	}

	// ------------------------------------------------------------------ pig pen (so the hunter always has a herd)

	private void pigPen() {
		// fenced yard x 17..23, z 22..28, with a two-block opening on the north side
		for (int x = 17; x <= 23; x++) {
			if (x != 19 && x != 20) fence(x, 22);
			fence(x, 28);
		}
		for (int z = 23; z <= 27; z++) {
			fence(17, z);
			fence(23, z);
		}
		set(22, 0, 27, Blocks.HAY_BLOCK);
		set(22, 0, 26, Blocks.HAY_BLOCK);
		set(18, 0, 27, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
		set(17, 1, 22, Blocks.LANTERN);
		set(23, 1, 28, Blocks.LANTERN);
	}

	private void fence(int x, int z) {
		fenceCells.add(new int[]{x, z});
	}

	/** Fences placed through setBlock don't auto-connect, so work out the connections ourselves. */
	private void placeFences() {
		Set<Long> cells = new HashSet<>();
		for (int[] c : fenceCells) cells.add(key(c[0], c[1]));
		for (int[] c : fenceCells) {
			int x = c[0], z = c[1];
			BlockState s = Blocks.OAK_FENCE.defaultBlockState()
					.setValue(FenceBlock.NORTH, cells.contains(key(x, z - 1)))
					.setValue(FenceBlock.SOUTH, cells.contains(key(x, z + 1)))
					.setValue(FenceBlock.EAST, cells.contains(key(x + 1, z)))
					.setValue(FenceBlock.WEST, cells.contains(key(x - 1, z)));
			set(x, 0, z, s);
		}
	}

	private static long key(int x, int z) {
		return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
	}

	// ------------------------------------------------------------------ cottage

	private void house(int fx, int fz, Rotation rot, Block roofStairs, Block ridge, Block bedA, Block bedB) {
		Frame f = new Frame(fx, fz, rot);
		BlockState planks = ModBlocks.MAPLE_PLANKS.defaultBlockState();
		BlockState log = ModBlocks.MAPLE_LOG.defaultBlockState();
		BlockState cobble = Blocks.COBBLESTONE.defaultBlockState();
		BlockState glass = Blocks.GLASS.defaultBlockState();

		for (int x = 0; x <= 6; x++) {
			for (int z = 0; z <= 6; z++) {
				f.set(x, -1, z, planks);
				boolean edge = x == 0 || x == 6 || z == 0 || z == 6;
				if (!edge) continue;
				boolean corner = (x == 0 || x == 6) && (z == 0 || z == 6);
				for (int y = 0; y <= 3; y++) {
					if (corner) f.set(x, y, z, log);
					else f.set(x, y, z, y == 0 ? cobble : planks);
				}
				// top plank row of the front/back walls closes the gap under the eaves
				if (z == 0 || z == 6) f.set(x, 4, z, corner ? log : planks);
			}
		}
		// windows (1x2)
		int[][] windows = {{0, 3}, {6, 3}, {2, 0}, {4, 0}, {1, 6}, {5, 6}};
		for (int[] w : windows) {
			f.set(w[0], 1, w[1], glass);
			f.set(w[0], 2, w[1], glass);
		}
		// door on the south wall
		BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH)
				.setValue(DoorBlock.HINGE, DoorHingeSide.LEFT).setValue(DoorBlock.OPEN, false);
		f.set(3, 0, 6, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
		f.set(3, 1, 6, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
		f.set(3, 2, 6, planks);

		// roof: ridge runs along x, stairs climb toward the middle row (z=3)
		for (int k = 0; k <= 3; k++) {
			for (int x = -1; x <= 7; x++) {
				f.set(x, 4 + k, -1 + k, roofStairs.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
				f.set(x, 4 + k, 7 - k, roofStairs.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
			}
		}
		for (int x = -1; x <= 7; x++) f.set(x, 7, 3, ridge.defaultBlockState());
		// gable ends
		for (int gx : new int[]{0, 6}) {
			for (int z = 0; z <= 6; z++) f.set(gx, 4, z, planks);
			for (int z = 1; z <= 5; z++) f.set(gx, 5, z, planks);
			for (int z = 2; z <= 4; z++) f.set(gx, 6, z, planks);
		}
		// beds (two - room for a family)
		for (int i = 0; i < 2; i++) {
			Block bed = i == 0 ? bedA : bedB;
			f.set(1 + i, 0, 1, bed.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD));
			f.set(1 + i, 0, 2, bed.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT));
		}
		// furnishings
		f.set(5, 0, 1, Blocks.CRAFTING_TABLE);
		f.set(5, 1, 1, Blocks.LANTERN);
		f.set(5, 0, 2, Blocks.FURNACE.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, Direction.SOUTH));
		f.set(5, 0, 5, Blocks.BOOKSHELF);
		f.set(5, 1, 5, Blocks.BOOKSHELF);
		f.set(1, 0, 5, Blocks.POTTED_POPPY);
		for (int x = 3; x <= 4; x++) {
			for (int z = 2; z <= 4; z++) f.set(x, 0, z, Blocks.RED_CARPET);
		}
		// porch lantern post beside the door
		f.set(1, 0, 7, Blocks.OAK_FENCE);
		f.set(1, 1, 7, Blocks.OAK_FENCE);
		f.set(1, 2, 7, Blocks.LANTERN);
		f.set(5, 0, 7, Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
	}

	// ------------------------------------------------------------------ shrine / temple

	private void shrine(int fx, int fz) {
		Frame f = new Frame(fx, fz, Rotation.NONE);
		for (int x = 0; x <= 6; x++) {
			for (int z = 0; z <= 6; z++) {
				Block b = switch (rand.nextInt(6)) {
					case 0 -> Blocks.MOSSY_STONE_BRICKS;
					case 1 -> Blocks.CRACKED_STONE_BRICKS;
					default -> Blocks.STONE_BRICKS;
				};
				f.set(x, -1, z, b);
			}
		}
		for (int[] c : new int[][]{{1, 1}, {5, 1}, {1, 5}, {5, 5}}) {
			for (int y = 0; y <= 3; y++) f.set(c[0], y, c[1], ModBlocks.MAPLE_LOG);
		}
		// back wall behind the altar
		for (int x = 2; x <= 4; x++) {
			for (int y = 0; y <= 2; y++) f.set(x, y, 1, ModBlocks.MAPLE_PLANKS);
		}
		// stepped roof
		for (int x = 0; x <= 6; x++) for (int z = 0; z <= 6; z++) f.set(x, 4, z, Blocks.STONE_BRICKS);
		for (int x = 1; x <= 5; x++) for (int z = 1; z <= 5; z++) f.set(x, 5, z, Blocks.STONE_BRICKS);
		for (int x = 2; x <= 4; x++) for (int z = 2; z <= 4; z++) f.set(x, 6, z, Blocks.STONE_BRICKS);
		f.set(3, 7, 3, Blocks.LANTERN);
		// altar: an offering barrel flanked by lit candles
		f.set(3, 0, 2, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		BlockPos barrel = f.world(3, 0, 2);
		if (clip.isInside(barrel)) RandomizableContainer.setBlockEntityLootTable(level, rand, barrel, SHRINE_LOOT);
		BlockState candle = Blocks.RED_CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 3);
		f.set(2, 0, 2, candle);
		f.set(4, 0, 2, candle);
		// red carpet aisle
		for (int z = 3; z <= 6; z++) f.set(3, 0, z, Blocks.RED_CARPET);
		// hanging lanterns
		BlockState hang = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
		f.set(2, 3, 2, hang);
		f.set(4, 3, 2, hang);
		f.set(2, 3, 4, hang);
		f.set(4, 3, 4, hang);
		// flowers on either side of the entrance
		f.set(0, 0, 6, Blocks.POTTED_RED_TULIP);
		f.set(6, 0, 6, Blocks.POTTED_OXEYE_DAISY);
	}

	// ------------------------------------------------------------------ residents

	/** A few lamp posts along the long east-west road. */
	private void lamps() {
		for (int x : new int[]{9, 19, 31, 37}) {
			set(x, 0, 14, Blocks.OAK_FENCE);
			set(x, 1, 14, Blocks.OAK_FENCE);
			set(x, 2, 14, Blocks.LANTERN);
		}
	}

	private void spawnFolk() {
		Frame c1 = new Frame(2, 2, Rotation.NONE);
		Frame c2 = new Frame(2, 22, Rotation.CLOCKWISE_180);
		Frame c3 = new Frame(23, 13, Rotation.CLOCKWISE_90);
		spawn(Job.WOODCUTTER, c1.world(3, 0, 3), false);
		spawn(Job.HUNTER, c2.world(3, 0, 3), false);
		spawn(Job.COOK, c3.world(3, 0, 3), false);
		spawn(Job.FARMER, at(24, 0, 12), false);
		// and three women, one more in each cottage
		spawn(Job.COOK, c1.world(4, 0, 4), true);
		spawn(Job.WOODCUTTER, c2.world(4, 0, 4), true);
		spawn(Job.FARMER, c3.world(4, 0, 4), true);
		// two more cottages on the east side
		Frame c4 = new Frame(33, 2, Rotation.NONE);
		Frame c5 = new Frame(33, 22, Rotation.CLOCKWISE_180);
		spawn(Job.WOODCUTTER, c4.world(3, 0, 3), false);
		spawn(Job.COOK, c4.world(4, 0, 4), true);
		spawn(Job.FARMER, c5.world(3, 0, 3), false);
		spawn(Job.HUNTER, c5.world(4, 0, 4), true);
		// cottage 6: the grandparents, with two little ones to look after
		Frame c6 = new Frame(40, 13, Rotation.CLOCKWISE_90);
		spawn(Job.ELDER, c6.world(3, 0, 3), false);
		spawn(Job.ELDER, c6.world(4, 0, 4), true);
		spawnKid(c6.world(3, 0, 4), false);
		spawnKid(c6.world(4, 0, 3), true);
		// the knight stands guard by the plaza
		spawn(Job.KNIGHT, at(17, 0, 13), false);
		spawnPig(at(19, 0, 25));
		spawnPig(at(21, 0, 24));
		spawnPig(at(20, 0, 26));
	}

	private void spawnPig(BlockPos pos) {
		if (!clip.isInside(pos)) return;
		Pig pig = EntityType.PIG.create(level.getLevel());
		if (pig == null) return;
		pig.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, rand.nextFloat() * 360f, 0f);
		pig.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
		pig.setPersistenceRequired();
		level.addFreshEntityWithPassengers(pig);
	}

	private void spawnKid(BlockPos pos, boolean female) {
		if (!clip.isInside(pos)) return;
		HearthmanEntity e = ModEntities.HEARTHMAN.create(level.getLevel());
		if (e == null) return;
		e.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, rand.nextFloat() * 360f, 0f);
		e.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
		e.assignKid(pos, female);
		e.setPersistenceRequired();
		level.addFreshEntityWithPassengers(e);
	}

	private void spawn(Job job, BlockPos pos, boolean female) {
		if (!clip.isInside(pos)) return; // only the chunk that owns this spot spawns him, so exactly once
		HearthmanEntity e = ModEntities.HEARTHMAN.create(level.getLevel());
		if (e == null) return;
		e.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, rand.nextFloat() * 360f, 0f);
		e.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
		e.assignJob(job, pos, female);
		e.setPersistenceRequired();
		level.addFreshEntityWithPassengers(e);
	}
}
