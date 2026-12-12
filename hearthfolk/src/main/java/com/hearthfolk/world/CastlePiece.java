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
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Castle Hearthhold: a moated stone castle with four round corner towers, a gatehouse,
 * a three-storey keep (throne hall, council library, royal bedchambers) and a busy courtyard.
 * Local coordinates run 0..44 on both axes from the north-west corner; y=0 is the first air layer
 * above the ground and y=-1 is the ground surface. The drawbridge and gate face east, towards the village.
 */
public class CastlePiece extends ScatteredFeaturePiece {
	public static final int SIZE = 45;
	/** Length of the dirt road that runs from the drawbridge east to the village. */
	public static final int TRAIL = 30;
	private static final ResourceKey<LootTable> TREASURE_LOOT =
			ResourceKey.create(Registries.LOOT_TABLE, HearthfolkMod.id("chests/shrine_offering"));

	private WorldGenLevel level;
	private BoundingBox clip;
	private RandomSource rand;
	private int ox, oy, oz;

	/** 0 = Maple Hollow, 1 = Maple Coast (sandstone and orange terracotta), 2 = Frostbloom Hollow (stone and dark oak). */
	private int variant;

	public CastlePiece(RandomSource random, int x, int z, int variant) {
		super(ModStructures.CASTLE_PIECE, x, 64, z, SIZE + TRAIL, 32, SIZE, Direction.NORTH);
		this.variant = variant;
	}

	public CastlePiece(CompoundTag tag) {
		super(ModStructures.CASTLE_PIECE, tag);
		this.variant = tag.getInt("Variant");
	}

	@Override
	protected void addAdditionalSaveData(net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext context, CompoundTag tag) {
		super.addAdditionalSaveData(context, tag);
		tag.putInt("Variant", variant);
	}

	private static final java.util.Map<Block, Block> COAST_SWAP = new java.util.HashMap<>();
	private static final java.util.Map<Block, Block> FROST_SWAP = new java.util.HashMap<>();

	static {
		java.util.Map<Block, Block> c = COAST_SWAP;
		c.put(Blocks.STONE_BRICKS, Blocks.CUT_SANDSTONE);
		c.put(Blocks.MOSSY_STONE_BRICKS, Blocks.SANDSTONE);
		c.put(Blocks.CRACKED_STONE_BRICKS, Blocks.SMOOTH_SANDSTONE);
		c.put(Blocks.STONE_BRICK_STAIRS, Blocks.SANDSTONE_STAIRS);
		c.put(Blocks.STONE_BRICK_SLAB, Blocks.CUT_SANDSTONE_SLAB);
		c.put(Blocks.STONE_BRICK_WALL, Blocks.SANDSTONE_WALL);
		c.put(Blocks.COBBLESTONE, Blocks.SANDSTONE);
		c.put(Blocks.DEEPSLATE_TILES, Blocks.ORANGE_TERRACOTTA);
		c.put(Blocks.DEEPSLATE_TILE_STAIRS, Blocks.RED_SANDSTONE_STAIRS);
		c.put(Blocks.BRICKS, Blocks.ORANGE_TERRACOTTA);
		c.put(Blocks.RED_WOOL, Blocks.ORANGE_WOOL);
		c.put(Blocks.RED_CARPET, Blocks.ORANGE_CARPET);
		c.put(Blocks.RED_WALL_BANNER, Blocks.ORANGE_WALL_BANNER);
		c.put(Blocks.SPRUCE_PLANKS, Blocks.BIRCH_PLANKS);
		c.put(Blocks.SPRUCE_STAIRS, Blocks.BIRCH_STAIRS);
		c.put(Blocks.SPRUCE_SLAB, Blocks.BIRCH_SLAB);
		c.put(Blocks.SPRUCE_DOOR, Blocks.BIRCH_DOOR);
		c.put(Blocks.DARK_OAK_PLANKS, Blocks.ACACIA_PLANKS);
		c.put(Blocks.DARK_OAK_SLAB, Blocks.ACACIA_SLAB);
		c.put(Blocks.OAK_FENCE, Blocks.BIRCH_FENCE);
		c.put(Blocks.GRASS_BLOCK, Blocks.SAND);
		c.put(Blocks.DIRT, Blocks.SAND);
		c.put(Blocks.DIRT_PATH, Blocks.ORANGE_TERRACOTTA);
		c.put(Blocks.COARSE_DIRT, Blocks.RED_SAND);
		c.put(Blocks.PODZOL, Blocks.ORANGE_TERRACOTTA);
		java.util.Map<Block, Block> f = FROST_SWAP;
		f.put(Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS);
		f.put(Blocks.SPRUCE_STAIRS, Blocks.DARK_OAK_STAIRS);
		f.put(Blocks.SPRUCE_SLAB, Blocks.DARK_OAK_SLAB);
		f.put(Blocks.SPRUCE_DOOR, Blocks.DARK_OAK_DOOR);
		f.put(Blocks.OAK_FENCE, Blocks.DARK_OAK_FENCE);
		f.put(Blocks.BRICKS, Blocks.DEEPSLATE_BRICKS);
		f.put(Blocks.COBBLESTONE, Blocks.COBBLED_DEEPSLATE);
		f.put(Blocks.RED_WOOL, Blocks.LIGHT_BLUE_WOOL);
		f.put(ModBlocks.MAPLE_LOG, Blocks.SPRUCE_LOG);
		f.put(ModBlocks.MAPLE_LEAVES, ModBlocks.FROST_MAPLE_LEAVES);
		f.put(Blocks.RED_CARPET, Blocks.BLUE_CARPET);
		f.put(Blocks.RED_WALL_BANNER, Blocks.LIGHT_BLUE_WALL_BANNER);
		f.put(Blocks.DEEPSLATE_TILES, Blocks.DARK_OAK_PLANKS);
		f.put(Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DARK_OAK_STAIRS);
	}

	/** Fairy Glen: a toadstool keep of pale mushroom stem with red caps for roofs. */
	private BlockState fairySkin(BlockState s) {
		Block b = s.getBlock();
		if (b == Blocks.STONE_BRICKS || b == Blocks.CRACKED_STONE_BRICKS) return Blocks.MUSHROOM_STEM.defaultBlockState();
		if (b == Blocks.MOSSY_STONE_BRICKS || b == Blocks.COBBLESTONE) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
		if (b == Blocks.DEEPSLATE_TILES || b == Blocks.DEEPSLATE_TILE_STAIRS || b == Blocks.BRICKS) return Blocks.RED_MUSHROOM_BLOCK.defaultBlockState();
		if (b == Blocks.SPRUCE_PLANKS) return Blocks.BIRCH_PLANKS.withPropertiesOf(s);
		if (b == Blocks.SPRUCE_STAIRS) return Blocks.BIRCH_STAIRS.withPropertiesOf(s);
		if (b == Blocks.OAK_FENCE) return Blocks.BIRCH_FENCE.withPropertiesOf(s);
		if (b == ModBlocks.MAPLE_LEAVES) return Blocks.FLOWERING_AZALEA_LEAVES.withPropertiesOf(s);
		return s;
	}

	private BlockState skin(BlockState s) {
		if (variant == 0) return s;
		if (variant == 3) return fairySkin(s);
		Block to = (variant == 1 ? COAST_SWAP : FROST_SWAP).get(s.getBlock());
		if (to == null) return s;
		return to.withPropertiesOf(s);
	}

	// ------------------------------------------------------------------ helpers

	private BlockPos at(int x, int y, int z) {
		return new BlockPos(ox + x, oy + y, oz + z);
	}

	private void set(int x, int y, int z, BlockState state) {
		BlockPos p = at(x, y, z);
		if (clip.isInside(p)) level.setBlock(p, skin(state), 2);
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

	private void box(int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++)
			for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++)
				for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) set(x, y, z, s);
	}

	private void box(int x0, int y0, int z0, int x1, int y1, int z1, Block b) {
		box(x0, y0, z0, x1, y1, z1, b.defaultBlockState());
	}

	private BlockState stone() {
		return switch (rand.nextInt(6)) {
			case 0 -> Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
			case 1 -> Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
			default -> Blocks.STONE_BRICKS.defaultBlockState();
		};
	}

	private static BlockState stairs(Block b, Direction facing) {
		return b.defaultBlockState().setValue(StairBlock.FACING, facing);
	}

	private static BlockState hang() {
		return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
	}

	private static BlockState door(Direction facing, DoubleBlockHalf half, DoorHingeSide hinge) {
		return Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, facing)
				.setValue(DoorBlock.HINGE, hinge).setValue(DoorBlock.OPEN, false).setValue(DoorBlock.HALF, half);
	}

	private void doorAt(int x, int y, int z, Direction facing, DoorHingeSide hinge) {
		set(x, y, z, door(facing, DoubleBlockHalf.LOWER, hinge));
		set(x, y + 1, z, door(facing, DoubleBlockHalf.UPPER, hinge));
		set(x, y + 2, z, Blocks.AIR);   // third block of headroom
	}

	private static BlockState banner(Direction facing) {
		return Blocks.RED_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, facing);
	}

	/** Distance from the outer edge of the castle square. */
	private static int edge(int x, int z) {
		return Math.min(Math.min(x, z), Math.min(SIZE - 1 - x, SIZE - 1 - z));
	}

	private void chest(int x, int y, int z, Direction facing, boolean loot) {
		set(x, y, z, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing));
		BlockPos p = at(x, y, z);
		if (loot && clip.isInside(p)) RandomizableContainer.setBlockEntityLootTable(level, rand, p, TREASURE_LOOT);
	}

	/** A solid stepped roof: stairs round the edge, full blocks inside and at the corners. */
	private void pyramid(int cx, int cz, int y0, int r0, Block full, Block stair) {
		for (int k = 0; k <= r0; k++) {
			int r = r0 - k;
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					boolean ex = Math.abs(dx) == r, ez = Math.abs(dz) == r;
					BlockState s;
					if (ex && ez) s = full.defaultBlockState();
					else if (ex) s = stairs(stair, dx < 0 ? Direction.EAST : Direction.WEST);
					else if (ez) s = stairs(stair, dz < 0 ? Direction.SOUTH : Direction.NORTH);
					else s = full.defaultBlockState();
					set(cx + dx, y0 + k, cz + dz, s);
				}
			}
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

		prepareGround();
		moat();
		curtainWall();
		gateTower();
		towers();
		keep();
		courtyard();
		trail();
		spawnFolk();
	}

	private void prepareGround() {
		for (int x = 0; x < SIZE; x++) {
			for (int z = 0; z < SIZE; z++) {
				if (!inClip(x, z)) continue;
				for (int y = 0; y <= 30; y++) {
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

	/** A stone-lined water moat two blocks wide, with a drawbridge on the east side. */
	private void moat() {
		for (int x = 0; x < SIZE; x++) {
			for (int z = 0; z < SIZE; z++) {
				int d = edge(x, z);
				if (d == 0) {
					set(x, -1, z, Blocks.STONE_BRICKS);
				} else if (d <= 2) {
					set(x, -3, z, Blocks.STONE_BRICKS);
					set(x, -2, z, Blocks.WATER);
					set(x, -1, z, Blocks.WATER);
				}
			}
		}
		// the drawbridge, with posts and lanterns
		for (int x = 42; x <= 44; x++) {
			for (int z = 21; z <= 23; z++) set(x, -1, z, Blocks.SPRUCE_PLANKS);
		}
		for (int z : new int[]{20, 24}) {
			for (int x : new int[]{42, 44}) {
				for (int y = -2; y <= -1; y++) set(x, y, z, Blocks.STONE_BRICKS);
				set(x, 0, z, Blocks.OAK_FENCE);
				set(x, 1, z, Blocks.OAK_FENCE);
				set(x, 2, z, Blocks.LANTERN);
			}
		}
		for (int z : new int[]{21, 23}) {
			for (int x : new int[]{42, 43, 44}) set(x, -1, z, Blocks.SPRUCE_PLANKS);
		}
	}

	private void found(int x, int z) {
		for (int y = -8; y <= -2; y++) set(x, y, z, Blocks.STONE_BRICKS);
	}

	/** The curtain wall: solid, with a parapet walk and crenellations. */
	private void curtainWall() {
		for (int x = 0; x < SIZE; x++) {
			for (int z = 0; z < SIZE; z++) {
				int d = edge(x, z);
				if (d < 3 || d > 5) continue;
				found(x, z);
				for (int y = -1; y <= 6; y++) set(x, y, z, y == 0 ? Blocks.COBBLESTONE.defaultBlockState() : stone());
				set(x, 7, z, d == 3 ? stone() : Blocks.STONE_BRICKS.defaultBlockState());
				if (d == 3 && (x + z) % 2 == 0) set(x, 8, z, Blocks.STONE_BRICKS);
				// arrow slits in the outer face
				if (d == 3 && (x + z) % 6 == 1 && x > 8 && x < 36 && z > 8 && z < 36) set(x, 4, z, Blocks.IRON_BARS);
				if (d == 3 && (x % 2 == 1 || z % 2 == 1) && ((x + z) % 8 == 3)) set(x, 3, z, Blocks.STONE_BRICK_SLAB);
			}
		}
		// inner stair flights up to the walkway (north and south walls)
		for (int zz : new int[]{6, 38}) {
			for (int i = 0; i <= 7; i++) {
				for (int y = 0; y < i; y++) set(12 + i, y, zz, Blocks.STONE_BRICKS);
				set(12 + i, i, zz, stairs(Blocks.STONE_BRICK_STAIRS, Direction.EAST));
			}
		}
		// torches along the walls
		for (int i = 10; i <= 34; i += 6) {
			for (int[] c : new int[][]{{i, 5}, {i, 39}, {5, i}}) set(c[0], 8, c[1], Blocks.LANTERN);
		}
		// banners on the outer face of every wall
		for (int i = 12; i <= 32; i += 10) {
			set(i, 5, 2, banner(Direction.NORTH));
			set(i, 5, 42, banner(Direction.SOUTH));
			set(2, 5, i, banner(Direction.WEST));
			if (i != 22) set(42, 5, i, banner(Direction.EAST));
		}
	}

	/** The gatehouse over the east gate: passage, portcullis, roof lookout. */
	private void gateTower() {
		box(37, 0, 17, 41, 11, 27, Blocks.STONE_BRICKS);
		for (int x = 37; x <= 41; x++) {
			for (int z = 17; z <= 27; z++) {
				for (int y = 0; y <= 10; y++) if (rand.nextInt(5) == 0) set(x, y, z, stone());
				found(x, z);
			}
		}
		// the roof: platform, crenels (leaving a gap where the ladder arrives)
		box(37, 11, 17, 41, 11, 27, Blocks.SPRUCE_PLANKS);
		for (int x = 37; x <= 41; x++) {
			for (int z = 17; z <= 27; z++) {
				boolean ring = x == 37 || x == 41 || z == 17 || z == 27;
				if (!ring) continue;
				if (x == 37 && z == 20) continue;
				if ((x + z) % 2 == 0) set(x, 12, z, Blocks.STONE_BRICKS);
			}
		}
		// the passage
		box(37, 0, 21, 41, 3, 23, Blocks.AIR);
		box(37, -1, 21, 41, -1, 23, Blocks.COBBLESTONE);
		for (int z = 21; z <= 23; z++) {
			set(41, 3, z, Blocks.IRON_BARS);        // raised portcullis
			set(41, 2, z, Blocks.IRON_BARS);
		}
		set(41, 3, 22, Blocks.IRON_BARS);
		set(39, 3, 22, hang());
		set(38, 3, 21, hang());
		set(38, 3, 23, hang());
		// the roof ladder on the courtyard face
		for (int y = 0; y <= 12; y++) set(36, y, 20, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
		set(36, 5, 23, banner(Direction.WEST));
		set(42, 6, 18, banner(Direction.EAST));
		set(42, 6, 26, banner(Direction.EAST));
		set(41, 5, 19, Blocks.IRON_BARS);
		set(41, 5, 25, Blocks.IRON_BARS);
		// flagpole on the gatehouse roof
		for (int y = 12; y <= 17; y++) set(39, y, 22, Blocks.OAK_FENCE);
		set(40, 17, 22, Blocks.RED_WOOL);
		set(40, 16, 22, Blocks.WHITE_WOOL);
		set(41, 17, 22, Blocks.RED_WOOL);
		set(41, 16, 22, Blocks.WHITE_WOOL);
		set(39, 18, 22, Blocks.LANTERN);
	}

	// ------------------------------------------------------------------ corner towers

	private static boolean inShape(int dx, int dz) {
		return Math.abs(dx) <= 4 && Math.abs(dz) <= 4 && Math.abs(dx) + Math.abs(dz) <= 6;
	}

	private void towers() {
		tower(4, 4);
		tower(40, 4);
		tower(4, 40);
		tower(40, 40);
	}

	private void tower(int cx, int cz) {
		int sx = cx < 22 ? 1 : -1;   // direction toward the middle of the castle
		int sz = cz < 22 ? 1 : -1;
		int ladderX = cx - 3 * sx;
		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				if (!inShape(dx, dz)) continue;
				int x = cx + dx, z = cz + dz;
				boolean wall = !(inShape(dx + 1, dz) && inShape(dx - 1, dz) && inShape(dx, dz + 1) && inShape(dx, dz - 1));
				found(x, z);
				if (wall) {
					for (int y = -1; y <= 18; y++) set(x, y, z, y == 0 ? Blocks.COBBLESTONE.defaultBlockState() : stone());
				} else {
					set(x, -1, z, Blocks.COBBLESTONE);
					for (int y = 0; y <= 18; y++) set(x, y, z, Blocks.AIR);
					boolean ladderCell = x == ladderX && z == cz;
					if (!ladderCell) {
						set(x, 7, z, Blocks.SPRUCE_PLANKS);
						set(x, 13, z, Blocks.SPRUCE_PLANKS);
					}
					set(x, 19, z, Blocks.DEEPSLATE_TILES);
				}
			}
		}
		set(cx - 4 * sx, 19, cz, Blocks.DEEPSLATE_TILES);
		// the tower's crown
		pyramid(cx, cz, 19, 5, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILE_STAIRS);
		for (int y = 24; y <= 28; y++) set(cx, y, cz, Blocks.OAK_FENCE);
		set(cx + 1, 28, cz, Blocks.RED_WOOL);
		set(cx + 2, 28, cz, Blocks.WHITE_WOOL);
		set(cx + 1, 27, cz, Blocks.RED_WOOL);
		set(cx + 2, 27, cz, Blocks.WHITE_WOOL);
		// ladder, lanterns, furniture
		Direction toward = sx > 0 ? Direction.EAST : Direction.WEST;
		for (int y = 0; y <= 13; y++) set(ladderX, y, cz, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, toward));
		set(cx, 6, cz, hang());
		set(cx, 12, cz, hang());
		set(cx, 18, cz, hang());
		set(cx + sx * 2, 0, cz + sz * 2, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		set(cx + sx * 2, 0, cz + sz * 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		set(cx + sx * 1, 0, cz + sz * 2, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, sz > 0 ? Direction.NORTH : Direction.SOUTH));
		set(cx + sx * 2, 8, cz, Blocks.BOOKSHELF);
		set(cx + sx * 2, 9, cz, Blocks.BOOKSHELF);
		set(cx, 8, cz + sz * 2, Blocks.CRAFTING_TABLE);
		for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) set(cx + dx, 8, cz + dz, Blocks.RED_CARPET);
		set(cx + sx * 2, 14, cz + sz * 2, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		// arrow slits looking out over the moat on each outward side
		for (int y : new int[]{4, 10, 16}) {
			set(cx - 4 * sx, y, cz, Blocks.IRON_BARS);
			set(cx, y, cz - 4 * sz, Blocks.IRON_BARS);
			set(cx - 4 * sx, y, cz - 2 * sz, Blocks.IRON_BARS);
			set(cx - 2 * sx, y, cz - 4 * sz, Blocks.IRON_BARS);
		}
		// doors onto the wall walk, and into the courtyard
		for (int y = 8; y <= 9; y++) {
			set(cx + 4 * sx, y, cz, Blocks.AIR);
			set(cx, y, cz + 4 * sz, Blocks.AIR);
		}
		doorAt(cx + 3 * sx, 0, cz + 3 * sz, sz > 0 ? Direction.SOUTH : Direction.NORTH, DoorHingeSide.LEFT);
	}

	// ------------------------------------------------------------------ the keep

	private void keep() {
		final int A = 14, B = 30;
		// floors
		for (int x = A; x <= B; x++) {
			for (int z = A; z <= B; z++) {
				found(x, z);
				set(x, -1, z, (x + z) % 2 == 0 ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS);
				set(x, 5, z, Blocks.DARK_OAK_PLANKS);
				set(x, 11, z, Blocks.DARK_OAK_PLANKS);
				set(x, 17, z, Blocks.STONE_BRICKS);
			}
		}
		// walls
		for (int x = A; x <= B; x++) {
			for (int z = A; z <= B; z++) {
				boolean edgeCell = x == A || x == B || z == A || z == B;
				if (!edgeCell) continue;
				int along = (x == A || x == B) ? z : x;
				boolean pillar = along == 14 || along == 18 || along == 26 || along == 30;
				boolean window = along == 16 || along == 20 || along == 24 || along == 28;
				for (int y = 0; y <= 17; y++) {
					BlockState s;
					if (pillar) s = ModBlocks.MAPLE_LOG.defaultBlockState();
					else if (y == 5 || y == 11 || y == 17) s = Blocks.DARK_OAK_PLANKS.defaultBlockState();
					else if (window && ((y >= 2 && y <= 3) || (y >= 8 && y <= 9) || (y >= 14 && y <= 15))) s = Blocks.GLASS.defaultBlockState();
					else s = stone();
					set(x, y, z, s);
				}
			}
		}
		// the great doors on the east face, with banners above
		doorAt(B, 0, 22, Direction.EAST, DoorHingeSide.LEFT);
		doorAt(B, 0, 23, Direction.EAST, DoorHingeSide.RIGHT);
		set(B + 1, 4, 22, banner(Direction.EAST));
		set(B + 1, 4, 23, banner(Direction.EAST));
		set(B + 1, 0, 21, Blocks.OAK_FENCE);
		set(B + 1, 1, 21, Blocks.OAK_FENCE);
		set(B + 1, 2, 21, Blocks.LANTERN);
		set(B + 1, 0, 24, Blocks.OAK_FENCE);
		set(B + 1, 1, 24, Blocks.OAK_FENCE);
		set(B + 1, 2, 24, Blocks.LANTERN);
		// roof: crenels, corner turrets, flag
		for (int x = A; x <= B; x++) {
			for (int z = A; z <= B; z++) {
				boolean ring = x == A || x == B || z == A || z == B;
				if (ring && (x + z) % 2 == 0) set(x, 18, z, Blocks.STONE_BRICKS);
			}
		}
		for (int[] t : new int[][]{{14, 14}, {28, 14}, {14, 28}, {28, 28}}) {
			for (int dx = 0; dx <= 2; dx++) {
				for (int dz = 0; dz <= 2; dz++) {
					boolean center = dx == 1 && dz == 1;
					for (int y = 18; y <= 21; y++) {
						if (center) set(t[0] + dx, y, t[1] + dz, y == 21 ? Blocks.DEEPSLATE_TILES : Blocks.AIR);
						else set(t[0] + dx, y, t[1] + dz, y == 20 && (dx + dz) % 2 == 1 ? Blocks.IRON_BARS.defaultBlockState() : stone());
					}
				}
			}
			pyramid(t[0] + 1, t[1] + 1, 22, 3, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILE_STAIRS);
		}
		for (int y = 18; y <= 25; y++) set(22, y, 22, Blocks.OAK_FENCE);
		for (int y = 24; y <= 25; y++) {
			set(23, y, 22, Blocks.RED_WOOL);
			set(24, y, 22, y == 25 ? Blocks.WHITE_WOOL.defaultBlockState() : Blocks.RED_WOOL.defaultBlockState());
		}
		set(22, 26, 22, Blocks.LANTERN);
		set(26, 18, 26, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));

		// stair flights up through the three floors
		flight(17, 0, 16);
		flight(22, 6, 28);
		flight(17, 12, 16);

		groundFloor();
		secondFloor();
		thirdFloor();
	}

	private void flight(int x0, int y0, int z) {
		for (int i = 0; i <= 4; i++) {
			set(x0 + i, y0 + 5, z, Blocks.AIR);
			set(x0 + i, y0 + 6, z, Blocks.AIR);
		}
		for (int i = 0; i <= 5; i++) set(x0 + i, y0 + i, z, stairs(Blocks.STONE_BRICK_STAIRS, Direction.EAST));
	}

	/** The throne hall. */
	private void groundFloor() {
		// the dais and throne
		box(15, 0, 19, 17, 0, 25, Blocks.STONE_BRICKS);
		for (int z = 20; z <= 24; z++) set(18, 0, z, stairs(Blocks.STONE_BRICK_STAIRS, Direction.WEST));
		set(15, 1, 22, stairs(Blocks.DARK_OAK_STAIRS, Direction.WEST));
		set(15, 1, 21, Blocks.DARK_OAK_SLAB);
		set(15, 1, 23, Blocks.DARK_OAK_SLAB);
		for (int z = 21; z <= 23; z++) set(15, 3, z, banner(Direction.EAST));
		BlockState candle = Blocks.RED_CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 3);
		for (int[] c : new int[][]{{15, 19}, {15, 25}, {17, 19}, {17, 25}}) set(c[0], 1, c[1], candle);
		// the red carpet from the doors to the dais
		for (int x = 19; x <= 29; x++) {
			set(x, 0, 22, Blocks.RED_CARPET);
			set(x, 0, 23, Blocks.RED_CARPET);
		}
		// pillars
		for (int[] p : new int[][]{{19, 18}, {19, 26}}) {
			for (int y = 0; y <= 4; y++) set(p[0], y, p[1], ModBlocks.MAPLE_LOG);
		}
		// feasting tables with benches
		for (int zt : new int[]{18, 26}) {
			for (int x = 23; x <= 28; x++) {
				set(x, 0, zt, Blocks.DARK_OAK_PLANKS);
				set(x, 0, zt - 1, stairs(Blocks.SPRUCE_STAIRS, Direction.NORTH));
				set(x, 0, zt + 1, stairs(Blocks.SPRUCE_STAIRS, Direction.SOUTH));
			}
			set(24, 1, zt, candle);
			set(27, 1, zt, candle);
			set(25, 1, zt, Blocks.POTTED_RED_TULIP);
			set(26, 1, zt, Blocks.POTTED_CORNFLOWER);
		}
		// two hearths
		for (int zh : new int[]{15, 29}) {
			for (int y = 0; y <= 1; y++) {
				set(25, y, zh, Blocks.BRICKS);
				set(27, y, zh, Blocks.BRICKS);
			}
			set(26, 2, zh, Blocks.BRICKS);
			set(25, 2, zh, Blocks.BRICKS);
			set(27, 2, zh, Blocks.BRICKS);
			set(26, 0, zh, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
		}
		// kitchen corner and storage
		set(29, 0, 16, Blocks.SMOKER.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, Direction.WEST));
		set(29, 0, 17, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		set(29, 0, 28, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		set(29, 0, 27, Blocks.CRAFTING_TABLE);
		chest(29, 0, 20, Direction.WEST, false);
		chest(29, 0, 25, Direction.WEST, false);
		// lights and banners
		for (int x : new int[]{18, 22, 28}) {
			for (int z : new int[]{19, 25}) set(x, 4, z, hang());
		}
		set(22, 4, 17, hang());
		set(22, 4, 27, hang());
		for (int x : new int[]{20, 22, 24}) {
			set(x, 3, 15, banner(Direction.SOUTH));
			set(x, 3, 29, banner(Direction.NORTH));
		}
	}

	/** The council library. */
	private void secondFloor() {
		for (int z = 17; z <= 28; z++) {
			for (int y = 6; y <= 8; y++) {
				if (z != 20 && z != 24 && z != 16 && z != 28) set(15, y, z, Blocks.BOOKSHELF);
				if (z != 22 && z != 23 && z != 20 && z != 24) set(29, y, z, Blocks.BOOKSHELF);
			}
		}
		for (int x = 23; x <= 28; x++) {
			for (int y = 6; y <= 7; y++) if (x != 24 && x != 28) set(x, y, 15, Blocks.BOOKSHELF);
		}
		// the round council table, with chairs
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				int m = Math.abs(dx) + Math.abs(dz);
				if (m <= 3) set(22 + dx, 6, 22 + dz, Blocks.DARK_OAK_PLANKS);
				else if (m == 4 && Math.abs(dx) <= 3 && Math.abs(dz) <= 3) {
					Direction away = Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST)
							: (dz > 0 ? Direction.SOUTH : Direction.NORTH);
					set(22 + dx, 6, 22 + dz, stairs(Blocks.SPRUCE_STAIRS, away));
				}
			}
		}
		BlockState candle = Blocks.WHITE_CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 3);
		set(22, 7, 22, candle);
		set(21, 7, 22, Blocks.POTTED_ALLIUM);
		set(23, 7, 22, Blocks.POTTED_OXEYE_DAISY);
		// lecterns, enchanting table, carpets
		set(17, 6, 18, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.EAST));
		set(17, 6, 26, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.EAST));
		set(27, 6, 26, Blocks.ENCHANTING_TABLE);
		for (int x : new int[]{26, 28}) for (int z : new int[]{24, 28}) set(x, 6, z, Blocks.BOOKSHELF);
		for (int x = 17; x <= 19; x++) for (int z = 21; z <= 23; z++) set(x, 6, z, Blocks.RED_CARPET);
		for (int x : new int[]{18, 22, 26}) for (int z : new int[]{18, 26}) set(x, 10, z, hang());
		set(22, 10, 22, hang());
		set(16, 8, 22, banner(Direction.EAST));
		set(28, 8, 21, banner(Direction.WEST));
		set(28, 8, 24, banner(Direction.WEST));
	}

	/** The royal bedchambers. */
	private void thirdFloor() {
		BlockState candle = Blocks.RED_CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 2);
		// the royal bed under a banner, with posts, bedside chest and barrel
		for (int i = 0; i < 2; i++) {
			Block bed = i == 0 ? Blocks.RED_BED : Blocks.WHITE_BED;
			set(24 + i, 12, 15, bed.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD));
			set(24 + i, 12, 16, bed.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT));
		}
		set(24, 14, 15, banner(Direction.SOUTH));
		set(25, 14, 15, banner(Direction.SOUTH));
		for (int y = 12; y <= 14; y++) {
			set(23, y, 16, Blocks.OAK_FENCE);
			set(26, y, 16, Blocks.OAK_FENCE);
		}
		chest(23, 12, 15, Direction.SOUTH, true);
		set(26, 12, 15, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		set(26, 13, 15, candle);
		for (int x = 23; x <= 26; x++) for (int z = 17; z <= 18; z++) set(x, 12, z, Blocks.RED_CARPET);
		// the guest beds in the south rooms
		Block[] guest = {Blocks.BLUE_BED, Blocks.LIGHT_BLUE_BED, Blocks.GREEN_BED, Blocks.LIME_BED};
		int[] gx = {17, 18, 20, 21};
		for (int i = 0; i < 4; i++) {
			set(gx[i], 12, 28, guest[i].defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.HEAD));
			set(gx[i], 12, 27, guest[i].defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.FOOT));
		}
		for (int y = 12; y <= 14; y++) set(19, y, 28, Blocks.OAK_FENCE);
		set(19, 12, 27, candle);
		// wardrobes, shelves, a desk
		for (int z = 18; z <= 26; z++) {
			for (int y = 12; y <= 13; y++) {
				if (z % 3 != 0) set(15, y, z, Blocks.BOOKSHELF);
			}
		}
		set(16, 12, 20, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		set(16, 12, 21, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		set(28, 12, 21, Blocks.DARK_OAK_PLANKS);
		set(28, 12, 22, Blocks.DARK_OAK_PLANKS);
		set(28, 13, 21, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.WEST));
		set(28, 13, 22, Blocks.POTTED_RED_TULIP);
		set(27, 12, 21, stairs(Blocks.SPRUCE_STAIRS, Direction.EAST));
		chest(29, 12, 25, Direction.WEST, true);
		chest(29, 12, 26, Direction.WEST, false);
		for (int x : new int[]{19, 24, 28}) for (int z : new int[]{19, 23}) set(x, 16, z, hang());
		set(22, 16, 27, hang());
		set(29, 14, 20, banner(Direction.WEST));
		set(29, 14, 24, banner(Direction.WEST));
		set(15, 15, 22, banner(Direction.EAST));
		// a fireplace on the north wall
		for (int y = 12; y <= 14; y++) { set(20, y, 15, Blocks.BRICKS); set(22, y, 15, Blocks.BRICKS); }
		set(21, 14, 15, Blocks.BRICKS);
		set(21, 12, 15, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
	}

	// ------------------------------------------------------------------ courtyard

	private boolean freeGrass(int x, int z) {
		return (get(x, -1, z).is(Blocks.GRASS_BLOCK) || (variant == 1 && get(x, -1, z).is(Blocks.SAND))) && get(x, 0, z).isAir();
	}

	private void pathLine(int x0, int z0, int x1, int z1) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
			for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
				if (get(x, -1, z).is(Blocks.GRASS_BLOCK) || (variant == 1 && get(x, -1, z).is(Blocks.SAND))) set(x, -1, z, Blocks.DIRT_PATH);
			}
		}
	}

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

	private static final Block[] FLOWERS = {Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.ALLIUM,
			Blocks.AZURE_BLUET, Blocks.OXEYE_DAISY, Blocks.RED_TULIP, Blocks.PINK_TULIP};

	private void flowerBed(int x0, int z0, int x1, int z1) {
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				if (freeGrass(x, z) && rand.nextInt(3) != 0) set(x, 0, z, FLOWERS[rand.nextInt(FLOWERS.length)]);
			}
		}
	}

	private void well(int cx, int cz) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				set(cx + dx, -1, cz + dz, Blocks.COBBLESTONE);
				boolean corner = Math.abs(dx) == 1 && Math.abs(dz) == 1;
				if (dx == 0 && dz == 0) set(cx, -1, cz, Blocks.WATER);
				else if (corner) for (int y = 0; y <= 2; y++) set(cx + dx, y, cz + dz, Blocks.OAK_FENCE);
				else set(cx + dx, 0, cz + dz, Blocks.COBBLESTONE_SLAB);
				set(cx + dx, 3, cz + dz, Blocks.SPRUCE_SLAB);
			}
		}
		set(cx, 2, cz, hang());
	}

	private void courtyard() {
		// roads
		pathLine(12, 7, 33, 7);
		pathLine(12, 37, 33, 37);
		pathLine(33, 7, 33, 37);
		pathLine(7, 22, 13, 22);
		for (int x = 31; x <= 36; x++) {
			for (int z = 17; z <= 27; z++) {
				set(x, -1, z, switch (rand.nextInt(4)) {
					case 0 -> Blocks.COBBLESTONE.defaultBlockState();
					case 1 -> Blocks.GRAVEL.defaultBlockState();
					case 2 -> Blocks.COARSE_DIRT.defaultBlockState();
					default -> Blocks.DIRT_PATH.defaultBlockState();
				});
			}
		}
		// a fountain-like standing stone in the plaza, with lantern posts and benches
		for (int y = 0; y <= 2; y++) set(34, y, 20, Blocks.STONE_BRICK_WALL);
		set(34, 3, 20, Blocks.LANTERN);
		for (int[] c : new int[][]{{31, 17}, {31, 27}, {36, 17}, {36, 27}}) {
			set(c[0], 0, c[1], Blocks.OAK_FENCE);
			set(c[0], 1, c[1], Blocks.OAK_FENCE);
			set(c[0], 2, c[1], Blocks.LANTERN);
		}
		set(33, 0, 19, stairs(Blocks.SPRUCE_STAIRS, Direction.EAST));
		set(33, 0, 25, stairs(Blocks.SPRUCE_STAIRS, Direction.EAST));
		// the well
		well(10, 22);
		// the blacksmith's lean-to
		for (int[] c : new int[][]{{7, 8}, {11, 8}, {7, 12}, {11, 12}}) {
			for (int y = 0; y <= 2; y++) set(c[0], y, c[1], Blocks.OAK_FENCE);
		}
		for (int x = 7; x <= 11; x++) for (int z = 8; z <= 12; z++) set(x, 3, z, Blocks.SPRUCE_SLAB);
		set(9, 0, 10, Blocks.ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, Direction.EAST));
		set(8, 0, 9, Blocks.FURNACE.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, Direction.SOUTH)
				.setValue(AbstractFurnaceBlock.LIT, true));
		set(9, 0, 9, Blocks.BLAST_FURNACE.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, Direction.SOUTH)
				.setValue(AbstractFurnaceBlock.LIT, true));
		set(10, 0, 9, Blocks.GRINDSTONE.defaultBlockState()
				.setValue(GrindstoneBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR)
				.setValue(GrindstoneBlock.FACING, Direction.SOUTH));
		set(8, 0, 11, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		set(10, 0, 11, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
		set(9, 2, 10, hang());
		// the training yard: straw dummies and archery targets
		for (int[] c : new int[][]{{32, 10}, {34, 12}, {36, 10}}) {
			set(c[0], 0, c[1], Blocks.OAK_FENCE);
			set(c[0], 1, c[1], Blocks.HAY_BLOCK);
			set(c[0], 2, c[1], Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(CarvedPumpkinBlock.FACING, Direction.WEST));
		}
		for (int x = 31; x <= 37; x += 2) {
			set(x, 0, 14, Blocks.HAY_BLOCK);
			set(x, 1, 14, Blocks.TARGET);
		}
		set(30, 0, 9, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		set(30, 0, 10, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		// the kitchen garden in the south-east corner
		for (int x = 31; x <= 36; x++) {
			for (int z = 31; z <= 36; z++) {
				if (x == 33 && z == 33) {
					set(x, -1, z, Blocks.WATER);
					continue;
				}
				set(x, -1, z, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
				Block crop = switch (x % 3) {
					case 0 -> Blocks.WHEAT;
					case 1 -> Blocks.CARROTS;
					default -> Blocks.POTATOES;
				};
				set(x, 0, z, crop.defaultBlockState().setValue(BlockStateProperties.AGE_7, rand.nextBoolean() ? 7 : rand.nextInt(7)));
			}
		}
		for (int i = 30; i <= 37; i++) {
			set(i, 0, 30, Blocks.HAY_BLOCK);
			set(30, 0, i, Blocks.HAY_BLOCK);
		}
		// trees, flowers, crates
		for (int[] t : new int[][]{{8, 16}, {8, 30}, {12, 35}, {36, 5}, {26, 36}, {26, 8}, {8, 36}}) tree(t[0], t[1]);
		flowerBed(7, 14, 9, 19);
		flowerBed(7, 25, 13, 28);
		flowerBed(13, 8, 20, 10);
		flowerBed(24, 32, 29, 35);
		flowerBed(22, 38, 30, 38);
		set(12, 0, 33, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		set(13, 0, 33, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		set(12, 0, 34, Blocks.HAY_BLOCK);
		set(10, 0, 20, stairs(Blocks.SPRUCE_STAIRS, Direction.SOUTH));
		set(10, 0, 24, stairs(Blocks.SPRUCE_STAIRS, Direction.NORTH));
	}

	/** A dirt road from the drawbridge to the village, following the lie of the land. */
	private void trail() {
		for (int x = SIZE; x < SIZE + TRAIL; x++) {
			for (int z = 21; z <= 23; z++) {
				if (!inClip(x, z)) continue;
				int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, ox + x, oz + z) - 1;
				BlockPos p = new BlockPos(ox + x, top, oz + z);
				BlockState s = level.getBlockState(p);
				if (s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.SAND) || s.is(Blocks.DIRT) || s.is(Blocks.PODZOL) || s.is(Blocks.COARSE_DIRT)) {
					level.setBlock(p, skin(Blocks.DIRT_PATH.defaultBlockState()), 2);
				}
			}
			// a lantern post every eight blocks
			if ((x - SIZE) % 8 == 4 && inClip(x, 20)) {
				int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, ox + x, oz + 20);
				BlockPos base = new BlockPos(ox + x, top, oz + 20);
				if (level.getBlockState(base).isAir()) {
					level.setBlock(base, skin(Blocks.OAK_FENCE.defaultBlockState()), 2);
					level.setBlock(base.above(), skin(Blocks.OAK_FENCE.defaultBlockState()), 2);
					level.setBlock(base.above(2), Blocks.LANTERN.defaultBlockState(), 2);
				}
			}
		}
	}

	// ------------------------------------------------------------------ residents

	private void spawnFolk() {
		// guards on the walls, in the plaza and in the hall
		spawn(Job.KNIGHT, at(22, 8, 4), false);
		spawn(Job.KNIGHT, at(22, 8, 40), false);
		spawn(Job.KNIGHT, at(5, 8, 22), false);
		spawn(Job.KNIGHT, at(35, 0, 19), false);
		spawn(Job.KNIGHT, at(35, 0, 25), false);
		spawn(Job.KNIGHT, at(20, 0, 21), false);
		spawn(Job.KNIGHT, at(26, 0, 23), false);
		// the old king and queen on the dais
		spawn(Job.ELDER, at(16, 1, 22), false);
		spawn(Job.ELDER, at(16, 1, 24), true);
		// the castle kitchen and gardens
		spawn(Job.COOK, at(21, 0, 25), false);
		spawn(Job.COOK, at(21, 0, 19), true);
		spawn(Job.FARMER, at(34, 0, 32), false);
		spawn(Job.FARMER, at(32, 0, 35), true);
		spawn(Job.WOODCUTTER, at(9, 0, 14), false);
		spawn(Job.BLACKSMITH, at(9, 0, 11), false);
		spawn(Job.HUNTER, at(12, 0, 28), true);
	}

	private void spawn(Job job, BlockPos pos, boolean female) {
		if (!clip.isInside(pos)) return;
		HearthmanEntity e = ModEntities.HEARTHMAN.create(level.getLevel());
		if (e == null) return;
		e.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, rand.nextFloat() * 360f, 0f);
		e.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
		e.assignJob(job, pos, female);
		e.setRegion(variant);
		e.setPersistenceRequired();
		level.addFreshEntityWithPassengers(e);
	}
}
