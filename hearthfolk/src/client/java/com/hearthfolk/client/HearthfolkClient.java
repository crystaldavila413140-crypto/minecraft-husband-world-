package com.hearthfolk.client;

import com.hearthfolk.registry.ModBlocks;
import com.hearthfolk.registry.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.RenderType;

public class HearthfolkClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(com.hearthfolk.net.MenuPayload.TYPE,
				(payload, context) -> ConversationScreen.show(payload));
		EntityRendererRegistry.register(ModEntities.HEARTHMAN, HearthmanRenderer::new);
		EntityRendererRegistry.register(ModEntities.MARAUDER, MarauderRenderer::new);
		EntityRendererRegistry.register(ModEntities.BANDIT, BanditRenderer::new);
		EntityRendererRegistry.register(ModEntities.BUTTERFLY, ButterflyRenderer::new);
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.FROST_MAPLE_LEAVES, RenderType.cutoutMipped());
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.MAPLE_LEAVES, RenderType.cutoutMipped());
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.MAPLE_SAPLING, RenderType.cutout());
	}
}
