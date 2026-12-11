package com.hearthfolk.client;

import com.hearthfolk.HearthfolkMod;
import com.hearthfolk.entity.BanditEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public class BanditRenderer extends HumanoidMobRenderer<BanditEntity, PlayerModel<BanditEntity>> {
	private static final ResourceLocation TEXTURE = HearthfolkMod.id("textures/entity/bandit.png");

	public BanditRenderer(EntityRendererProvider.Context context) {
		super(context, new StoryModel<BanditEntity>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
	}

	@Override
	protected void scale(BanditEntity entity, PoseStack poseStack, float partialTickTime) {
		poseStack.scale(1.05f, 1.05f, 1.05f);
	}

	@Override
	public ResourceLocation getTextureLocation(BanditEntity entity) {
		return TEXTURE;
	}
}
