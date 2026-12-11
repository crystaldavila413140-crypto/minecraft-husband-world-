package com.hearthfolk.client;

import com.hearthfolk.HearthfolkMod;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.BatRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ambient.Bat;

/** Draws the butterfly with the bat's flapping model, shrunk down and painted in soft colours. */
public class ButterflyRenderer extends BatRenderer {
	private static final ResourceLocation[] SKINS = {
			HearthfolkMod.id("textures/entity/butterfly_pink.png"),
			HearthfolkMod.id("textures/entity/butterfly_gold.png"),
			HearthfolkMod.id("textures/entity/butterfly_blue.png")};

	public ButterflyRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public ResourceLocation getTextureLocation(Bat entity) {
		return SKINS[Math.floorMod(entity.getUUID().hashCode(), SKINS.length)];
	}

	@Override
	protected void scale(Bat entity, PoseStack poseStack, float partialTickTime) {
		poseStack.scale(0.22f, 0.22f, 0.22f);
	}
}
