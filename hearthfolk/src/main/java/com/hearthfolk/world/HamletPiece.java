package com.hearthfolk.world;

import com.hearthfolk.HearthfolkMod;
import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.goal.MineGoal;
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
	public static final int SIZE_X = 118;
	/** Total depth of the plot: the village itself plus the miners' hut and mine to the south. */
	public static final int DEPTH = 72;
	private static final ResourceKey<LootTable> SHRINE_LOOT =
			ResourceKey.create(Registries.LOOT_TABLE, HearthfolkMod.id("chests/shrine_offering"));
	private static final ResourceKey<LootTable> MINE_LOOT =
			ResourceKey.create(Registries.LOOT_TABLE, HearthfolkMod.id("chests/mine_cache"));
	private static final ResourceKey<LootTable> LARDER_LOOT =
			ResourceKey.create(Registries.LOOT_TABLE, HearthfolkMod.id("chests/larder"));

	// Per-chunk working state (set at the start of every postProcess call).
	private WorldGenLevel level;
	private BoundingBox clip;
	private RandomSource rand;
	private int ox, oy, oz;
	/** Extra shift so a whole block of buildings (drawn at their old coordinates) can be moved as one. */
	private int sx, sz;
	private final List<int[]> fenceCells = new ArrayList<>();

	public HamletPiece(RandomSource random, int x, int z) {
		super(ModStructures.HAMLET_PIECE, x, 64, z, SIZE_X, 24, DEPTH, Direction.NORTH);
	}

	public HamletPiece(CompoundTag tag) {
		super(ModStructures.HAMLET_PIECE, tag);
	}

	// ------------------------------------------------------------------ low level helpers

	private BlockPos at(int x, int y, int z) {
		return new BlockPos(ox + sx + x, oy + y, oz + sz + z);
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
		greatHall();
		shrine(12, 2);
		pigPen();
		for (int i = 0; i < HOUSES.length; i++) {
			Object[] h = HOUSES[i];
			house((Integer) h[0], (Integer) h[1], (Rotation) h[2], (Block) h[3], (Block) h[4], (Block) h[5], (Block) h[6]);
		}
		// the working end of the village (tower, forge, stable) is drawn at its old coordinates and moved east
		sx = EAST;
		watchtower(55, 2);
		smithy(49, 11);
		stable();
		sx = 0;
		field();
		manor(MANOR_A_X, MANOR_Z, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.PURPLE_BED, Blocks.MAGENTA_BED);
		manor(MANOR_B_X, MANOR_Z, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.BLUE_BED, Blocks.LIGHT_BLUE_BED);
		mine();
		lamps();
		decorations();
		sheepPen();
		placeFences();
		spawnFolk();
	}

	/** Where the east end (watchtower, smithy, stable) is moved to. */
	private static final int EAST = 56;
	private static final int MANOR_Z = 35;
	private static final int MANOR_A_X = 90;
	private static final int MANOR_B_X = 105;

	/** The eight cottages: two long rows of four, a whole lane apart. {x, z, rotation, roof, ridge, bed, bed} */
	private static final Object[][] HOUSES = {
			{32, 3, Rotation.NONE, Blocks.BIRCH_STAIRS, Blocks.BIRCH_PLANKS, Blocks.CYAN_BED, Blocks.WHITE_BED},
			{52, 3, Rotation.NONE, Blocks.BRICK_STAIRS, Blocks.BRICKS, Blocks.RED_BED, Blocks.PINK_BED},
			{72, 3, Rotation.NONE, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS, Blocks.GREEN_BED, Blocks.LIME_BED},
			{92, 3, Rotation.NONE, Blocks.CHERRY_STAIRS, Blocks.CHERRY_PLANKS, Blocks.BROWN_BED, Blocks.BLACK_BED},
			{32, 22, Rotation.CLOCKWISE_180, Blocks.ACACIA_STAIRS, Blocks.ACACIA_PLANKS, Blocks.ORANGE_BED, Blocks.YELLOW_BED},
			{52, 22, Rotation.CLOCKWISE_180, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICKS, Blocks.PURPLE_BED, Blocks.MAGENTA_BED},
			{72, 22, Rotation.CLOCKWISE_180, Blocks.JUNGLE_STAIRS, Blocks.JUNGLE_PLANKS, Blocks.GRAY_BED, Blocks.LIGHT_GRAY_BED},
			{92, 22, Rotation.CLOCKWISE_180, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_PLANKS, Blocks.BLUE_BED, Blocks.LIGHT_BLUE_BED},
	};

	private Frame houseFrame(int i) {
		Object[] h = HOUSES[i];
		return new Frame((Integer) h[0], (Integer) h[1], (Rotation) h[2]);
	}

	/** Flatten the village (31 rows), the wide field and manor ground to the south-east. */
	private void prepareGround() {
		for (int x = 0; x < SIZE_X; x++) {
			int zEnd = x >= 38 ? 52 : SIZE;
			for (int z = 0; z < zEnd; z++) {
				if (!inClip(x, z)) continue;
				for (int y = 0; y <= 20; y++) {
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
		if (x < 0 || z < 0 || x >= SIZE_X || z >= DEPTH) return;
		if (get(x, -1, z).is(Blocks.GRASS_BLOCK)) set(x, -1, z, Blocks.DIRT_PATH);
	}

	private void pathLine(int x0, int z0, int x1, int z1) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
			for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) pathAt(x, z);
		}
	}

	private void paths() {
		pathLine(15, 9, 15, 29);   // shrine <-> plaza <-> south
		pathLine(1, 15, 99, 15);   // the long main street, from the castle road to the east end
		for (int i = 0; i < HOUSES.length; i++) {
			int fx = (Integer) HOUSES[i][0];
			if (i < 4) pathLine(fx + 3, 10, fx + 3, 14);   // north row doors
			else pathLine(fx + 3, 16, fx + 3, 21);          // south row doors
		}
		pathLine(99, 9, 99, 15);   // link up to the east end
		pathLine(100, 16, 100, 33); // lane down to the manors
		pathLine(89, 33, 116, 33); // the manor street
		pathLine(45, 16, 45, 31);  // lane to the big field
		// the east end, drawn at its old coordinates (moved east by EAST)
		sx = EAST;
		pathLine(44, 9, 58, 9);    // east wing road to the watchtower
		pathLine(52, 9, 52, 10);   // smithy door
		pathLine(54, 9, 54, 19);   // road to the stable
		sx = 0;
	}

	// ------------------------------------------------------------------ great hall

	private BlockState door(Direction facing, DoubleBlockHalf half) {
		return Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, facing)
				.setValue(DoorBlock.HINGE, DoorHingeSide.LEFT).setValue(DoorBlock.OPEN, false)
				.setValue(DoorBlock.HALF, half);
	}

	/** The village's timber longhall: central hearth, kitchen along the north wall, feasting tables, smoke hole. */
	private void greatHall() {
		final int X = 6, Z = 11, W = 18, C = 9; // 19 wide, 9 deep, centre column C
		BlockState planks = ModBlocks.MAPLE_PLANKS.defaultBlockState();
		BlockState log = ModBlocks.MAPLE_LOG.defaultBlockState();
		BlockState glass = Blocks.GLASS.defaultBlockState();
		for (int hx = 0; hx <= W; hx++) {
			for (int hz = 0; hz <= 8; hz++) {
				set(X + hx, -1, Z + hz, rand.nextInt(3) == 0 ? Blocks.COBBLESTONE : Blocks.STONE_BRICKS);
				boolean edge = hx == 0 || hx == W || hz == 0 || hz == 8;
				if (!edge) continue;
				boolean endWall = hx == 0 || hx == W;
				int along = endWall ? hz : hx;
				boolean pillar = endWall ? (hz == 0 || hz == 2 || hz == 6 || hz == 8) : (hx % 3 == 0 || hx == W);
				boolean window = endWall ? (hz == 1 || hz == 7) : (hx % 3 == 1);
				for (int y = 0; y <= 4; y++) {
					BlockState bs;
					if (pillar) bs = log;
					else if (y == 0) bs = Blocks.STONE_BRICKS.defaultBlockState();
					else if (window && (y == 1 || y == 2)) bs = glass;
					else bs = planks;
					set(X + hx, y, Z + hz, bs);
				}
			}
		}
		// a door in the middle of every wall, so the roads run straight through
		for (int y = 0; y <= 1; y++) {
			DoubleBlockHalf h = y == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER;
			set(X + C, y, Z, door(Direction.NORTH, h));
			set(X + C, y, Z + 8, door(Direction.SOUTH, h));
			set(X, y, Z + 4, door(Direction.WEST, h));
			set(X + W, y, Z + 4, door(Direction.EAST, h));
		}
		// roof: ridge along x
		BlockState stairS = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
		BlockState stairN = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
		for (int k = 0; k <= 4; k++) {
			for (int hx = -1; hx <= W + 1; hx++) {
				set(X + hx, 4 + k, Z - 1 + k, stairS);
				set(X + hx, 4 + k, Z + 9 - k, stairN);
			}
		}
		for (int hx = -1; hx <= W + 1; hx++) {
			if (hx == C || hx == C - 6 || hx == C + 6) continue; // smoke holes above the hearths
			set(X + hx, 9, Z + 4, Blocks.SPRUCE_PLANKS);
		}
		for (int gx : new int[]{0, W}) {
			for (int hz = 0; hz <= 8; hz++) set(X + gx, 4, Z + hz, planks);
			for (int hz = 1; hz <= 7; hz++) set(X + gx, 5, Z + hz, planks);
			for (int hz = 2; hz <= 6; hz++) set(X + gx, 6, Z + hz, planks);
			for (int hz = 3; hz <= 5; hz++) set(X + gx, 7, Z + hz, planks);
			set(X + gx, 8, Z + 4, planks);
		}
		// central hearth (a real, lit campfire - the cooks use it)
		set(X + C, 0, Z + 4, Blocks.CAMPFIRE.defaultBlockState()
				.setValue(CampfireBlock.LIT, true).setValue(CampfireBlock.FACING, Direction.NORTH));
		for (int[] c : new int[][]{{C - 1, 4}, {C + 1, 4}, {C, 3}, {C, 5}}) set(X + c[0], -1, Z + c[1], Blocks.POLISHED_ANDESITE);
		// two smaller cosy fires either side, in the dining areas
		for (int dx : new int[]{-6, 6}) {
			set(X + C + dx, 0, Z + 4, Blocks.CAMPFIRE.defaultBlockState()
					.setValue(CampfireBlock.LIT, true).setValue(CampfireBlock.FACING, Direction.NORTH));
			set(X + C + dx, -1, Z + 4, Blocks.POLISHED_ANDESITE);
		}
		// kitchen along the north wall (the larder chest stays where it always was)
		set(X + C - 2, 0, Z + 1, Blocks.SMOKER.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, Direction.SOUTH));
		set(X + C - 1, 0, Z + 1, Blocks.FURNACE.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, Direction.SOUTH));
		set(X + C + 2, 0, Z + 1, Blocks.CRAFTING_TABLE);
		set(X + C + 3, 0, Z + 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
		BlockPos chest = at(X + C + 3, 0, Z + 1);
		if (clip.isInside(chest)) RandomizableContainer.setBlockEntityLootTable(level, rand, chest, LARDER_LOOT);
		set(X + C + 3, 0, Z + 2, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		set(X + C - 2, 0, Z + 2, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
		set(X + C - 2, 1, Z + 1, Blocks.LANTERN);
		// long feasting tables with benches on both sides: four tables in the south, two in the north corners
		BlockState bench = Blocks.SPRUCE_STAIRS.defaultBlockState();
		BlockState candle = Blocks.RED_CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 2);
		int[][] tables = {{2, 6, 5}, {7, 6, 2}, {10, 6, 5}, {15, 6, 3}};  // {first hx, hz, length}
		for (int[] t : tables) {
			for (int i = 0; i < t[2]; i++) {
				int hx = t[0] + i;
				set(X + hx, 0, Z + t[1], Blocks.DARK_OAK_PLANKS);
				set(X + hx, 0, Z + t[1] + 1, bench.setValue(StairBlock.FACING, Direction.SOUTH));
				set(X + hx, 0, Z + t[1] - 1, bench.setValue(StairBlock.FACING, Direction.NORTH));
				if (i == 1) set(X + hx, 1, Z + t[1], candle);
			}
		}
		for (int[] t : new int[][]{{2, 2, 4}, {14, 2, 3}}) { // north corner tables
			for (int i = 0; i < t[2]; i++) {
				set(X + t[0] + i, 0, Z + t[1], Blocks.DARK_OAK_PLANKS);
				set(X + t[0] + i, 0, Z + t[1] + 1, bench.setValue(StairBlock.FACING, Direction.NORTH));
				if (i == 1) set(X + t[0] + i, 1, Z + t[1], candle);
			}
		}
		set(X + 4, 1, Z + 6, Blocks.POTTED_RED_TULIP);
		set(X + 12, 1, Z + 6, Blocks.POTTED_CORNFLOWER);
		// red runner down the middle and along the hearth line
		for (int hz = 2; hz <= 7; hz++) if (hz != 4 && hz != 6) set(X + C, 0, Z + hz, Blocks.RED_CARPET);
		for (int hx = 1; hx < W; hx++) {
			if (hx == C || hx == C - 6 || hx == C + 6) continue;
			set(X + hx, 0, Z + 4, Blocks.RED_CARPET);
		}
		// banners and lanterns
		for (int hz : new int[]{2, 6}) {
			set(X + 1, 2, Z + hz, Blocks.RED_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, Direction.EAST));
			set(X + W - 1, 2, Z + hz, Blocks.RED_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, Direction.WEST));
		}
		BlockState hang = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
		for (int hx : new int[]{5, 7, 11, 13}) set(X + hx, 8, Z + 4, hang);
		// outside: a lantern post by each of the doors
		for (int[] c : new int[][]{{C - 1, -1}, {C + 1, 9}, {-1, 5}, {W + 1, 3}}) {
			set(X + c[0], 0, Z + c[1], Blocks.OAK_FENCE);
			set(X + c[0], 1, Z + c[1], Blocks.OAK_FENCE);
			set(X + c[0], 2, Z + c[1], Blocks.LANTERN);
		}
	}

	// ------------------------------------------------------------------ watchtower

	private BlockState stoneMix() {
		return switch (rand.nextInt(5)) {
			case 0 -> Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
			case 1 -> Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
			default -> Blocks.STONE_BRICKS.defaultBlockState();
		};
	}

	/** A tall stone watchtower with ladders, lookout floors, a bell and a flag. */
	private void watchtower(int fx, int fz) {
		Frame f = new Frame(fx, fz, Rotation.NONE);
		BlockState lantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
		for (int x = 0; x <= 6; x++) {
			for (int z = 0; z <= 6; z++) {
				f.set(x, -1, z, Blocks.STONE_BRICKS);
				boolean edge = x == 0 || x == 6 || z == 0 || z == 6;
				if (edge) {
					for (int y = 0; y <= 10; y++) f.set(x, y, z, y == 0 ? Blocks.COBBLESTONE.defaultBlockState() : stoneMix());
				}
				// floors at y=3 and y=7, roof platform at y=11 (a hole where the ladder passes)
				boolean hole = x == 1 && z == 3;
				if (!hole) {
					if (!edge) {
						f.set(x, 3, z, Blocks.SPRUCE_PLANKS);
						f.set(x, 7, z, Blocks.SPRUCE_PLANKS);
					}
					f.set(x, 11, z, edge ? stoneMix() : Blocks.SPRUCE_PLANKS.defaultBlockState());
				}
			}
		}
		// battlements
		for (int x = 0; x <= 6; x++) {
			for (int z = 0; z <= 6; z++) {
				boolean edge = x == 0 || x == 6 || z == 0 || z == 6;
				if (!edge) continue;
				boolean corner = (x == 0 || x == 6) && (z == 0 || z == 6);
				if ((x + z) % 2 == 0 || corner) f.set(x, 12, z, Blocks.STONE_BRICKS);
				if (corner) f.set(x, 13, z, Blocks.STONE_BRICK_SLAB);
			}
		}
		// ladder up the west wall inside
		for (int y = 0; y <= 12; y++) {
			f.set(1, y, 3, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));
		}
		// door (south) and arrow slits
		f.set(3, 0, 6, door(Direction.SOUTH, DoubleBlockHalf.LOWER));
		f.set(3, 1, 6, door(Direction.SOUTH, DoubleBlockHalf.UPPER));
		int[][] slits = {{3, 5, 0}, {3, 5, 6}, {6, 5, 3}, {0, 5, 5}, {3, 9, 0}, {3, 9, 6}, {6, 9, 3}, {0, 9, 5}, {6, 9, 1}};
		for (int[] w : slits) f.set(w[0], w[1], w[2], Blocks.IRON_BARS);
		// furnishing, bottom to top
		f.set(5, 0, 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		f.set(5, 0, 2, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		f.set(3, 2, 3, lantern);
		f.set(5, 4, 5, Blocks.CRAFTING_TABLE);
		f.set(5, 4, 1, Blocks.BOOKSHELF);
		f.set(5, 5, 1, Blocks.BOOKSHELF);
		for (int x = 2; x <= 4; x++) for (int z = 2; z <= 4; z++) f.set(x, 4, z, Blocks.RED_CARPET);
		f.set(3, 6, 3, lantern);
		f.set(5, 8, 5, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		f.set(3, 10, 3, lantern);
		f.set(3, 2, 1, Blocks.RED_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, Direction.SOUTH));
		// the lookout: a bell and a flag
		f.set(5, 12, 5, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, net.minecraft.world.level.block.state.properties.BellAttachType.FLOOR));
		for (int y = 12; y <= 16; y++) f.set(3, y, 3, Blocks.OAK_FENCE);
		f.set(4, 16, 3, Blocks.RED_WOOL);
		f.set(5, 16, 3, Blocks.WHITE_WOOL);
		f.set(4, 15, 3, Blocks.RED_WOOL);
		f.set(5, 15, 3, Blocks.WHITE_WOOL);
		// a torch-lit base
		f.set(2, 0, 7, Blocks.OAK_FENCE);
		f.set(2, 1, 7, Blocks.OAK_FENCE);
		f.set(2, 2, 7, Blocks.LANTERN);
		f.set(4, 0, 7, Blocks.OAK_FENCE);
		f.set(4, 1, 7, Blocks.OAK_FENCE);
		f.set(4, 2, 7, Blocks.LANTERN);
	}

	// ------------------------------------------------------------------ smithy

	private void smithy(int fx, int fz) {
		Frame f = new Frame(fx, fz, Rotation.CLOCKWISE_180); // door faces the road to the north
		BlockState log = Blocks.DARK_OAK_LOG.defaultBlockState();
		BlockState glass = Blocks.GLASS.defaultBlockState();
		for (int x = 0; x <= 6; x++) {
			for (int z = 0; z <= 6; z++) {
				f.set(x, -1, z, Blocks.COBBLESTONE);
				boolean edge = x == 0 || x == 6 || z == 0 || z == 6;
				if (!edge) continue;
				boolean corner = (x == 0 || x == 6) && (z == 0 || z == 6);
				for (int y = 0; y <= 3; y++) {
					f.set(x, y, z, corner ? log : (y == 0 ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState()));
				}
				if (z == 0 || z == 6) f.set(x, 4, z, corner ? log : Blocks.STONE_BRICKS.defaultBlockState());
			}
		}
		for (int[] w : new int[][]{{0, 3}, {6, 3}, {2, 0}, {4, 0}}) {
			f.set(w[0], 1, w[1], glass);
			f.set(w[0], 2, w[1], glass);
		}
		f.set(3, 0, 6, door(Direction.SOUTH, DoubleBlockHalf.LOWER));
		f.set(3, 1, 6, door(Direction.SOUTH, DoubleBlockHalf.UPPER));
		BlockState roof = Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState();
		for (int k = 0; k <= 3; k++) {
			for (int x = -1; x <= 7; x++) {
				f.set(x, 4 + k, -1 + k, roof.setValue(StairBlock.FACING, Direction.SOUTH));
				f.set(x, 4 + k, 7 - k, roof.setValue(StairBlock.FACING, Direction.NORTH));
			}
		}
		for (int x = -1; x <= 7; x++) f.set(x, 7, 3, Blocks.DEEPSLATE_BRICKS);
		for (int gx : new int[]{0, 6}) {
			for (int z = 0; z <= 6; z++) f.set(gx, 4, z, Blocks.STONE_BRICKS);
			for (int z = 1; z <= 5; z++) f.set(gx, 5, z, Blocks.STONE_BRICKS);
			for (int z = 2; z <= 4; z++) f.set(gx, 6, z, Blocks.STONE_BRICKS);
		}
		// forge corner: furnaces under a stone chimney
		BlockState furnaceFace = Blocks.FURNACE.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, Direction.SOUTH)
				.setValue(AbstractFurnaceBlock.LIT, true);
		f.set(1, 0, 1, furnaceFace);
		f.set(2, 0, 1, Blocks.BLAST_FURNACE.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, Direction.SOUTH)
				.setValue(AbstractFurnaceBlock.LIT, true));
		f.set(3, 0, 1, Blocks.SMITHING_TABLE);
		f.set(4, 0, 1, Blocks.GRINDSTONE.defaultBlockState()
				.setValue(GrindstoneBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR)
				.setValue(GrindstoneBlock.FACING, Direction.SOUTH));
		f.set(5, 0, 1, Blocks.ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, Direction.EAST));
		f.set(1, 0, 2, Blocks.LAVA_CAULDRON);
		f.set(5, 0, 2, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
		f.set(1, 0, 5, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		f.set(5, 0, 5, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
		f.set(3, 3, 3, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		f.set(1, 1, 1, Blocks.LANTERN);
		// weapon rack outside: a shield-bearing fence
		f.set(5, 0, 7, Blocks.OAK_FENCE);
		f.set(5, 1, 7, Blocks.OAK_FENCE);
		f.set(5, 2, 7, Blocks.LANTERN);
	}

	// ------------------------------------------------------------------ stable

	private void stable() {
		// paddock x48..60, z20..28, gate in the north fence
		for (int x = 48; x <= 60; x++) {
			if (x != 53 && x != 54) fence(x, 20);
			fence(x, 28);
		}
		for (int z = 21; z <= 27; z++) {
			fence(48, z);
			fence(60, z);
		}
		// open shed along the south side
		BlockState log = ModBlocks.MAPLE_LOG.defaultBlockState();
		for (int x : new int[]{49, 53, 57}) {
			for (int z : new int[]{26, 27}) {
				if (x == 53 && z == 26) continue;
				for (int y = 0; y <= 2; y++) set(x, y, z, log);
			}
		}
		for (int x = 49; x <= 57; x++) {
			for (int z = 25; z <= 27; z++) set(x, 3, z, Blocks.SPRUCE_SLAB);
		}
		for (int x : new int[]{50, 51, 55, 56}) set(x, 0, 27, Blocks.HAY_BLOCK);
		set(52, 0, 27, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
		set(54, 0, 27, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
		set(51, 2, 26, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		set(56, 2, 26, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		set(53, 1, 20, Blocks.LANTERN);
	}

	// ------------------------------------------------------------------ farm

	/**
	 * One big open field of crops with no fences: rows of wheat, carrots and potatoes, with little
	 * water squares every nine blocks so all the soil stays wet. Lies south of the cottages.
	 */
	private void field() {
		final int x0 = 41, x1 = 85, z0 = 32, z1 = 47;
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				boolean water = (x - 45) % 9 == 0 && (z - 36) % 9 == 0;
				if (water) {
					set(x, -1, z, Blocks.WATER);
					continue;
				}
				set(x, -1, z, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
				Block crop = switch (((x - x0) / 3 + (z - z0) / 4) % 3) {
					case 0 -> Blocks.WHEAT;
					case 1 -> Blocks.CARROTS;
					default -> Blocks.POTATOES;
				};
				int age = rand.nextInt(100) < 60 ? 7 : rand.nextInt(7);
				set(x, 0, z, crop.defaultBlockState().setValue(BlockStateProperties.AGE_7, age));
			}
		}
		// a couple of scarecrows and some hay
		for (int x : new int[]{49, 67}) {
			set(x, 0, z0 - 1, Blocks.OAK_FENCE);
			set(x, 1, z0 - 1, Blocks.HAY_BLOCK);
			set(x, 2, z0 - 1, Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(CarvedPumpkinBlock.FACING, Direction.SOUTH));
		}
		set(x0 - 1, 0, 40, Blocks.HAY_BLOCK);
		set(x0 - 1, 0, 41, Blocks.HAY_BLOCK);
		set(x1 + 1, 0, 40, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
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
		fenceCells.add(new int[]{x + sx, z + sz});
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
		// a pantry chest (food in, harvest out), a campfire for the cooks and a little wash pool out front
		f.set(1, 0, 3, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST));
		BlockPos pantry = f.world(1, 0, 3);
		if (clip.isInside(pantry)) RandomizableContainer.setBlockEntityLootTable(level, rand, pantry, LARDER_LOOT);
		f.set(4, 0, 8, Blocks.CAMPFIRE);
		f.set(5, -1, 8, Blocks.WATER);
		f.set(6, -1, 8, Blocks.WATER);
		// porch lantern post beside the door
		f.set(1, 0, 7, Blocks.OAK_FENCE);
		f.set(1, 1, 7, Blocks.OAK_FENCE);
		f.set(1, 2, 7, Blocks.LANTERN);
		f.set(5, 0, 7, Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
	}

	// ------------------------------------------------------------------ noble manor

	/**
	 * A grand two-storey manor for a noble family (11 x 9, door in the north wall): polished stone base,
	 * quartz walls, dark oak frame, a slate-dark roof, a dining hall downstairs and bedchambers upstairs.
	 */
	private void manor(int fx, int fz, Block roofStairs, Block bedA, Block bedB) {
		BlockState base = Blocks.POLISHED_ANDESITE.defaultBlockState();
		BlockState wall = Blocks.QUARTZ_BRICKS.defaultBlockState();
		BlockState frame = Blocks.DARK_OAK_LOG.defaultBlockState();
		BlockState glass = Blocks.GLASS_PANE.defaultBlockState();
		BlockState floor2 = Blocks.DARK_OAK_PLANKS.defaultBlockState();
		for (int x = 0; x <= 10; x++) {
			for (int z = 0; z <= 8; z++) {
				set(fx + x, -1, fz + z, Blocks.STONE_BRICKS);
				boolean edge = x == 0 || x == 10 || z == 0 || z == 8;
				boolean corner = (x == 0 || x == 10) && (z == 0 || z == 8);
				boolean pillar = corner || (z == 0 || z == 8) && (x == 3 || x == 7) || (x == 0 || x == 10) && z == 4;
				if (!edge) {
					set(fx + x, 4, fz + z, floor2); // upstairs floor
					continue;
				}
				for (int y = 0; y <= 7; y++) {
					if (y == 4) set(fx + x, y, fz + z, frame);
					else if (pillar) set(fx + x, y, fz + z, frame);
					else if (y == 0) set(fx + x, y, fz + z, base);
					else set(fx + x, y, fz + z, wall);
				}
			}
		}
		// tall windows (two high) on both storeys
		int[][] windows = {{2, 0}, {8, 0}, {2, 8}, {5, 8}, {8, 8}, {0, 2}, {0, 6}, {10, 6}};
		for (int[] w : windows) {
			for (int y : new int[]{1, 2, 5, 6}) set(fx + w[0], y, fz + w[1], glass);
		}
		// front door (north wall), dark oak, with a lamp post either side
		BlockState door = Blocks.DARK_OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH)
				.setValue(DoorBlock.HINGE, DoorHingeSide.LEFT).setValue(DoorBlock.OPEN, false);
		set(fx + 5, 0, fz, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
		set(fx + 5, 1, fz, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
		set(fx + 5, 2, fz, Blocks.CHISELED_QUARTZ_BLOCK);
		set(fx + 5, 3, fz, Blocks.CHISELED_QUARTZ_BLOCK);
		for (int dx : new int[]{2, 8}) {
			set(fx + dx, 0, fz - 1, Blocks.STONE_BRICK_WALL);
			set(fx + dx, 1, fz - 1, Blocks.STONE_BRICK_WALL);
			set(fx + dx, 2, fz - 1, Blocks.LANTERN);
		}
		// front steps
		set(fx + 4, -1, fz - 1, Blocks.STONE_BRICKS);
		set(fx + 5, -1, fz - 1, Blocks.STONE_BRICKS);
		set(fx + 6, -1, fz - 1, Blocks.STONE_BRICKS);
		pathAt(fx + 5, fz - 2);
		// roof: dark slate stairs, ridge along x
		BlockState ridge = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState();
		for (int k = 0; k <= 4; k++) {
			for (int x = -1; x <= 11; x++) {
				set(fx + x, 8 + k, fz - 1 + k, roofStairs.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
				set(fx + x, 8 + k, fz + 9 - k, roofStairs.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
			}
		}
		for (int x = -1; x <= 11; x++) set(fx + x, 12, fz + 4, ridge);
		for (int gx : new int[]{0, 10}) {
			for (int k = 0; k <= 3; k++) {
				for (int z = k; z <= 8 - k; z++) set(fx + gx, 8 + k, fz + z, wall);
			}
		}
		// ---- ground floor: a dining hall with a long table, chairs, a hearth and a bookshelf wall
		for (int x = 2; x <= 8; x++) {
			for (int z = 2; z <= 6; z++) set(fx + x, 0, fz + z, Blocks.PURPLE_CARPET);
		}
		for (int x = 3; x <= 7; x++) {
			set(fx + x, 0, fz + 4, Blocks.DARK_OAK_FENCE);
			set(fx + x, 1, fz + 4, Blocks.DARK_OAK_PRESSURE_PLATE);
			set(fx + x, 0, fz + 3, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
			set(fx + x, 0, fz + 5, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
		}
		for (int x : new int[]{3, 5, 7}) set(fx + x, 3, fz + 4, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		for (int x = 1; x <= 4; x++) {
			set(fx + x, 0, fz + 7, Blocks.BOOKSHELF);
			set(fx + x, 1, fz + 7, Blocks.BOOKSHELF);
			set(fx + x, 2, fz + 7, Blocks.BOOKSHELF);
		}
		set(fx + 9, 0, fz + 5, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		set(fx + 9, 0, fz + 6, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST));
		BlockPos pantry = at(fx + 9, 0, fz + 6);
		if (clip.isInside(pantry)) RandomizableContainer.setBlockEntityLootTable(level, rand, pantry, LARDER_LOOT);
		// two little ornamental pools in the front garden (the family wash here)
		set(fx + 3, -1, fz - 2, Blocks.WATER);
		set(fx + 7, -1, fz - 2, Blocks.WATER);
		set(fx + 8, 0, fz + 7, Blocks.SMOKER.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, Direction.NORTH));
		set(fx + 7, 0, fz + 7, Blocks.CRAFTING_TABLE);
		set(fx + 1, 0, fz + 1, Blocks.POTTED_AZURE_BLUET);
		set(fx + 9, 0, fz + 1, Blocks.POTTED_ALLIUM);
		// ladder up to the bedchambers (opening in the floor over the ladder)
		set(fx + 9, 4, fz + 2, Blocks.AIR);
		for (int y = 0; y <= 4; y++) {
			set(fx + 9, y, fz + 2, Blocks.LADDER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
		}
		set(fx + 10, 4, fz + 2, frame);
		// ---- upstairs: two grand beds, a wardrobe wall, a rug and a chandelier
		for (int i = 0; i < 2; i++) {
			Block bed = i == 0 ? bedA : bedB;
			int bx = 2 + i * 2;
			set(fx + bx, 5, fz + 1, bed.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.FOOT));
			set(fx + bx, 5, fz + 2, bed.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.HEAD));
		}
		for (int x = 2; x <= 8; x++) {
			for (int z = 3; z <= 6; z++) set(fx + x, 5, fz + z, Blocks.RED_CARPET);
		}
		for (int x = 6; x <= 9; x++) {
			set(fx + x, 5, fz + 7, Blocks.BOOKSHELF);
			set(fx + x, 6, fz + 7, Blocks.BOOKSHELF);
		}
		set(fx + 8, 7, fz + 4, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		set(fx + 2, 7, fz + 4, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		// ---- small formal garden in front: hedge corners and flower pots
		BlockState hedge = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
		for (int dx : new int[]{0, 1, 9, 10}) set(fx + dx, 0, fz - 1, hedge);
		for (int dx : new int[]{0, 10}) set(fx + dx, 0, fz - 2, hedge);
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

	// ------------------------------------------------------------------ decorations (so the village feels lived in)

	private static final Block[] WILDFLOWERS = {Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.ALLIUM,
			Blocks.AZURE_BLUET, Blocks.OXEYE_DAISY, Blocks.PINK_TULIP, Blocks.RED_TULIP, Blocks.LILY_OF_THE_VALLEY,
			Blocks.BLUE_ORCHID};

	private boolean freeGrass(int x, int z) {
		return x >= 0 && z >= 0 && x < SIZE_X && z < DEPTH && get(x, -1, z).is(Blocks.GRASS_BLOCK) && get(x, 0, z).isAir();
	}

	private void flowerBed(int x0, int z0, int x1, int z1) {
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				if (freeGrass(x, z) && rand.nextInt(100) < 65) set(x, 0, z, WILDFLOWERS[rand.nextInt(WILDFLOWERS.length)]);
			}
		}
	}

	/** A small village well: stone rim, water, four posts and a little roof with a lantern. */
	private void well(int cx, int cz) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				set(cx + dx, -1, cz + dz, Blocks.COBBLESTONE);
				boolean corner = Math.abs(dx) == 1 && Math.abs(dz) == 1;
				if (dx == 0 && dz == 0) {
					set(cx, -1, cz, Blocks.WATER);
				} else if (corner) {
					for (int y = 0; y <= 2; y++) set(cx + dx, y, cz + dz, Blocks.OAK_FENCE);
				} else {
					set(cx + dx, 0, cz + dz, Blocks.COBBLESTONE_SLAB);
				}
				set(cx + dx, 3, cz + dz, Blocks.SPRUCE_SLAB);
			}
		}
		set(cx, 2, cz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
	}

	/** A little market stall: striped awning, counter and wares. */
	private void stall(int x, int z, Block wool1, Block wool2) {
		for (int dx = 0; dx <= 2; dx += 2) {
			for (int dz = 0; dz <= 1; dz++) {
				for (int y = 0; y <= 2; y++) set(x + dx, y, z + dz, Blocks.OAK_FENCE);
			}
		}
		for (int dx = 0; dx <= 2; dx++) {
			for (int dz = 0; dz <= 1; dz++) set(x + dx, 3, z + dz, (dx + dz) % 2 == 0 ? wool1 : wool2);
		}
		Block[] wares = {Blocks.HAY_BLOCK, Blocks.MELON, Blocks.PUMPKIN, Blocks.BARREL};
		set(x + 1, 0, z, wares[rand.nextInt(wares.length)]);
		set(x + 1, 0, z + 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		set(x + 1, 1, z + 1, Blocks.POTTED_CORNFLOWER);
		set(x + 1, 2, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
	}

	/** A small maple tree with its leaves set to persist (so it never decays away). */
	private void tree(int x, int z) {
		if (!freeGrass(x, z)) return;
		BlockState leaves = ModBlocks.MAPLE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
		for (int y = 0; y <= 4; y++) set(x, y, z, ModBlocks.MAPLE_LOG);
		for (int y = 3; y <= 6; y++) {
			int r = y <= 4 ? 2 : (y == 5 ? 1 : 0);
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (r == 2 && Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
					if (dx == 0 && dz == 0 && y <= 4) continue;
					if (get(x + dx, y, z + dz).isAir()) set(x + dx, y, z + dz, leaves);
				}
			}
		}
	}

	private void decorations() {
		// the civic centre
		well(3, 12);
		stall(2, 17, Blocks.YELLOW_WOOL, Blocks.WHITE_WOOL);
		flowerBed(9, 3, 11, 8);
		flowerBed(9, 20, 11, 21);
		flowerBed(1, 5, 4, 9);
		flowerBed(20, 3, 28, 8);          // the village green where the old little farm used to be
		flowerBed(24, 29, 31, 30);
		for (int[] t : new int[][]{{4, 8}, {27, 10}, {4, 22}, {20, 29}, {25, 5}, {27, 9}, {3, 4}, {3, 26}}) {
			tree(t[0], t[1]);
		}
		// market stalls along the main street
		stall(47, 17, Blocks.RED_WOOL, Blocks.WHITE_WOOL);
		stall(64, 11, Blocks.BLUE_WOOL, Blocks.WHITE_WOOL);
		stall(84, 17, Blocks.GREEN_WOOL, Blocks.WHITE_WOOL);
		// gardens in front of every cottage, and trees in the gaps between them
		for (int i = 0; i < HOUSES.length; i++) {
			int fx = (Integer) HOUSES[i][0];
			if (i < 4) {
				flowerBed(fx, 11, fx + 2, 12);
				flowerBed(fx + 4, 11, fx + 6, 12);
				tree(fx + 11, 5);
				if (fx + 13 < 100) tree(fx + 13, 9);
			} else {
				flowerBed(fx, 18, fx + 2, 19);
				flowerBed(fx + 4, 18, fx + 6, 19);
				tree(fx + 11, 26);
				if (fx + 13 < 100) tree(fx + 13, 21);
			}
		}
		// the east end (moved east like the buildings)
		sx = EAST;
		flowerBed(56, 11, 61, 12);
		flowerBed(48, 29, 56, 30);
		for (int[] t : new int[][]{{46, 10}, {60, 13}, {47, 20}}) tree(t[0], t[1]);
		sx = 0;
		// a few trees round the edge of the field and the manors
		for (int[] t : new int[][]{{39, 36}, {39, 44}, {87, 36}, {87, 44}, {50, 50}, {70, 50}}) tree(t[0], t[1]);
	}

	/** Sheep and cows for the village, in a pen of their own south of the cottages. */
	private void sheepPen() {
		for (int x = 9; x <= 14; x++) {
			if (x != 11 && x != 12) fence(x, 23);
			fence(x, 28);
		}
		for (int z = 24; z <= 27; z++) {
			fence(9, z);
			fence(14, z);
		}
		set(13, 0, 27, Blocks.HAY_BLOCK);
		set(10, 0, 27, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
		set(9, 1, 23, Blocks.LANTERN);
	}

	/** A few lamp posts along the long east-west road. */
	private void lamps() {
		for (int x : new int[]{3, 29, 33, 45, 57, 69, 81, 93}) {
			set(x, 0, 14, Blocks.OAK_FENCE);
			set(x, 1, 14, Blocks.OAK_FENCE);
			set(x, 2, 14, Blocks.LANTERN);
		}
		// a lamp every so often down the lanes to the field and manors
		for (int z : new int[]{20, 26, 30}) {
			for (int x : new int[]{44, 46, 99, 101}) {
				set(x, 0, z, Blocks.OAK_FENCE);
				set(x, 1, z, Blocks.LANTERN);
			}
		}
	}

	private void spawnFolk() {
		Frame[] c = new Frame[HOUSES.length];
		for (int i = 0; i < c.length; i++) c[i] = houseFrame(i);
		// north row, west to east: the grandparents (with two little ones), then three young couples
		spawn(Job.ELDER, c[0].world(3, 0, 3), false);
		spawn(Job.ELDER, c[0].world(4, 0, 4), true);
		spawnKid(c[0].world(3, 0, 4), false);
		spawnKid(c[0].world(4, 0, 3), true);
		spawn(Job.WOODCUTTER, c[1].world(3, 0, 3), false);
		spawn(Job.COOK, c[1].world(4, 0, 4), true);
		spawn(Job.WOODCUTTER, c[2].world(3, 0, 3), false);
		spawn(Job.COOK, c[2].world(4, 0, 4), true);
		spawn(Job.COOK, c[3].world(3, 0, 3), false);
		spawn(Job.HUNTER, c[3].world(4, 0, 4), true);
		// south row, west to east: the gardeners live nearest the big field
		spawn(Job.COOK, c[4].world(3, 0, 3), false);
		spawn(Job.FARMER, c[4].world(4, 0, 4), true);
		spawn(Job.FARMER, c[5].world(3, 0, 3), false);
		spawn(Job.HUNTER, c[5].world(4, 0, 4), true);
		spawn(Job.FARMER, c[6].world(3, 0, 3), false);
		spawn(Job.WOODCUTTER, c[6].world(4, 0, 4), true);
		spawn(Job.HUNTER, c[7].world(3, 0, 3), false);
		spawn(Job.WOODCUTTER, c[7].world(4, 0, 4), true);
		// a gardener who works the field edge
		spawn(Job.FARMER, at(60, 0, 30), false);
		// somebody is lurking just outside the south edge, watching the village (and whoever walks in)
		spawn(Job.STALKER, at(12, 0, 29), false);
		// knights: one by the plaza, one on the main street
		spawn(Job.KNIGHT, at(21, 0, 12), false);
		spawn(Job.KNIGHT, at(60, 0, 17), false);
		// the great hall's own cooks, and three cave miners who bunk in the hall and walk down the mine together
		spawn(Job.COOK, at(13, 0, 14), false);
		spawn(Job.COOK, at(17, 0, 14), true);
		spawnMiner(at(15, 0, 13), false);
		spawnMiner(at(14, 0, 13), false);
		spawnMiner(at(16, 0, 13), true);
		// the east end: tower guard, smiths and the stable hand
		sx = EAST;
		spawn(Job.KNIGHT, at(58, 0, 6), false);
		spawn(Job.BLACKSMITH, at(52, 0, 14), false);
		spawn(Job.BLACKSMITH, at(53, 0, 15), true);
		spawn(Job.FARMER, at(53, 0, 23), true);
		spawnAnimal(EntityType.HORSE, at(51, 0, 24));
		spawnAnimal(EntityType.HORSE, at(56, 0, 25));
		sx = 0;
		// the two noble families
		// family A (the first manor): father, mother, a son and a daughter
		spawnNoble(at(MANOR_A_X + 4, 0, MANOR_Z + 4), false, 0, false);
		spawnNoble(at(MANOR_A_X + 6, 0, MANOR_Z + 4), true, 1, false);
		spawnNoble(at(MANOR_A_X + 3, 0, MANOR_Z + 6), false, 2, true);
		spawnNoble(at(MANOR_A_X + 7, 0, MANOR_Z + 6), true, 3, true);
		// family B (the second manor): father, mother and a daughter
		spawnNoble(at(MANOR_B_X + 4, 0, MANOR_Z + 4), false, 4, false);
		spawnNoble(at(MANOR_B_X + 6, 0, MANOR_Z + 4), true, 5, false);
		spawnNoble(at(MANOR_B_X + 5, 0, MANOR_Z + 6), true, 6, true);
		// farm animals
		spawnAnimal(EntityType.SHEEP, at(10, 0, 25));
		spawnAnimal(EntityType.SHEEP, at(12, 0, 26));
		spawnAnimal(EntityType.SHEEP, at(13, 0, 25));
		spawnAnimal(EntityType.COW, at(11, 0, 27));
		spawnAnimal(EntityType.COW, at(12, 0, 24));
		spawnAnimal(EntityType.CHICKEN, at(10, 0, 15));
		spawnAnimal(EntityType.CHICKEN, at(11, 0, 16));
		spawnAnimal(EntityType.CHICKEN, at(31, 0, 11));
		spawnAnimal(EntityType.CHICKEN, at(30, 0, 12));
		spawnPig(at(19, 0, 25));
		spawnPig(at(21, 0, 24));
		spawnPig(at(20, 0, 26));
	}

	// ------------------------------------------------------------------ the village mine

	/** A miners' hut south of the village, a long stair down, and a lantern-lit ore chamber underneath. */
	private void mine() {
		// flatten the hut yard (the village flattening only covers the first 31 rows)
		for (int x = 11; x <= 31; x++) {
			for (int z = 31; z <= 41; z++) {
				if (!inClip(x, z)) continue;
				for (int y = 0; y <= 8; y++) {
					if (!get(x, y, z).isAir()) set(x, y, z, Blocks.AIR);
				}
				set(x, -1, z, Blocks.GRASS_BLOCK);
				for (int y = -2; y >= -9; y--) {
					BlockState st = get(x, y, z);
					boolean hollow = st.isAir() || !st.getFluidState().isEmpty() || st.is(BlockTags.LEAVES)
							|| st.is(BlockTags.REPLACEABLE) || st.is(BlockTags.LOGS);
					if (!hollow) break;
					set(x, y, z, Blocks.DIRT);
				}
			}
		}
		// a path from the village road down to the hut door
		for (int z = 16; z <= 31; z++) {
			if (get(25, -1, z).is(Blocks.GRASS_BLOCK)) set(25, -1, z, Blocks.DIRT_PATH);
		}
		hut();
		pond();
		// upper level, lower level, side tunnels (built before the stairs so the stairs can cut through)
		cavern(13, 37, -16, -9, 52, 70, false);
		cavern(13, 37, -30, -23, 52, 70, true);
		furnishUpper();
		furnishLower();
		tunnel(3, 13, 57, -16, false, true);
		tunnel(3, 13, 66, -16, false, false);
		tunnel(37, 47, 57, -16, false, false);
		tunnel(37, 47, 66, -16, false, true);
		tunnel(3, 13, 57, -30, true, false);
		tunnel(37, 47, 66, -30, true, true);
		stairs();
		ramp();
	}

	/** A little washing pond at the edge of the hut yard, where grubby villagers can take a quick dip. */
	private void pond() {
		for (int x = 14; x <= 18; x++) {
			for (int z = 34; z <= 36; z++) set(x, -1, z, Blocks.WATER);
		}
		for (int x = 13; x <= 19; x++) {
			for (int z = 33; z <= 37; z++) {
				boolean edge = x == 13 || x == 19 || z == 33 || z == 37;
				if (edge && ((x + z) % 2 == 0)) set(x, -1, z, Blocks.STONE_BRICKS);
			}
		}
		set(15, 0, 35, Blocks.LILY_PAD);
		set(13, 0, 32, Blocks.SPRUCE_FENCE);
		set(13, 1, 32, Blocks.LANTERN);
		set(19, 0, 32, Blocks.SPRUCE_FENCE);
		set(19, 1, 32, Blocks.LANTERN);
	}

	private void hut() {
		for (int x = 22; x <= 28; x++) {
			for (int z = 32; z <= 38; z++) {
				set(x, -1, z, Blocks.STONE_BRICKS);
				boolean edge = x == 22 || x == 28 || z == 32 || z == 38;
				boolean corner = (x == 22 || x == 28) && (z == 32 || z == 38);
				for (int y = 0; y <= 2; y++) {
					if (corner) set(x, y, z, Blocks.SPRUCE_LOG);
					else if (edge) set(x, y, z, y == 1 && (x + z) % 2 == 0 ? Blocks.GLASS_PANE : Blocks.SPRUCE_PLANKS);
					else set(x, y, z, Blocks.AIR);
				}
				set(x, 3, z, Blocks.STONE_BRICK_SLAB);
			}
		}
		// doorways north (village side) and south (stairs side)
		for (int y = 0; y <= 1; y++) {
			set(25, y, 32, Blocks.AIR);
			set(25, y, 38, Blocks.AIR);
		}
		set(25, 2, 32, Blocks.SPRUCE_PLANKS);
		set(25, 2, 38, Blocks.SPRUCE_PLANKS);
		// supplies
		set(23, 0, 33, Blocks.BARREL);
		set(24, 0, 33, Blocks.BARREL);
		set(27, 0, 33, Blocks.CHEST);
		set(23, 0, 37, Blocks.CRAFTING_TABLE);
		set(27, 0, 37, Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
		set(26, 0, 37, Blocks.BLAST_FURNACE.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, Direction.NORTH));
		set(23, 0, 34, Blocks.BARREL);
		set(23, 0, 35, Blocks.BARREL);
		set(27, 0, 34, Blocks.BARREL);
		set(24, 0, 37, Blocks.SPRUCE_FENCE);
		set(24, 1, 37, Blocks.LANTERN);
		set(25, 2, 35, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
		// a lantern beside each doorway and a signpost-ish fence by the road
		set(24, 0, 31, Blocks.SPRUCE_FENCE);
		set(24, 1, 31, Blocks.LANTERN);
		set(26, 0, 31, Blocks.SPRUCE_FENCE);
		set(26, 1, 31, Blocks.LANTERN);
	}

	private void stairs() {
		BlockState step = Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
		for (int i = 0; i <= 13; i++) {
			int z = 39 + i;
			int y = -1 - i;
			for (int x = 23; x <= 27; x++) {
				boolean wall = x == 23 || x == 27;
				for (int h = 1; h <= 3; h++) set(x, y + h, z, wall ? Blocks.STONE_BRICKS : Blocks.AIR);
				set(x, y, z, wall ? Blocks.STONE_BRICKS.defaultBlockState() : step);
				if (wall) {
					for (int d = 1; d <= 2; d++) {
						if (get(x, y - d, z).isAir()) set(x, y - d, z, Blocks.STONE_BRICKS);
					}
				}
				if (!wall && i >= 5) set(x, y + 4, z, Blocks.STONE_BRICKS);
			}
			if (i >= 3 && i % 4 == 3) set(24, y + 3, z, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
			// under-step support
			for (int x = 24; x <= 26; x++) {
				if (get(x, y - 1, z).isAir()) set(x, y - 1, z, Blocks.STONE_BRICKS);
			}
		}
		// the stairs finish inside the chamber wall: open it up
		for (int x = 24; x <= 26; x++) {
			for (int y = -13; y <= -10; y++) set(x, y, 52, Blocks.AIR);
		}
	}

	/** A sealed stone cavern (shell box x0..x1, y0..y1, z0..z1) with an air interior and ore in its walls. */
	private void cavern(int x0, int x1, int y0, int y1, int z0, int z1, boolean deep) {
		BlockState filler = deep ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.STONE.defaultBlockState();
		BlockState accent = deep ? Blocks.TUFF.defaultBlockState() : Blocks.ANDESITE.defaultBlockState();
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				if (!inClip(x, z)) continue;
				for (int y = y0; y <= y1; y++) {
					boolean inside = x > x0 && x < x1 && z > z0 && z < z1 && y > y0 && y < y1;
					if (inside) {
						set(x, y, z, y == y0 + 1 ? Blocks.GRAVEL.defaultBlockState() : Blocks.AIR.defaultBlockState());
						continue;
					}
					// ore: richer in the layer that faces the open cavern, where it can be reached
					int roll = rand.nextInt(100);
					boolean facing = (x == x0 || x == x1 || z == z0 || z == z1) && y > y0 && y < y1;
					if (facing && roll < (deep ? 18 : 14)) set(x, y, z, MineGoal.randomOre(rand.nextInt(100), deep));
					else if (roll < 3) set(x, y, z, MineGoal.randomOre(rand.nextInt(100), deep));
					else set(x, y, z, roll > 90 ? accent : filler);
				}
			}
		}
	}

	private BlockState hangingLantern() {
		return Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true);
	}

	private void furnishUpper() {
		// pillars with lanterns
		int[][] pillars = {{19, 58}, {31, 58}, {19, 65}, {31, 65}};
		for (int[] p : pillars) {
			for (int y = -14; y <= -11; y++) set(p[0], y, p[1], Blocks.STONE_BRICKS);
			set(p[0] + 1, -14, p[1], Blocks.LANTERN);
		}
		for (int x = 15; x <= 35; x += 4) {
			set(x, -10, 54, hangingLantern());
			set(x, -10, 68, hangingLantern());
		}
		// timber supports: log posts either side and a stripped-log beam across the ceiling
		BlockState beam = Blocks.STRIPPED_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
		for (int z : new int[]{60, 63}) {
			for (int x = 14; x <= 36; x++) set(x, -10, z, beam);
			for (int y = -14; y <= -11; y++) {
				set(14, y, z, Blocks.OAK_LOG);
				set(36, y, z, Blocks.OAK_LOG);
			}
			set(25, -11, z, hangingLantern());
		}
		// ore boulders on the floor
		for (int i = 0; i < 14; i++) {
			int bx = 15 + rand.nextInt(17);
			int bz = 55 + rand.nextInt(13);
			if (Math.abs(bx - 25) < 3 && bz < 58) continue; // keep the arrival area clear
			if (bx >= 27 && bx <= 29) continue;             // and the rail line
			set(bx, -14, bz, MineGoal.randomOre(rand.nextInt(100), false));
			if (rand.nextBoolean()) set(bx, -13, bz, Blocks.STONE);
		}
		// a rail line down the middle with a cart waiting at the end
		for (int z = 56; z <= 67; z++) set(28, -14, z, Blocks.RAIL);
		set(28, -14, 67, Blocks.POWERED_RAIL.defaultBlockState());
		set(28, -14, 55, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
		BlockPos cartPos = at(28, -14, 62);
		if (clip.isInside(cartPos)) {
			net.minecraft.world.entity.Entity cart = EntityType.MINECART.create(level.getLevel());
			if (cart != null) {
				cart.moveTo(cartPos.getX() + 0.5, cartPos.getY(), cartPos.getZ() + 0.5, 0f, 0f);
				level.addFreshEntity(cart);
			}
		}
		// ore-sorting corner by the stairs
		set(22, -14, 54, Blocks.BARREL);
		set(23, -14, 54, Blocks.BARREL);
		set(22, -14, 55, Blocks.CRAFTING_TABLE);
		set(21, -14, 54, Blocks.BLAST_FURNACE.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, Direction.SOUTH));
		// bunks in the south-west corner so a long shift can be slept through
		for (int x = 15; x <= 17; x++) {
			Block bed = x == 16 ? Blocks.RED_BED : Blocks.BROWN_BED;
			set(x, -14, 62, bed.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.FOOT));
			set(x, -14, 63, bed.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.HEAD));
		}
		set(18, -14, 63, Blocks.BARREL);
		set(14, -14, 64, Blocks.LANTERN);
	}

	private void furnishLower() {
		int[][] pillars = {{19, 58}, {31, 58}, {19, 65}, {31, 65}};
		for (int[] p : pillars) {
			for (int y = -28; y <= -25; y++) set(p[0], y, p[1], Blocks.DEEPSLATE_BRICKS);
			set(p[0] + 1, -28, p[1], Blocks.LANTERN);
		}
		for (int x = 15; x <= 35; x += 4) {
			set(x, -24, 54, hangingLantern());
			set(x, -24, 68, hangingLantern());
			set(x, -24, 61, hangingLantern());
		}
		for (int i = 0; i < 16; i++) {
			int bx = 15 + rand.nextInt(17);
			int bz = 55 + rand.nextInt(13);
			if (Math.abs(bx - 25) < 3 && bz < 58) continue;
			set(bx, -28, bz, MineGoal.randomOre(rand.nextInt(100), true));
			if (rand.nextBoolean()) set(bx, -27, bz, Blocks.DEEPSLATE);
		}
	}

	/** A 3-wide, 3-high corridor with a 1-thick stone skin, joined to the cavern it leaves. */
	private void tunnel(int x0, int x1, int zc, int y0, boolean deep, boolean chest) {
		cavern(x0, x1, y0, y0 + 5, zc - 2, zc + 2, deep);
		boolean west = x0 < 13;
		int door = west ? 13 : 37;
		for (int z = zc - 1; z <= zc + 1; z++) {
			for (int y = y0 + 2; y <= y0 + 4; y++) set(door, y, z, Blocks.AIR);
		}
		int step = west ? 1 : -1;
		int start = west ? x0 + 1 : x1 - 1;
		for (int i = 4; i < 10; i += 5) set(west ? x0 + 1 + i : x1 - 1 - i, y0 + 4, zc, hangingLantern());
		// ore-rich dead end
		int endX = west ? x0 + 1 : x1 - 1;
		for (int z = zc - 1; z <= zc + 1; z++) {
			set(west ? x0 : x1, y0 + 3, z, MineGoal.randomOre(rand.nextInt(100), deep));
		}
		if (chest) {
			set(endX, y0 + 2, zc, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, west ? Direction.EAST : Direction.WEST));
			BlockPos cp = at(endX, y0 + 2, zc);
			if (clip.isInside(cp)) RandomizableContainer.setBlockEntityLootTable(level, rand, cp, MINE_LOOT);
		}
	}

	/** The ramp from the upper cavern down to the lower one (3 wide, enclosed once it goes below the floor). */
	private void ramp() {
		BlockState step = Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
		for (int i = 0; i <= 13; i++) {
			int z = 54 + i;
			int y = -15 - i;
			for (int x = 33; x <= 35; x++) {
				for (int h = 1; h <= 3; h++) set(x, y + h, z, Blocks.AIR);
				set(x, y, z, step);
				if (i >= 4) set(x, y + 4, z, Blocks.STONE_BRICKS);
				if (i >= 1 && get(x, y - 1, z).isAir()) set(x, y - 1, z, Blocks.STONE_BRICKS);
			}
			if (i >= 4) {
				for (int h = 0; h <= 3; h++) {
					set(32, y + h, z, Blocks.STONE_BRICKS);
					set(36, y + h, z, Blocks.STONE_BRICKS);
				}
			}
			if (i >= 6 && i % 4 == 2) set(34, y + 3, z, hangingLantern());
		}
	}

	private void spawnAnimal(EntityType<? extends net.minecraft.world.entity.animal.Animal> type, BlockPos pos) {
		if (!clip.isInside(pos)) return;
		net.minecraft.world.entity.animal.Animal a = type.create(level.getLevel());
		if (a == null) return;
		a.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, rand.nextFloat() * 360f, 0f);
		a.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
		a.setPersistenceRequired();
		level.addFreshEntityWithPassengers(a);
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
		e.setHall(at(15, 0, 15));
		e.setPersistenceRequired();
		level.addFreshEntityWithPassengers(e);
	}

	private void spawnMiner(BlockPos pos, boolean female) {
		if (!clip.isInside(pos)) return;
		HearthmanEntity e = ModEntities.HEARTHMAN.create(level.getLevel());
		if (e == null) return;
		e.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, rand.nextFloat() * 360f, 0f);
		e.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
		e.assignJob(Job.MINER, pos, female);
		e.setMine(at(25, 0, 31), at(25, 0, 39), at(25, -14, 53), at(25, -14, 60),
				at(34, -14, 54), at(34, -28, 68), at(25, -28, 60));
		e.setHall(at(15, 0, 15));
		e.setPersistenceRequired();
		level.addFreshEntityWithPassengers(e);
	}

	/** A noble with one of the hand-made skins (0..6); children are toddlers who grow up into nobles. */
	private void spawnNoble(BlockPos pos, boolean female, int skin, boolean child) {
		if (!clip.isInside(pos)) return;
		HearthmanEntity e = ModEntities.HEARTHMAN.create(level.getLevel());
		if (e == null) return;
		e.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, rand.nextFloat() * 360f, 0f);
		e.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
		if (child) e.assignKid(pos, female);
		else e.assignJob(Job.NOBLE, pos, female);
		e.setSkin(skin);
		e.setHall(at(15, 0, 15));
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
		e.setHall(at(15, 0, 15));
		e.setPersistenceRequired();
		level.addFreshEntityWithPassengers(e);
	}
}
