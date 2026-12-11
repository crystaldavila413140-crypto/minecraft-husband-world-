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

	public static final StructurePieceType CASTLE_PIECE = Registry.register(
			BuiltInRegistries.STRUCTURE_PIECE, HearthfolkMod.id("castle"),
			(StructurePieceType.ContextlessType) CastlePiece::new);

	public static final StructurePieceType AGNAR_CASTLE_PIECE = Registry.register(
			BuiltInRegistries.STRUCTURE_PIECE, HearthfolkMod.id("agnar_castle"),
			(StructurePieceType.ContextlessType) AgnarCastlePiece::new);

	public static final StructureType<HamletStructure> HAMLET_TYPE = Registry.register(
			BuiltInRegistries.STRUCTURE_TYPE, HearthfolkMod.id("hamlet"),
			() -> HamletStructure.CODEC);

	public static final StructurePieceType OUTPOST_PIECE = Registry.register(
			BuiltInRegistries.STRUCTURE_PIECE, HearthfolkMod.id("marauder_outpost"),
			(StructurePieceType.ContextlessType) OutpostPiece::new);

	public static final StructureType<OutpostStructure> OUTPOST_TYPE = Registry.register(
			BuiltInRegistries.STRUCTURE_TYPE, HearthfolkMod.id("marauder_outpost"),
			() -> OutpostStructure.CODEC);

	/** Touching this class registers everything above. */
	public static void init() {}

	private ModStructures() {}
}
