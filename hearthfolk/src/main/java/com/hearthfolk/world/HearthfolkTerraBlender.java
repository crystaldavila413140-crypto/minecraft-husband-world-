package com.hearthfolk.world;

import com.hearthfolk.HearthfolkMod;
import terrablender.api.Regions;
import terrablender.api.TerraBlenderApi;

public class HearthfolkTerraBlender implements TerraBlenderApi {
	@Override
	public void onTerraBlenderInitialized() {
		// Weight 3 is rarer than vanilla's 10, so Maple Hollows feel special without being everywhere.
		Regions.register(new MapleRegion(HearthfolkMod.id("overworld"), 3));
	}
}
