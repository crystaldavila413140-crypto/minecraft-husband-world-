package com.hearthfolk.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** The Hearthfolk hamlet: eight cottages, a great hall, a watchtower, a smithy, a stable, a shrine and a farm. */
public class HamletStructure extends Structure {
	/** The raiders' camp stands this far from the village origin (multiples of 16, so it lines up with chunks). */
	public static final int OUTPOST_DX = 48;
	public static final int OUTPOST_DZ = -96;
	public static final MapCodec<HamletStructure> CODEC = simpleCodec(HamletStructure::new);

	public HamletStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		return onTopOfChunkCenter(context, Heightmap.Types.WORLD_SURFACE_WG, builder -> {
			int x = context.chunkPos().getMinBlockX();
			int z = context.chunkPos().getMinBlockZ();
			builder.addPiece(new HamletPiece(context.random(), x, z));
			// Castle Hearthhold stands to the west, close enough to see from the village
			builder.addPiece(new CastlePiece(context.random(), x - 75, z - 7));
			// the Marauder camp is close enough to see its smoke, but well outside the village
			builder.addPiece(new OutpostPiece(context.random(), x + OUTPOST_DX, z + OUTPOST_DZ));
		});
	}

	@Override
	public StructureType<?> type() {
		return ModStructures.HAMLET_TYPE;
	}
}
