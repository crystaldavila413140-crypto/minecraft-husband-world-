package com.hearthfolk.world;

import com.hearthfolk.HearthfolkMod;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.SurfaceRules;
import terrablender.api.Regions;
import terrablender.api.SurfaceRuleManager;
import terrablender.api.TerraBlenderApi;

public class HearthfolkTerraBlender implements TerraBlenderApi {
	@Override
	public void onTerraBlenderInitialized() {
		// Weight 3 is rarer than vanilla's 10, so Maple Hollows feel special without being everywhere.
		Regions.register(new MapleRegion(HearthfolkMod.id("overworld"), 3));
		// Maple Coast is sandy on top
		SurfaceRules.RuleSource sand = SurfaceRules.state(Blocks.SAND.defaultBlockState());
		SurfaceRules.RuleSource sandstone = SurfaceRules.state(Blocks.SANDSTONE.defaultBlockState());
		SurfaceRules.RuleSource coast = SurfaceRules.ifTrue(SurfaceRules.isBiome(MapleRegion.MAPLE_COAST),
				SurfaceRules.sequence(
						SurfaceRules.ifTrue(SurfaceRules.ON_FLOOR, sand),
						SurfaceRules.ifTrue(SurfaceRules.UNDER_FLOOR, sandstone)));
		SurfaceRuleManager.addSurfaceRules(SurfaceRuleManager.RuleCategory.OVERWORLD, HearthfolkMod.MOD_ID, coast);
	}
}
