package com.hearthfolk.client;

import com.hearthfolk.HearthfolkMod;
import com.hearthfolk.entity.MarauderEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public class MarauderRenderer extends HumanoidMobRenderer<MarauderEntity, PlayerModel<MarauderEntity>> {
	private static final ResourceLocation TEXTURE = HearthfolkMod.id("textures/entity/marauder.png");
	private static final ResourceLocation TEXTURE_KID = HearthfolkMod.id("textures/entity/marauder_kid.png");
	private static final ResourceLocation TEXTURE_B = HearthfolkMod.id("textures/entity/marauder_b.png");

	public MarauderRenderer(EntityRendererProvider.Context context) {
		super(context, new StoryModel<MarauderEntity>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
	}

	@Override
	protected void scale(MarauderEntity entity, PoseStack poseStack, float partialTickTime) {
		float sc = entity.isKidMarauder() ? 0.6f : 1.1f;
		poseStack.scale(sc, sc, sc);
	}

	@Override
	public ResourceLocation getTextureLocation(MarauderEntity entity) {
		if (entity.isKidMarauder()) return TEXTURE_KID;
		return (entity.getUUID().hashCode() & 1) == 1 ? TEXTURE_B : TEXTURE;
	}
}
