package com.hearthfolk.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** The Hearthfolk hamlet: eight cottages, a great hall, a watchtower, a smithy, a stable, a shrine and a farm. */
public class HamletStructure extends Structure {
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
		});
	}

	@Override
	public StructureType<?> type() {
		return ModStructures.HAMLET_TYPE;
	}
}
