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
	private static final ResourceLocation[] BABIES = {
			HearthfolkMod.id("textures/entity/hearthman_baby.png"), HearthfolkMod.id("textures/entity/hearthman_baby_b.png"),
			HearthfolkMod.id("textures/entity/hearthwoman_baby.png"), HearthfolkMod.id("textures/entity/hearthwoman_baby_b.png")};
	private static final ResourceLocation BOY_KID_B = HearthfolkMod.id("textures/entity/hearthman_kid_b.png");
	private static final ResourceLocation GIRL_KID_B = HearthfolkMod.id("textures/entity/hearthwoman_kid_b.png");

	/** The hand-made noble skins: A father, A mother, A son, A daughter, B father, B mother, B daughter. */
	private static final ResourceLocation[] NOBLE_SKINS = {
			HearthfolkMod.id("textures/entity/noble_a_father.png"),
			HearthfolkMod.id("textures/entity/noble_a_mother.png"),
			HearthfolkMod.id("textures/entity/noble_a_son.png"),
			HearthfolkMod.id("textures/entity/noble_a_daughter.png"),
			HearthfolkMod.id("textures/entity/noble_b_father.png"),
			HearthfolkMod.id("textures/entity/noble_b_mother.png"),
			HearthfolkMod.id("textures/entity/noble_b_daughter.png")
	};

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

	private static final java.util.Map<ResourceLocation, ResourceLocation[]> REGIONAL = new java.util.concurrent.ConcurrentHashMap<>();

	/** Coast and frost villagers wear local clothes (same faces and hair, recoloured outfits). */
	private static ResourceLocation regional(ResourceLocation base, int region) {
		if (region <= 0 || region > 3) return base;
		String path = base.getPath();
		if (region == 3) {
			if (path.contains("noble") || path.contains("stalker") || path.contains("fisherman") || path.contains("lodgekeeper") || path.contains("sorter") || path.contains("unemployed") || path.contains("teacher")) return base;
			ResourceLocation[] fs = REGIONAL.computeIfAbsent(base, b -> new ResourceLocation[]{null,
					HearthfolkMod.id(b.getPath().replace(".png", "_coast.png")), HearthfolkMod.id(b.getPath().replace(".png", "_frost.png")),
					HearthfolkMod.id(b.getPath().replace(".png", "_fairy.png"))});
			return fs[3];
		}
		if (path.contains("noble") || path.contains("stalker") || path.contains("fisherman") || path.contains("lodgekeeper") || path.contains("traveler") || path.contains("healer") || path.contains("priest") || path.contains("sorter") || path.contains("unemployed") || path.contains("teacher")) {
			return base;
		}
		ResourceLocation[] set = REGIONAL.computeIfAbsent(base, b -> new ResourceLocation[]{
				null,
				HearthfolkMod.id(b.getPath().replace(".png", "_coast.png")),
				HearthfolkMod.id(b.getPath().replace(".png", "_frost.png")),
				HearthfolkMod.id(b.getPath().replace(".png", "_fairy.png"))});
		return set[region];
	}

	@Override
	public ResourceLocation getTextureLocation(HearthmanEntity entity) {
		return regional(baseTexture(entity), entity.getRegion());
	}

	private ResourceLocation baseTexture(HearthmanEntity entity) {
		int skin = entity.getSkin();
		if (skin >= 0 && skin < NOBLE_SKINS.length) return NOBLE_SKINS[skin];
		if (entity.isInfant()) {
			return BABIES[(entity.isFemale() ? 2 : 0) + (entity.getUUID().hashCode() & 1)];
		}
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
