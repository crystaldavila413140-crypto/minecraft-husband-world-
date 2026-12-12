package com.hearthfolk.world;

import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Job;
import com.hearthfolk.registry.ModEntities;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;

import java.io.DataInputStream;
import java.io.InputStream;
import java.util.zip.GZIPInputStream;

/**
 * The Castle of Agnar (a crimson-roofed, four-winged castle built by a community builder), stamped into the
 * Maple Hollow world from a data file. Local x/z run 0..66 from the north-west corner; y = -1 is the ground
 * layer and y = 0 the first air layer. The east gate faces the village, and a dirt road runs from it.
 */
public class AgnarCastlePiece extends ScatteredFeaturePiece {
	public static final int SIZE = 67;
	public static final int TRAIL = 30;
	private static final int SY = 49;

	private static short[] DATA;
	private static BlockState[] PALETTE;
	private static int SX_, SY_, SZ_;

	private WorldGenLevel level;
	private BoundingBox clip;
	private RandomSource rand;
	private int ox, oy, oz;

	public AgnarCastlePiece(RandomSource random, int x, int z) {
		super(ModStructures.AGNAR_CASTLE_PIECE, x, 64, z, SIZE + TRAIL, SY + 3, SIZE, Direction.NORTH);
	}

	public AgnarCastlePiece(CompoundTag tag) {
		super(ModStructures.AGNAR_CASTLE_PIECE, tag);
	}

	private static synchronized void load() {
		if (DATA != null) return;
		try (InputStream raw = AgnarCastlePiece.class.getResourceAsStream("/data/hearthfolk/agnar_castle.bin")) {
			DataInputStream in = new DataInputStream(new GZIPInputStream(raw));
			SX_ = in.readUnsignedShort();
			SY_ = in.readUnsignedShort();
			SZ_ = in.readUnsignedShort();
			int n = in.readUnsignedShort();
			BlockState[] pal = new BlockState[n + 1];
			pal[0] = Blocks.AIR.defaultBlockState();
			for (int i = 1; i <= n; i++) {
				byte[] b = new byte[in.readUnsignedShort()];
				in.readFully(b);
				String s = new String(b, java.nio.charset.StandardCharsets.UTF_8);
				try {
					pal[i] = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), s, false).blockState();
				} catch (Exception e) {
					pal[i] = Blocks.AIR.defaultBlockState();
				}
			}
			short[] d = new short[SX_ * SY_ * SZ_];
			for (int i = 0; i < d.length; i++) d[i] = in.readShort();
			PALETTE = pal;
			DATA = d;
		} catch (Exception e) {
			PALETTE = new BlockState[]{Blocks.AIR.defaultBlockState()};
			DATA = new short[0];
			SX_ = SY_ = SZ_ = 0;
		}
	}

	private BlockPos at(int x, int y, int z) {
		return new BlockPos(ox + x, oy + y, oz + z);
	}

	private void set(int x, int y, int z, BlockState s) {
		BlockPos p = at(x, y, z);
		if (clip.isInside(p)) level.setBlock(p, s, 2);
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
							RandomSource random, BoundingBox box, ChunkPos chunkPos, BlockPos pos) {
		if (!updateAverageGroundHeight(level, box, 0)) return;
		load();
		this.level = level;
		this.clip = box;
		this.rand = random;
		this.ox = boundingBox.minX();
		this.oy = boundingBox.minY();
		this.oz = boundingBox.minZ();

		// level the ground and clear trees
		BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
		for (int x = -1; x <= SIZE; x++) {
			for (int z = -1; z <= SIZE; z++) {
				BlockPos p0 = at(x, 0, z);
				if (!clip.isInside(p0)) continue;
				for (int y = 0; y <= SY; y++) {
					if (!level.getBlockState(at(x, y, z)).isAir()) set(x, y, z, Blocks.AIR.defaultBlockState());
				}
				set(x, -1, z, grass);
				for (int y = -2; y >= -9; y--) {
					BlockState s = level.getBlockState(at(x, y, z));
					boolean hollow = s.isAir() || !s.getFluidState().isEmpty() || s.is(BlockTags.LEAVES)
							|| s.is(BlockTags.REPLACEABLE) || s.is(BlockTags.LOGS);
					if (!hollow) break;
					set(x, y, z, Blocks.DIRT.defaultBlockState());
				}
			}
		}
		// stamp the castle
		for (int x = 0; x < SX_; x++) {
			for (int y = 0; y < SY_; y++) {
				for (int z = 0; z < SZ_; z++) {
					short id = DATA[(x * SY_ + y) * SZ_ + z];
					if (id != 0) set(x, y - 1, z, PALETTE[id]);
				}
			}
		}
		// every doorway gets a third block of headroom for the taller villagers
		for (int x = 0; x < SX_; x++) {
			for (int y = 0; y < SY_; y++) {
				for (int z = 0; z < SZ_; z++) {
					BlockState s = PALETTE[DATA[(x * SY_ + y) * SZ_ + z]];
					if (s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) {
						set(x, y, z, Blocks.AIR.defaultBlockState());   // the block above the door's top half
					}
				}
			}
		}
		trail();
		spawnFolk();
	}

	/** A dirt road from the east gate to the village. */
	private void trail() {
		for (int x = SIZE; x < SIZE + TRAIL; x++) {
			for (int z = 32; z <= 34; z++) {
				if (!clip.isInside(at(x, 0, z))) continue;
				int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, ox + x, oz + z) - 1;
				BlockPos p = new BlockPos(ox + x, top, oz + z);
				BlockState s = level.getBlockState(p);
				if (s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.SAND) || s.is(Blocks.DIRT) || s.is(Blocks.PODZOL) || s.is(Blocks.COARSE_DIRT)) {
					level.setBlock(p, Blocks.DIRT_PATH.defaultBlockState(), 2);
				}
			}
			if ((x - SIZE) % 8 == 4 && clip.isInside(at(x, 0, 31))) {
				int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, ox + x, oz + 31);
				BlockPos base = new BlockPos(ox + x, top, oz + 31);
				if (level.getBlockState(base).isAir()) {
					level.setBlock(base, Blocks.SPRUCE_FENCE.defaultBlockState(), 2);
					level.setBlock(base.above(), Blocks.SPRUCE_FENCE.defaultBlockState(), 2);
					level.setBlock(base.above(2), Blocks.LANTERN.defaultBlockState(), 2);
				}
			}
		}
	}

	private void spawnFolk() {
		int[][] knights = {{15, 0, 4}, {50, 0, 4}, {15, 0, 62}, {50, 0, 62}, {4, 0, 38}, {62, 0, 28}, {60, 0, 42}};
		for (int[] k : knights) spawn(Job.KNIGHT, at(k[0], k[1], k[2]), false);
		// the old king and queen in the great hall
		spawn(Job.ELDER, at(19, 1, 23), false);
		spawn(Job.ELDER, at(20, 1, 24), true);
		spawn(Job.COOK, at(27, 1, 26), false);
		spawn(Job.COOK, at(25, 0, 25), true);
		spawn(Job.FARMER, at(30, 0, 4), false);
		spawn(Job.FARMER, at(36, 0, 4), true);
		spawn(Job.WOODCUTTER, at(40, 0, 3), false);
		spawn(Job.BLACKSMITH, at(20, 0, 61), false);
		spawn(Job.HUNTER, at(47, 0, 61), true);
	}

	private void spawn(Job job, BlockPos pos, boolean female) {
		if (!clip.isInside(pos)) return;
		HearthmanEntity e = ModEntities.HEARTHMAN.create(level.getLevel());
		if (e == null) return;
		e.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, rand.nextFloat() * 360f, 0f);
		e.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
		e.assignJob(job, pos, female);
		e.setRegion(0);
		e.setPersistenceRequired();
		level.addFreshEntityWithPassengers(e);
	}
}
