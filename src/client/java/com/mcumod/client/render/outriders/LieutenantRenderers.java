package com.mcumod.client.render.outriders;

import com.mcumod.McuMod;
import com.mcumod.client.render.hela.Glow;
import com.mcumod.client.render.hela.JointedModel;
import com.mcumod.client.render.hela.WalkingModel;
import com.mcumod.phases.outriders.entity.CullObsidian;
import com.mcumod.phases.outriders.entity.Lieutenant;
import com.mcumod.phases.outriders.entity.OutriderNumbers;
import com.mcumod.phases.outriders.entity.Proxima;
import com.mcumod.phases.story.entity.Trooper;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** The two who lead them: how each stands, strikes, and what leaves the hand of the giant when he throws. */
final class LieutenantRenderers {

	private LieutenantRenderers() {
	}

	/** One of them, from the drawing of that name. */
	private abstract static class One<T extends Lieutenant, M extends WalkingModel> extends MobRenderer<T, WalkingModel.State, M> {
		private final Identifier texture;

		One(EntityRendererProvider.Context context, M model, String name, float shadow) {
			super(context, model, shadow);
			texture = McuMod.id("textures/entity/outriders/" + name + ".png");
			addLayer(new Glow<>(this, "outriders", name, state -> state.deathTime > 0 ? 0 : 0.72f + 0.2f * Mth.sin(state.ageInTicks * 0.2f)));
		}

		@Override
		public WalkingModel.State createRenderState() {
			return new WalkingModel.State();
		}

		@Override
		public void extractRenderState(T one, WalkingModel.State state, float partialTick) {
			super.extractRenderState(one, state, partialTick);
			WalkingModel.read(one, state, partialTick);
		}

		@Override
		protected AABB getBoundingBoxForCulling(T one, float partialTick) {
			return super.getBoundingBoxForCulling(one, partialTick).inflate(2, 1.5, 2);
		}

		@Override
		public Identifier getTextureLocation(WalkingModel.State state) {
			return texture;
		}
	}

	static final class GiantModel extends WalkingModel {
		private final ModelPart apron = joint("apron"), skirt = joint("skirt"), hammer = joint("hammer"), top = joint("hammer_head");

		GiantModel(ModelPart root) {
			super(root, "cull_obsidian");
		}

		@Override
		public void setupAnim(State state) {
			super.setupAnim(state);
			stand(state);
			float t = state.time, in = ease(t, 0, 7), stride = Math.min(1f, state.walkAnimationSpeed), step = state.walkAnimationPos * 0.62f;
			// Heavy: he sways from one foot to the other, his hammer up on his shoulder when he waits.
			hips.zRot = Mth.sin(step) * stride * 0.06f;
			chest.zRot = -hips.zRot;
			chest.xRot += 0.10f;
			turn(rightArm, 1, -0.55f - 0.15f * stride, 0, 0.52f);
			turn(rightFore, 1, -0.95f, 0, 0);
			leftArm.zRot -= 0.12f;
			hammer.xRot = 0.05f + 0.03f * Mth.sin(state.ageInTicks * 0.07f);
			top.visible = true;
			switch (state.action) {
				case Trooper.AWAKEN -> {
					float roar = ease(t, 26, 38) * (1 - ease(t, 52, 60));
					crouch(0.7f * (1 - ease(t, 6, 24)));
					turn(rightArm, roar, -0.5f, 0, 1.25f);
					turn(leftArm, roar, -0.5f, 0, -1.25f);
					chest.xRot -= 0.30f * roar;
					head.xRot -= 0.35f * roar;
				}
				case CullObsidian.SLAM -> {
					int sign = OutriderNumbers.SLAM_SIGN;
					float up = ease(t, 0, sign - 8), down = ease(t, sign - 5, sign), back = ease(t, sign + 12, sign + CullObsidian.SLAM_LASTS);
					float hold = up * (1 - back);
					turn(rightArm, hold, Mth.lerp(down, -2.75f, -0.75f), -0.25f, Mth.lerp(down, 0.10f, 0.05f));
					turn(leftArm, hold, Mth.lerp(down, -2.75f, -0.75f), 0.35f, -0.05f);
					turn(rightFore, hold, Mth.lerp(down, -0.5f, -0.1f), 0, 0);
					turn(leftFore, hold, Mth.lerp(down, -0.5f, -0.2f), 0, 0);
					hammer.xRot = Mth.lerp(hold, hammer.xRot, Mth.lerp(down, 1.15f, 0.55f));
					chest.xRot += Mth.lerp(down, -0.32f, 0.62f) * hold;
					head.xRot -= Mth.lerp(down, -0.1f, 0.4f) * hold;
					crouch(0.65f * down * (1 - back));
				}
				case CullObsidian.SWEEP -> {
					int sign = OutriderNumbers.SWEEP_SIGN;
					float draw = ease(t, 0, sign - 4), cut = ease(t, sign - 4, sign + 4), back = ease(t, sign + 7, sign + CullObsidian.SWEEP_LASTS), hold = draw * (1 - back);
					turn(rightArm, hold, -1.45f, Mth.lerp(cut, 1.0f, -1.0f), 0.05f);
					turn(rightFore, hold, -0.15f, 0, 0);
					hammer.xRot = Mth.lerp(hold, hammer.xRot, 1.35f);
					turn(leftArm, hold, -0.5f, 0, -1.0f);
					chest.yRot += Mth.lerp(cut, 0.75f, -0.75f) * hold;
					head.yRot -= chest.yRot * 0.8f;
					crouch(0.3f * hold);
				}
				case CullObsidian.HURL -> {
					int sign = OutriderNumbers.HAMMER_SIGN;
					float whirl = t < sign ? ease(t, 2, 8) * (1 - ease(t, sign - 4, sign)) : 0, cast = ease(t, sign - 4, sign + 1), last = sign + 2 * OutriderNumbers.CHAIN_OUT + 5, back = ease(t, last, sign + CullObsidian.HURL_LASTS);
					turn(rightArm, in * (1 - back), Mth.lerp(cast, -2.6f + 0.25f * Mth.sin(t * 0.9f), -1.5f), Mth.lerp(cast, 0, -0.2f), 0.3f + 0.3f * Mth.cos(t * 0.9f) * whirl);
					turn(rightFore, in * (1 - back), Mth.lerp(cast, -0.5f, -0.1f), 0, 0);
					hammer.xRot = Mth.lerp(back, 1.4f, hammer.xRot);
					hammer.yRot = t * 0.9f * whirl;
					turn(leftArm, in * (1 - back), Mth.lerp(cast, -1.2f, 0.6f), 0, -0.4f);
					chest.yRot += Mth.lerp(cast, 0.4f, -0.35f) * (1 - back);
					chest.xRot += 0.25f * cast * (1 - back);
					head.yRot -= chest.yRot;
					top.visible = t < sign + 0.5f || t > last;
				}
				case Lieutenant.JUMP -> leap(this, t / 16f);
				case Trooper.STAGGER, Trooper.DAZED -> reel(state);
				default -> { }
			}
			apron.xRot = -Math.max(0, -Math.min(rightLeg.xRot, leftLeg.xRot)) * 0.55f - chest.xRot * 0.1f;
			skirt.xRot = Math.max(0, Math.max(rightLeg.xRot, leftLeg.xRot)) * 0.55f + 0.03f;
		}
	}

	static final class LanceModel extends WalkingModel {
		private final ModelPart cape = joint("cape"), spear = joint("spear");

		LanceModel(ModelPart root) {
			super(root, "proxima");
		}

		@Override
		public void setupAnim(State state) {
			super.setupAnim(state);
			stand(state);
			float t = state.time, in = ease(t, 0, 6), stride = Math.min(1f, state.walkAnimationSpeed), air = Mth.sin(state.ageInTicks * 0.09f), fly = 0.10f + 0.5f * stride + 0.03f * air;
			// The spear upright beside her; carried low as soon as she moves.
			turn(rightArm, 1, Mth.lerp(stride, -0.45f, -0.15f), 0, Mth.lerp(stride, 0.62f, 0.25f));
			turn(rightFore, 1, Mth.lerp(stride, -0.85f, -0.75f), 0, 0);
			spear.xRot = Mth.lerp(stride, -0.30f, 0.95f);
			spear.zRot = -0.85f * (1 - stride); // the arm held out leans it towards her face
			switch (state.action) {
				case Trooper.AWAKEN -> {
					float raise = ease(t, 22, 34) * (1 - ease(t, 50, 60));
					crouch(0.8f * (1 - ease(t, 8, 24)));
					turn(rightArm, raise, -2.75f, 0, 0.25f);
					turn(rightFore, raise, -0.15f, 0, 0);
					spear.xRot = Mth.lerp(raise, spear.xRot, 1.35f);
					turn(leftArm, raise, 0.3f, 0, -0.7f);
				}
				case Proxima.BOLTS -> {
					// Held level at the shoulder, both hands on it.
					float whole = OutriderNumbers.BOLT_SIGN + Proxima.BOLTS_LAST, into = t % whole, kick = into < OutriderNumbers.BOLT_SIGN ? 0 : 1 - ease(into, OutriderNumbers.BOLT_SIGN, OutriderNumbers.BOLT_SIGN + 8);
					aim(in, state);
					rightArm.xRot += 0.35f * kick;
					leftArm.xRot += 0.25f * kick;
					chest.xRot -= 0.12f * kick;
					fly += 0.25f * kick;
				}
				case Trooper.WIND_UP -> {
					crouch(0.6f * in);
					chest.yRot += 0.75f * in;
					head.yRot -= 0.7f * in;
					turn(rightArm, in, 0.55f, 0, 0.35f);
					turn(rightFore, in, -1.65f, 0, 0);
					spear.xRot = Mth.lerp(in, spear.xRot, 1.05f + state.xRot * Mth.DEG_TO_RAD);
					turn(leftArm, in, -1.35f, 0.3f, 0);
				}
				case Trooper.LUNGE -> {
					chest.xRot += 0.45f;
					chest.yRot -= 0.35f;
					head.yRot += 0.35f;
					turn(rightArm, 1, -1.45f, 0, 0.05f);
					turn(rightFore, 1, -0.05f, 0, 0);
					spear.xRot = 1.05f;
					turn(leftArm, 1, 0.75f, 0, -0.45f);
					rightLeg.xRot = -0.95f;
					leftLeg.xRot = 0.85f;
					fly = 1.2f;
				}
				case Proxima.DIVE -> {
					crouch(1.05f * in);
					chest.xRot += 0.35f * in;
					turn(rightArm, in, 0.45f, 0, 0.75f);
					turn(rightFore, in, -0.55f, 0, 0);
					spear.xRot = Mth.lerp(in, spear.xRot, 1.7f);
					turn(leftArm, in, -0.9f, 0, -0.3f);
				}
				case Proxima.FALL -> {
					float down = ease(t, Proxima.FALLS - 6, Proxima.FALLS), stay = ease(t, Proxima.FALLS, Proxima.FALLS + 9);
					turn(rightArm, 1, Mth.lerp(down, -2.9f, -0.85f), 0, 0.15f);
					turn(leftArm, 1, Mth.lerp(down, -2.7f, -0.75f), 0.3f, -0.1f);
					turn(rightFore, 1, Mth.lerp(down, -0.3f, -0.2f), 0, 0);
					spear.xRot = Mth.lerp(down, 2.6f, 2.35f);
					chest.xRot += Mth.lerp(down, -0.25f, 0.55f) * (1 - stay);
					rightLeg.xRot = Mth.lerp(down, 0.7f, -0.9f) * (1 - stay);
					leftLeg.xRot = Mth.lerp(down, -0.4f, 0.5f) * (1 - stay);
					rightShin.xRot = 0.9f * (1 - stay);
					fly = Mth.lerp(down, 0.3f, 1.4f) * (1 - stay) + 0.1f;
				}
				case Lieutenant.JUMP -> {
					leap(this, t / 16f);
					fly = 0.9f;
				}
				case Trooper.STAGGER, Trooper.DAZED -> reel(state);
				default -> { }
			}
			cape.xRot = fly - chest.xRot * 0.4f;
		}

		private void aim(float in, State state) {
			float pitch = state.xRot * Mth.DEG_TO_RAD;
			chest.yRot += 0.55f * in;
			head.yRot -= 0.55f * in;
			turn(rightArm, in, -0.95f + pitch, -0.45f, 0.35f);
			turn(rightFore, in, -0.95f, 0, 0);
			spear.xRot = Mth.lerp(in, spear.xRot, 1.90f);
			turn(leftArm, in, -1.45f + pitch, 0.15f, 0.05f);
			turn(leftFore, in, -0.15f, 0, 0);
			crouch(0.3f * in);
		}
	}

	/** Through the air: arms out, one knee up. */
	private static void leap(WalkingModel model, float part) {
		float up = Mth.clamp(part, 0f, 1f);
		model.joint("right_leg").xRot = Mth.lerp(up, 0.5f, -0.9f);
		model.joint("left_leg").xRot = Mth.lerp(up, -0.9f, 0.3f);
		model.joint("right_shin").xRot = 0.6f;
		model.joint("left_shin").xRot = 0.9f;
		JointedModel.turn(model.joint("left_arm"), 1, -0.7f, 0, -0.9f);
	}

	static final class Giant extends One<CullObsidian, GiantModel> {
		Giant(EntityRendererProvider.Context context) {
			super(context, new GiantModel(context.bakeLayer(JointedModel.location("cull_obsidian"))), "cull_obsidian", 1.1f);
		}

		@Override
		protected void scale(WalkingModel.State state, PoseStack pose) {
			pose.scale(1.55f, 1.55f, 1.55f);
		}
	}

	static final class Lance extends One<Proxima, LanceModel> {
		Lance(EntityRendererProvider.Context context) {
			super(context, new LanceModel(context.bakeLayer(JointedModel.location("proxima"))), "proxima", 0.5f);
		}

		@Override
		protected void scale(WalkingModel.State state, PoseStack pose) {
			pose.scale(1.05f, 1.05f, 1.05f);
		}
	}
}
