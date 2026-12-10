package com.hearthfolk.client;

import com.hearthfolk.HearthfolkMod;
import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Job;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Uses the vanilla player skeleton, so held items and walk animations just work. */
public class HearthmanRenderer extends HumanoidMobRenderer<HearthmanEntity, HumanoidModel<HearthmanEntity>> {
	private static final ResourceLocation[] TEXTURES = new ResourceLocation[Job.values().length];

	static {
		for (Job job : Job.values()) {
			TEXTURES[job.ordinal()] = HearthfolkMod.id("textures/entity/hearthman_" + job.id + ".png");
		}
	}

	public HearthmanRenderer(EntityRendererProvider.Context context) {
		super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5f);
	}

	@Override
	public ResourceLocation getTextureLocation(HearthmanEntity entity) {
		return TEXTURES[entity.getJob().ordinal()];
	}
}
