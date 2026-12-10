package com.hearthfolk.world;

import com.hearthfolk.HearthfolkMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.StructureType;

public final class ModStructures {
	public static final StructurePieceType HAMLET_PIECE = Registry.register(
			BuiltInRegistries.STRUCTURE_PIECE, HearthfolkMod.id("hamlet"),
			(StructurePieceType.ContextlessType) HamletPiece::new);

	public static final StructureType<HamletStructure> HAMLET_TYPE = Registry.register(
			BuiltInRegistries.STRUCTURE_TYPE, HearthfolkMod.id("hamlet"),
			() -> HamletStructure.CODEC);

	/** Touching this class registers everything above. */
	public static void init() {}

	private ModStructures() {}
}
