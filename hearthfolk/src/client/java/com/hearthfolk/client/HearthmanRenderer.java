package com.hearthfolk.client;

import com.hearthfolk.HearthfolkMod;
import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Job;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * Uses the vanilla player skeleton (including the outer jacket / sleeve / pants layers, so clothes and hair
 * have real depth). Grown-up Hearthmen are drawn a little taller than the player.
 */
public class HearthmanRenderer extends HumanoidMobRenderer<HearthmanEntity, PlayerModel<HearthmanEntity>> {
	private static final float ADULT_SCALE = 1.1f;
	private static final ResourceLocation[] MEN = new ResourceLocation[Job.values().length];
	private static final ResourceLocation[] WOMEN = new ResourceLocation[Job.values().length];

	private static final ResourceLocation KNIGHT_B = HearthfolkMod.id("textures/entity/hearthman_knight_b.png");
	private static final ResourceLocation MINER_B = HearthfolkMod.id("textures/entity/hearthman_miner_b.png");
	private static final ResourceLocation BOY_KID_B = HearthfolkMod.id("textures/entity/hearthman_kid_b.png");
	private static final ResourceLocation GIRL_KID_B = HearthfolkMod.id("textures/entity/hearthwoman_kid_b.png");

	static {
		for (Job job : Job.values()) {
			MEN[job.ordinal()] = HearthfolkMod.id("textures/entity/hearthman_" + job.id + ".png");
			WOMEN[job.ordinal()] = HearthfolkMod.id("textures/entity/hearthwoman_" + job.id + ".png");
		}
	}

	public HearthmanRenderer(EntityRendererProvider.Context context) {
		super(context, new StoryModel<HearthmanEntity>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
	}

	@Override
	protected void scale(HearthmanEntity entity, PoseStack poseStack, float partialTickTime) {
		if (!entity.isKid()) {
			float sc = entity.getJob() == Job.ELDER ? 1.0f : ADULT_SCALE;
			poseStack.scale(sc, sc, sc);
		}
	}

	@Override
	public ResourceLocation getTextureLocation(HearthmanEntity entity) {
		if (entity.getJob() == Job.KNIGHT && (entity.getUUID().hashCode() & 1) == 1) {
			return KNIGHT_B;
		}
		if (entity.getJob() == Job.MINER && !entity.isFemale() && (entity.getUUID().hashCode() & 1) == 1) {
			return MINER_B;
		}
		if (entity.isKid() && !entity.isFemale() && (entity.getUUID().hashCode() & 1) == 1) {
			return BOY_KID_B;
		}
		if (entity.isKid() && entity.isFemale() && (entity.getUUID().hashCode() & 1) == 1) {
			return GIRL_KID_B;
		}
		return (entity.isFemale() ? WOMEN : MEN)[entity.getJob().ordinal()];
	}
}
