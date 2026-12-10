package com.hearthfolk.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** A Marauder outpost: palisade camp, watchtower and prisoner cage. */
public class OutpostStructure extends Structure {
	public static final MapCodec<OutpostStructure> CODEC = simpleCodec(OutpostStructure::new);

	public OutpostStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		return onTopOfChunkCenter(context, Heightmap.Types.WORLD_SURFACE_WG, builder ->
				builder.addPiece(new OutpostPiece(context.random(),
						context.chunkPos().getMinBlockX(), context.chunkPos().getMinBlockZ())));
	}

	@Override
	public StructureType<?> type() {
		return ModStructures.OUTPOST_TYPE;
	}
}
