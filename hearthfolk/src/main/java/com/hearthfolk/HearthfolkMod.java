package com.hearthfolk;

import com.hearthfolk.registry.ModBlocks;
import com.hearthfolk.registry.ModEntities;
import com.hearthfolk.registry.ModItems;
import com.hearthfolk.registry.ModTabs;
import com.hearthfolk.world.ModStructures;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Hearthfolk - a cozy family mod. */
public class HearthfolkMod implements ModInitializer {
	public static final String MOD_ID = "hearthfolk";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		ModEntities.init();
		ModBlocks.init();
		ModItems.init();
		ModTabs.init();
		ModStructures.init();
		LOGGER.info("Hearthfolk loaded - the hearth is warm!");
	}
}
