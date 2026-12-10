package com.hearthfolk.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** The Hearthfolk hamlet: three cottages, a hearth shrine, a farm and a campfire plaza. */
public class HamletStructure extends Structure {
	public static final MapCodec<HamletStructure> CODEC = simpleCodec(HamletStructure::new);

	public HamletStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		return onTopOfChunkCenter(context, Heightmap.Types.WORLD_SURFACE_WG, builder ->
				builder.addPiece(new HamletPiece(context.random(),
						context.chunkPos().getMinBlockX(), context.chunkPos().getMinBlockZ())));
	}

	@Override
	public StructureType<?> type() {
		return ModStructures.HAMLET_TYPE;
	}
}
