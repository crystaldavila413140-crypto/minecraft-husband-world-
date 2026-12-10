package com.hearthfolk.client;

import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.Job;
import com.hearthfolk.entity.MarauderEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * The player skeleton plus all the small animations: waves, hugs, kisses, work swings, cheering, trembling,
 * a hunched captive, and the Marauders' swagger. Everything is a tweak on top of the vanilla pose.
 */
public class StoryModel<T extends LivingEntity> extends PlayerModel<T> {
	public StoryModel(ModelPart root, boolean slim) {
		super(root, slim);
	}

	private static float smooth(float x) {
		x = Mth.clamp(x, 0.0f, 1.0f);
		return x * x * (3.0f - 2.0f * x);
	}

	@Override
	public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float age, float netHeadYaw, float headPitch) {
		super.setupAnim(entity, limbSwing, limbSwingAmount, age, netHeadYaw, headPitch);
		if (entity instanceof HearthmanEntity h) {
			if (!h.isSleeping()) hearthman(h, limbSwing, limbSwingAmount, age);
		} else if (entity instanceof MarauderEntity m) {
			marauder(m, limbSwing, limbSwingAmount, age);
		}
		// babies have big heads (and everyone else needs it put back, the model is shared)
		float hs = entity instanceof HearthmanEntity b && b.isInfant() ? 1.5f : 1.0f;
		head.xScale = hs;
		head.yScale = hs;
		head.zScale = hs;
		// the outer clothing layers must follow whatever we just moved
		hat.copyFrom(head);
		hat.xScale = hs;
		hat.yScale = hs;
		hat.zScale = hs;
		jacket.copyFrom(body);
		leftSleeve.copyFrom(leftArm);
		rightSleeve.copyFrom(rightArm);
		leftPants.copyFrom(leftLeg);
		rightPants.copyFrom(rightLeg);
	}

	// ------------------------------------------------------------------ townsfolk

	private void hearthman(HearthmanEntity h, float limbSwing, float amount, float t) {
		int em = h.getEmote();
		float phase = h.getId() * 1.7f;
		switch (em) {
			case HearthmanEntity.EMOTE_WAVE -> {
				rightArm.xRot = 0.0f;
				rightArm.yRot = 0.0f;
				rightArm.zRot = 2.6f + Mth.sin(t * 0.55f) * 0.3f;
				head.zRot = 0.08f;
			}
			case HearthmanEntity.EMOTE_HUG, HearthmanEntity.EMOTE_KISS -> {
				float squeeze = Mth.sin(t * 0.35f) * 0.08f;
				rightArm.xRot = -1.35f;
				leftArm.xRot = -1.35f;
				rightArm.yRot = -0.65f - squeeze;
				leftArm.yRot = 0.65f + squeeze;
				rightArm.zRot = 0.0f;
				leftArm.zRot = 0.0f;
				if (em == HearthmanEntity.EMOTE_KISS) {
					head.xRot += 0.25f;
					head.zRot = 0.12f;
					leftLeg.xRot = 0.55f + Mth.sin(t * 0.3f) * 0.05f; // a little foot pop
				} else {
					head.zRot = 0.1f;
				}
			}
			case HearthmanEntity.EMOTE_CHEER -> {
				float f = Mth.sin(t * 0.8f) * 0.35f;
				rightArm.xRot = 0.0f;
				leftArm.xRot = 0.0f;
				rightArm.yRot = 0.0f;
				leftArm.yRot = 0.0f;
				rightArm.zRot = 2.7f + f;
				leftArm.zRot = -2.7f + f;
				head.xRot -= 0.25f;
				rightLeg.xRot = Mth.sin(t * 0.8f) * 0.25f;
				leftLeg.xRot = -Mth.sin(t * 0.8f) * 0.25f;
			}
			case HearthmanEntity.EMOTE_SCARED -> {
				float shake = Mth.sin(t * 2.6f) * 0.05f;
				rightArm.xRot = -2.0f + shake;
				leftArm.xRot = -2.0f - shake;
				rightArm.yRot = -0.5f;
				leftArm.yRot = 0.5f;
				rightArm.zRot = 0.0f;
				leftArm.zRot = 0.0f;
				head.xRot += 0.2f;
				body.zRot = shake;
				head.zRot = -shake * 1.5f;
			}
			case HearthmanEntity.EMOTE_EAT -> {
				rightArm.xRot = -1.6f + Mth.sin(t * 0.9f) * 0.25f;
				rightArm.yRot = -0.4f;
				rightArm.zRot = 0.0f;
				head.xRot += 0.1f + Mth.sin(t * 0.9f) * 0.06f;
			}
			case HearthmanEntity.EMOTE_WASH -> {
				// scrubbing, with a little wiggle
				float scrub = Mth.sin(t * 1.4f);
				rightArm.xRot = -1.2f + scrub * 0.3f;
				leftArm.xRot = -1.2f - scrub * 0.3f;
				rightArm.yRot = -0.4f;
				leftArm.yRot = 0.4f;
				head.xRot += 0.2f;
				body.zRot = scrub * 0.05f;
			}
			case HearthmanEntity.EMOTE_FISH -> {
				// holding a rod out over the water, with the odd little tug
				float tug = Mth.sin(t * 0.25f) * 0.06f;
				rightArm.xRot = -1.15f + tug;
				leftArm.xRot = -0.85f;
				leftArm.yRot = 0.4f;
				head.xRot += 0.2f;
			}
			case HearthmanEntity.EMOTE_CAPTIVE -> {
				// hands tied in front, head hanging
				rightArm.xRot = -0.85f;
				leftArm.xRot = -0.85f;
				rightArm.yRot = -0.6f;
				leftArm.yRot = 0.6f;
				rightArm.zRot = 0.0f;
				leftArm.zRot = 0.0f;
				head.xRot = 0.55f;
				head.yRot *= 0.3f;
			}
			default -> everyday(h, limbSwing, amount, t, phase);
		}
	}

	private void everyday(HearthmanEntity h, float limbSwing, float amount, float t, float phase) {
		Job job = h.getJob();
		float p = this.attackTime;
		if (p > 0.0f) {
			float s = Mth.sin(p * (float) Math.PI);
			switch (job) {
				case WOODCUTTER -> overhead(p, -2.7f, -0.3f, 0.25f, true);
				case MINER -> overhead(p, -2.5f, -0.2f, 0.2f, false);
				case BLACKSMITH -> overhead(p, -1.9f, -0.5f, 0.1f, false);
				case FARMER -> {
					// bend over to pick the crop
					body.xRot = 0.5f * s;
					rightArm.xRot += 0.4f * s;
					leftArm.xRot += 0.4f * s;
					rightLeg.z = 0.1f + 3.9f * s;
					leftLeg.z = 0.1f + 3.9f * s;
					rightLeg.y = 12.0f + 0.2f * s;
					leftLeg.y = 12.0f + 0.2f * s;
					head.y = 4.2f * s;
					body.y = 3.2f * s;
					leftArm.y = 2.0f + 3.2f * s;
					rightArm.y = 2.0f + 3.2f * s;
				}
				case COOK -> {
					// stirring the pot
					rightArm.xRot = Mth.lerp(s, rightArm.xRot, -1.25f + Mth.sin(t * 0.8f) * 0.2f);
					rightArm.yRot = Mth.lerp(s, rightArm.yRot, -0.35f + Mth.cos(t * 0.8f) * 0.15f);
					leftArm.xRot = Mth.lerp(s, leftArm.xRot, -1.1f);
					leftArm.yRot = Mth.lerp(s, leftArm.yRot, 0.35f);
				}
				default -> {
				}
			}
			return;
		}
		if (h.isInfant()) {
			// baby: waving little arms and kicking feet
			rightArm.zRot = 0.9f + Mth.sin(t * 0.35f + phase) * 0.35f;
			leftArm.zRot = -0.9f - Mth.sin(t * 0.35f + phase + 1.0f) * 0.35f;
			if (amount < 0.05f) {
				rightLeg.xRot = Mth.sin(t * 0.3f + phase) * 0.35f;
				leftLeg.xRot = -Mth.sin(t * 0.3f + phase) * 0.35f;
			}
			body.zRot = Mth.sin(limbSwing * 0.9f) * 0.15f * Math.min(1.0f, amount * 3.0f);
			return;
		}
		if (h.isKid()) {
			if (amount > 0.5f) {
				// running with arms out like a little aeroplane
				rightArm.xRot = 0.0f;
				leftArm.xRot = 0.0f;
				rightArm.zRot = 1.3f + Mth.sin(t * 0.9f) * 0.15f;
				leftArm.zRot = -1.3f - Mth.sin(t * 0.9f) * 0.15f;
			}
			if (amount > 0.05f) {
				body.zRot = Mth.sin(limbSwing * 0.9f) * 0.1f;
				head.zRot = -body.zRot * 0.6f;
			}
			return;
		}
		if (job == Job.KNIGHT && amount > 0.2f) {
			// a stiff, proud march
			rightArm.xRot *= 0.35f;
			leftArm.xRot *= 0.35f;
			rightLeg.xRot *= 1.15f;
			leftLeg.xRot *= 1.15f;
			return;
		}
		if (amount < 0.02f) {
			// standing about: a slow look around
			head.yRot += Mth.sin(t * 0.04f + phase) * 0.22f;
			head.xRot += Mth.sin(t * 0.03f + phase) * 0.04f;
		}
	}

	/** A downward strike: wind up overhead, then bring it down. */
	private void overhead(float p, float up, float down, float lean, boolean twoHands) {
		float rest = rightArm.xRot;
		float target;
		if (p < 0.3f) target = Mth.lerp(p / 0.3f, rest, up);
		else target = Mth.lerp(smooth((p - 0.3f) / 0.7f), up, down);
		rightArm.xRot = target;
		float s = Mth.sin(p * (float) Math.PI);
		if (twoHands) {
			leftArm.xRot = target;
			leftArm.yRot = 0.3f * s;
			rightArm.yRot = -0.1f * s;
		}
		body.xRot = lean * s;
		head.xRot += lean * 0.6f * s;
	}

	// ------------------------------------------------------------------ marauders

	private void marauder(MarauderEntity m, float limbSwing, float amount, float t) {
		boolean fighting = m.isAggressive();
		if (amount > 0.3f) {
			// a heavy, swaggering stomp
			body.zRot = Mth.sin(limbSwing * 0.6662f) * 0.1f;
			head.zRot = -body.zRot * 0.8f;
			rightLeg.xRot *= 1.2f;
			leftLeg.xRot *= 1.2f;
		}
		if (m.isKidMarauder()) {
			body.zRot = Mth.sin(limbSwing * 0.9f) * 0.2f * Math.min(1.0f, amount * 2.0f);
			head.zRot = -body.zRot * 0.7f;
		}
		if (this.attackTime > 0.0f) return;
		if (fighting) {
			// war cry: one fist high, the other forward
			rightArm.xRot = -2.1f + Mth.sin(t * 0.5f) * 0.2f;
			rightArm.zRot = 0.15f;
			leftArm.xRot = -1.0f;
			leftArm.yRot = 0.3f;
		} else if (amount < 0.05f && !m.isKidMarauder()) {
			// standing guard, arms crossed
			rightArm.xRot = -0.8f;
			leftArm.xRot = -0.8f;
			rightArm.yRot = -0.9f;
			leftArm.yRot = 0.9f;
		}
	}
}
