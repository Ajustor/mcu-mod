package com.mcumod.client.render.hela;

import com.mcumod.McuMod;
import com.mcumod.phases.hela.entity.Fenris;
import com.mcumod.phases.hela.entity.HelaRules;
import com.mcumod.phases.story.entity.Trooper;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** Fenris: a wolf drawn at half his size, like the ships. */
class FenrisRenderer extends MobRenderer<Fenris, FenrisRenderer.State, FenrisRenderer.Model> {

	private static final Identifier TEXTURE = McuMod.id("textures/entity/hela/fenris.png");

	static final class State extends LivingEntityRenderState {
		private int action;
		private float time;
		private boolean angry;
	}

	static final class Model extends JointedModel<State> {
		private final ModelPart body = joint("body"), chest = joint("chest"), rump = joint("rump"), neck = joint("neck"), head = joint("head"), jaw = joint("jaw"), rightEar = joint("right_ear"), leftEar = joint("left_ear"),
				rightArm = joint("right_arm"), leftArm = joint("left_arm"), rightFore = joint("right_fore"), leftFore = joint("left_fore"), rightLeg = joint("right_leg"), leftLeg = joint("left_leg"),
				rightShin = joint("right_shin"), leftShin = joint("left_shin"), tail = joint("tail"), tail2 = joint("tail_2"), tail3 = joint("tail_3");

		Model(ModelPart root) {
			super(root, "fenris");
		}

		@Override
		public void setupAnim(State state) {
			super.setupAnim(state);
			float stride = Math.min(1f, state.walkAnimationSpeed), step = state.walkAnimationPos * 0.42f, breath = Mth.sin(state.ageInTicks * 0.1f), t = state.time;
			float yaw = Mth.clamp(state.yRot, -60, 60) * Mth.DEG_TO_RAD, pitch = state.xRot * Mth.DEG_TO_RAD;
			neck.xRot = -0.28f + breath * 0.02f + stride * 0.2f;
			neck.yRot = yaw * 0.45f;
			head.xRot = 0.3f + pitch * 0.7f;
			head.yRot = yaw * 0.5f;
			jaw.xRot = 0.1f + 0.05f * breath;
			tail.xRot = -0.55f + stride * 0.35f;
			tail.yRot = 0.18f * Mth.sin(state.ageInTicks * 0.06f);
			tail2.yRot = 0.22f * Mth.sin(state.ageInTicks * 0.06f - 0.8f);
			tail3.yRot = 0.26f * Mth.sin(state.ageInTicks * 0.06f - 1.6f);
			tail2.xRot = -0.12f;
			// At a trot, two and two across.
			leg(rightArm, rightFore, step, stride, false);
			leg(leftLeg, leftShin, step, stride, true);
			leg(leftArm, leftFore, step + Mth.PI, stride, false);
			leg(rightLeg, rightShin, step + Mth.PI, stride, true);
			body.y -= Math.abs(Mth.sin(step)) * stride * 0.5f;
			switch (state.action) {
				case Trooper.AWAKEN -> {
					body.y += 26 * (1 - ease(t, 0, 30));
					howl(ease(t, 24, 36) * (1 - ease(t, 50, 60)), t);
				}
				case Fenris.HOWL -> howl(ease(t, 2, 10) * (1 - ease(t, HelaRules.HOWL_SIGN - 5, HelaRules.HOWL_SIGN + 2)), t);
				case Fenris.BITE -> {
					float draw = ease(t, 0, HelaRules.BITE_SIGN - 3), snap = ease(t, HelaRules.BITE_SIGN - 2, HelaRules.BITE_SIGN + 1), back = ease(t, HelaRules.BITE_SIGN + 4, HelaRules.BITE_SIGN + 12);
					neck.xRot += (-0.55f * draw * (1 - snap) + 0.5f * snap) * (1 - back);
					neck.z += (1.6f * draw - 3.4f * snap) * (1 - back);
					head.xRot += 0.15f * draw * (1 - snap);
					jaw.xRot = 0.1f + 0.75f * draw * (1 - snap);
					ears(-0.6f * draw);
				}
				case Fenris.POUNCE -> {
					float low = ease(t, 0, 12);
					crouch(low);
					body.xRot = 0.1f * low;
					tail.xRot += 0.35f * low;
					ears(-0.7f * low);
					jaw.xRot = 0.1f + 0.2f * low;
				}
				case Fenris.LEAP, Fenris.JUMP -> {
					float up = Mth.clamp(t / 15f, 0f, 1f);
					body.xRot = Mth.lerp(up, -0.4f, 0.4f);
					rightArm.xRot = leftArm.xRot = Mth.lerp(up, -1.25f, -0.7f);
					rightFore.xRot = leftFore.xRot = Mth.lerp(up, 0.5f, 0.1f);
					rightLeg.xRot = leftLeg.xRot = Mth.lerp(up, 1.15f, 0.3f);
					rightShin.xRot = leftShin.xRot = 0.3f;
					jaw.xRot = 0.55f;
					ears(-0.6f);
				}
				case Fenris.RUN -> {
					if (t < HelaRules.RUN_SIGN) {
						// Scrapes the ground, head low.
						float low = ease(t, 0, 10);
						crouch(low * 0.55f);
						neck.xRot += 0.55f * low;
						head.xRot -= 0.35f * low;
						float scrape = Mth.sin(t * 0.75f);
						rightArm.xRot = -0.45f * scrape * low - 0.2f;
						rightFore.xRot = 0.5f * Math.max(0, scrape) * low;
						jaw.xRot = 0.35f * low;
						ears(-0.8f * low);
					} else {
						float beat = (t - HelaRules.RUN_SIGN) * 0.62f, reach = Mth.sin(beat);
						body.xRot = 0.11f * Mth.cos(beat);
						body.y -= 1.2f * Math.max(0, Mth.sin(beat));
						rightArm.xRot = -0.95f * reach;
						leftArm.xRot = -0.95f * Mth.sin(beat - 0.35f);
						rightLeg.xRot = 0.95f * reach;
						leftLeg.xRot = 0.95f * Mth.sin(beat - 0.35f);
						rightFore.xRot = leftFore.xRot = Math.max(0, -reach) * 0.9f;
						rightShin.xRot = leftShin.xRot = Math.max(0, reach) * 0.7f;
						neck.xRot += 0.35f;
						head.xRot -= 0.25f;
						jaw.xRot = 0.45f;
						tail.xRot = 0.05f;
						ears(-0.9f);
					}
				}
				case Fenris.SPENT, Trooper.STAGGER, Trooper.DAZED -> {
					float in = ease(t, 0, 6), pant = Mth.sin(state.ageInTicks * 0.8f);
					crouch(0.45f * in);
					neck.xRot += 0.5f * in + 0.05f * pant;
					head.xRot += 0.15f * in;
					jaw.xRot = 0.35f + 0.14f * pant;
				}
				default -> { }
			}
		}

		private void leg(ModelPart upper, ModelPart lower, float step, float stride, boolean hind) {
			upper.xRot = Mth.cos(step) * 0.65f * stride;
			lower.xRot = Math.max(0, -Mth.sin(step)) * stride * (hind ? 0.55f : 0.9f);
		}

		private void crouch(float in) {
			body.y += 3.2f * in;
			for (ModelPart arm : new ModelPart[]{rightArm, leftArm}) arm.xRot = Mth.lerp(in, arm.xRot, 0.7f);
			for (ModelPart fore : new ModelPart[]{rightFore, leftFore}) fore.xRot = Mth.lerp(in, fore.xRot, -1.25f);
			for (ModelPart leg : new ModelPart[]{rightLeg, leftLeg}) leg.xRot = Mth.lerp(in, leg.xRot, -0.65f);
			for (ModelPart shin : new ModelPart[]{rightShin, leftShin}) shin.xRot = Mth.lerp(in, shin.xRot, 0.85f);
		}

		private void howl(float in, float t) {
			neck.xRot = Mth.lerp(in, neck.xRot, -0.75f);
			neck.yRot *= 1 - in;
			head.xRot = Mth.lerp(in, head.xRot, -0.55f);
			head.yRot *= 1 - in;
			jaw.xRot = Mth.lerp(in, jaw.xRot, 0.5f + 0.06f * Mth.sin(t * 1.7f));
			rump.xRot = 0.08f * in;
			ears(-0.7f * in);
		}

		private void ears(float back) {
			rightEar.xRot = leftEar.xRot = back;
		}
	}

	FenrisRenderer(EntityRendererProvider.Context context) {
		super(context, new Model(context.bakeLayer(JointedModel.location("fenris"))), 1.2f);
		addLayer(new Glow<>(this, "fenris", state -> state.deathTime > 0 ? 0 : (state.angry ? 0.9f : 0.62f) + 0.1f * Mth.sin(state.ageInTicks * 0.2f)));
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Fenris one, State state, float partialTick) {
		super.extractRenderState(one, state, partialTick);
		state.action = one.action();
		state.time = one.actionTime() + partialTick;
		state.angry = one.getHealth() < one.getMaxHealth() / 2;
	}

	@Override
	protected void scale(State state, PoseStack pose) {
		pose.scale(2f, 2f, 2f);
	}

	@Override
	protected AABB getBoundingBoxForCulling(Fenris one, float partialTick) {
		return super.getBoundingBoxForCulling(one, partialTick).inflate(2.5, 1, 2.5);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}
}
