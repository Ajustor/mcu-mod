package com.mcumod.client.render.hela;

import com.mcumod.McuMod;
import com.mcumod.phases.hela.entity.Hela;
import com.mcumod.phases.hela.entity.HelaRules;
import com.mcumod.phases.story.entity.Trooper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;

/** Hela: her hair falls on her shoulders until it folds up into antlers; her cape follows, and her left hand shows what she caught. */
class HelaRenderer extends MobRenderer<Hela, WalkingModel.State, HelaRenderer.Model> {

	private static final Identifier TEXTURE = McuMod.id("textures/entity/hela/hela.png");
	private static final List<String> ANTLERS = List.of("top", "front", "side", "low", "back");
	/** When her hands reach her hair, and when the last antler is out. */
	private static final float FOLDS = 15, OUT = 46;

	static final class Model extends WalkingModel {
		private final ModelPart cowl = joint("cowl"), hair = joint("hair"), mane = joint("mane"), rightLock = joint("right_lock"), leftLock = joint("left_lock"), cape = joint("cape"), capeLow = joint("cape_low");

		Model(ModelPart root) {
			super(root, "hela");
		}

		@Override
		public void setupAnim(State state) {
			super.setupAnim(state);
			stand(state);
			float t = state.time, in = ease(t, 0, 6), stride = Math.min(1f, state.walkAnimationSpeed), air = Mth.sin(state.ageInTicks * 0.09f);
			// At rest she holds herself very straight, one hand open.
			turn(leftArm, 1 - stride, -0.12f, 0, -0.32f);
			turn(leftFore, 1 - stride, -0.55f, 0, 0.12f);
			float fly = 0.1f + stride * 0.55f + air * 0.03f;
			switch (state.action) {
				case Trooper.AWAKEN -> {
					if (state.crowned) fold(t);
					else {
						emerge(ease(t, 0, 34));
						float open = ease(t, 26, 40) * (1 - ease(t, 52, 60));
						turn(rightArm, open, -0.35f, 0, 0.95f);
						turn(leftArm, open, -0.35f, 0, -0.95f);
						head.xRot += 0.5f * (1 - ease(t, 24, 40));
						fly += 0.3f * open;
					}
				}
				case Hela.SPIKES -> {
					// The hand goes down, closes, and pulls them out of the ground.
					float pull = ease(t, HelaRules.SPIKE_SIGN - 6, HelaRules.SPIKE_SIGN);
					turn(leftArm, in, Mth.lerp(pull, -0.75f, -2.5f), 0, Mth.lerp(pull, -0.2f, 0.25f)); // raised, it opens the other way round
					turn(leftFore, in, Mth.lerp(pull, -0.1f, -0.5f), 0, 0);
					chest.xRot += in * Mth.lerp(pull, 0.28f, -0.14f);
					crouch(0.25f * in * (1 - pull));
				}
				case Hela.FAN -> {
					float draw = ease(t, 0, HelaRules.FAN_SIGN - 4), let = ease(t, HelaRules.FAN_SIGN - 2, HelaRules.FAN_SIGN + 3);
					turn(rightArm, in, Mth.lerp(let, -1.05f, -1.5f), Mth.lerp(let, -0.85f * draw, 0.9f), 0.05f);
					turn(rightFore, in, Mth.lerp(let, -0.55f * draw, -0.1f), 0, 0);
					turn(leftArm, in, 0.4f, 0, -0.5f);
					chest.yRot += Mth.lerp(let, 0.5f * draw, -0.45f);
					head.yRot -= chest.yRot;
				}
				case Hela.SLASH -> {
					float draw = ease(t, 0, HelaRules.SLASH_SIGN - 3), spin = ease(t, HelaRules.SLASH_SIGN - 3, HelaRules.SLASH_SIGN + 5);
					turn(rightArm, in, -1.45f, Mth.lerp(spin, 0.9f * draw, -0.3f), 0.1f);
					turn(rightFore, in, -0.1f, 0, 0);
					turn(leftArm, in, -0.5f, 0, -1.1f);
					hips.yRot = Mth.lerp(spin, 0.7f * draw, -Mth.TWO_PI);
					crouch(0.3f * in * (1 - ease(t, 20, 26)));
					fly += 0.75f * spin * (1 - ease(t, 20, 26));
				}
				case Trooper.WIND_UP -> {
					crouch(0.55f * in);
					chest.xRot += 0.3f * in;
					turn(rightArm, in, 0.75f, 0, 0.35f);
					turn(rightFore, in, -1.25f, 0, 0);
					turn(leftArm, in, -1.15f, 0, -0.15f);
				}
				case Trooper.LUNGE -> {
					chest.xRot += 0.5f;
					turn(rightArm, 1, -1.75f, 0, 0);
					turn(rightFore, 1, 0, 0, 0);
					turn(leftArm, 1, 0.8f, 0, -0.5f);
					rightLeg.xRot = -0.9f;
					leftLeg.xRot = 0.8f;
					fly = 1.15f;
				}
				case Hela.WALLS -> {
					float up = ease(t, 0, 24), down = ease(t, HelaRules.WALL_SIGN - 4, HelaRules.WALL_SIGN + 2);
					turn(rightArm, in, Mth.lerp(down, -0.5f - 2.1f * up, -1.25f), 0.8f * down, Mth.lerp(down, 0.35f - 0.95f * up, 0.1f));
					turn(leftArm, in, Mth.lerp(down, -0.5f - 2.1f * up, -1.25f), -0.8f * down, -Mth.lerp(down, 0.35f - 0.95f * up, 0.1f));
					turn(rightFore, in, -0.35f, 0, 0);
					turn(leftFore, in, -0.35f, 0, 0);
					chest.xRot += Mth.lerp(down, -0.16f * up, 0.22f);
					fly += 0.3f * up;
				}
				case Trooper.STAGGER, Trooper.DAZED -> reel(state);
				default -> { }
			}
			// Held out beside her face, for its owner to see.
			if (!state.held.isEmpty()) {
				turn(leftArm, 1, -1.3f + 0.06f * air, -0.6f, -0.1f);
				turn(leftFore, 1, -0.25f, 0, 0);
			}
			cape.xRot = fly - chest.xRot * 0.6f;
			capeLow.xRot = 0.04f + stride * 0.16f + 0.05f * Mth.sin(state.ageInTicks * 0.09f - 1);
			mane.xRot = 0.03f + stride * 0.18f - Math.min(0, head.xRot) * 0.8f;
			rightLock.xRot = leftLock.xRot = Math.max(0, -head.xRot) * 0.6f + 0.02f * air;
			if (state.action != Trooper.AWAKEN || !state.crowned) antlers(state.crowned ? 1000 : -1);
		}

		/** Both hands go over her hair, from the forehead backwards; it follows them, and comes out. */
		private void fold(float t) {
			float up = ease(t, 0, 10), back = ease(t, 10, 26), away = ease(t, 30, 42);
			float x = Mth.lerp(away, Mth.lerp(back, -2.45f, -2.75f) * up, -0.4f), z = Mth.lerp(away, 0.2f * up, 1.05f);
			float wide = 0.1f + 1.1f * Mth.sin(away * Mth.PI); // on the way down, not in front of her face
			turn(rightArm, 1, x, wide, z);
			turn(leftArm, 1, x, -wide, -z);
			float bend = Mth.lerp(away, Mth.lerp(back, -1.2f, -0.75f) * up, -0.3f);
			turn(rightFore, 1, bend, 0, 0);
			turn(leftFore, 1, bend, 0, 0);
			head.xRot = 0.32f * up * (1 - back) - 0.35f * back * (1 - ease(t, 44, 56));
			head.yRot *= 1 - up;
			chest.xRot = 0.12f * up * (1 - back) - 0.16f * back * (1 - ease(t, 46, 58));
			antlers(t);
		}

		/** @param t ticks since she began, less than 0 while her hair is down */
		private void antlers(float t) {
			float fold = ease(t, FOLDS - 5, FOLDS + 4);
			hair.visible = fold < 1;
			hair.xScale = hair.zScale = 1 - 0.06f * fold;
			hair.yScale = 1 - 0.25f * fold;
			cowl.visible = fold > 0.6f;
			for (int i = 0; i < ANTLERS.size(); i++) {
				float begins = FOLDS + 3 + i * 3.4f, out = ease(t, begins, Math.min(OUT, begins + 15));
				for (int side = -1; side <= 1; side += 2) {
					ModelPart one = joint((side < 0 ? "right_" : "left_") + ANTLERS.get(i));
					one.visible = out > 0.02f;
					one.xScale = one.yScale = one.zScale = 0.1f + 0.9f * out;
					// Lying along the head at first, then they rise, a little too far.
					float bent = (1 - out) * 1.1f - 0.12f * Mth.sin(out * Mth.PI);
					one.xRot = -bent;
					one.zRot = side * bent * 0.4f;
				}
			}
		}
	}

	/** Not worn, only shown. */
	private static final class Hand extends RenderLayer<WalkingModel.State, Model> {
		Hand(RenderLayerParent<WalkingModel.State, Model> parent) {
			super(parent);
		}

		@Override
		public void submit(PoseStack pose, SubmitNodeCollector out, int light, WalkingModel.State state, float yaw, float pitch) {
			if (state.held.isEmpty()) return;
			pose.pushPose();
			getParentModel().follow(pose, "left_fore");
			pose.rotateDegrees(Axis.XP, -90f);
			pose.rotateDegrees(Axis.YP, 180f);
			pose.translate(-0.02f, 0.125f, -0.36f);
			state.held.submit(pose, out, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
			pose.popPose();
		}
	}

	HelaRenderer(EntityRendererProvider.Context context) {
		super(context, new Model(context.bakeLayer(JointedModel.location("hela"))), 0.5f);
		// Barely alight, until she shows what she is; then brighter with every blow she prepares.
		addLayer(new Glow<>(this, "hela", state -> state.crowned ? 0.72f + 0.22f * Mth.sin(state.ageInTicks * 0.2f) : 0.18f));
		addLayer(new Hand(this));
	}

	@Override
	public WalkingModel.State createRenderState() {
		return new WalkingModel.State();
	}

	@Override
	public void extractRenderState(Hela one, WalkingModel.State state, float partialTick) {
		super.extractRenderState(one, state, partialTick);
		WalkingModel.read(one, state, partialTick);
		state.crowned = one.isCrowned();
		itemModelResolver.updateForLiving(state.held, one.caught(), ItemDisplayContext.THIRD_PERSON_LEFT_HAND, one);
	}

	@Override
	protected void scale(WalkingModel.State state, PoseStack pose) {
		pose.scale(1.06f, 1.06f, 1.06f);
	}

	/** Her antlers are wider than she is. */
	@Override
	protected AABB getBoundingBoxForCulling(Hela one, float partialTick) {
		return super.getBoundingBoxForCulling(one, partialTick).inflate(1.4, 1.2, 1.4);
	}

	@Override
	public Identifier getTextureLocation(WalkingModel.State state) {
		return TEXTURE;
	}
}
