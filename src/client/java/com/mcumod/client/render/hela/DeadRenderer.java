package com.mcumod.client.render.hela;

import com.mcumod.McuMod;
import com.mcumod.phases.hela.entity.DeadOne;
import com.mcumod.phases.story.entity.Trooper;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** The dead of Asgard: rusted gold on bones, with a green light behind the eyes. */
class DeadRenderer extends MobRenderer<DeadOne, WalkingModel.State, DeadRenderer.Model> {

	static final class Model extends WalkingModel {
		private static final float STRING = 10.5f, DRAWN = 7.5f;
		private final boolean archer;

		Model(ModelPart root, boolean archer) {
			super(root, archer ? "dead_archer" : "dead_warrior");
			this.archer = archer;
		}

		@Override
		public void setupAnim(State state) {
			super.setupAnim(state);
			stand(state);
			// They no longer hold themselves straight.
			chest.xRot += 0.12f;
			chest.zRot = 0.05f + Mth.sin(state.walkAnimationPos * 0.31f) * 0.05f;
			head.zRot = -0.09f;
			float t = state.time, in = ease(t, 0, 7);
			joint("skirt").xRot = Math.min(1, state.walkAnimationSpeed) * 0.12f;
			if (archer) bow(state, t, in);
			else {
				turn(leftArm, 1, -0.35f, 0.3f, -0.12f);
				turn(leftFore, 1, -0.95f, 0, 0.5f);
				turn(rightFore, 1, -0.5f, 0, 0);
			}
			switch (state.action) {
				case DeadOne.RISE -> {
					float up = ease(t, 0, DeadOne.RISES - 6), reach = 1 - ease(t, 18, DeadOne.RISES);
					emerge(up);
					turn(rightArm, reach, -2.6f + 0.2f * Mth.sin(t * 0.7f), 0, 0.3f);
					turn(leftArm, reach, -2.3f - 0.2f * Mth.sin(t * 0.6f), 0, -0.3f);
					head.xRot = 0.5f * reach;
					chest.zRot += 0.12f * Mth.sin(t * 0.5f) * reach;
				}
				case DeadOne.GUARD -> {
					turn(leftArm, in, -1.05f, 0.5f, -0.05f);
					turn(leftFore, in, -0.85f, 0.2f, 0.75f);
					turn(rightArm, in, 0.35f, 0, 0.3f);
					turn(rightFore, in, -1.0f, 0, 0);
					chest.xRot += 0.14f * in;
					chest.yRot = -0.22f * in;
					head.yRot += 0.22f * in;
				}
				case DeadOne.CUT -> {
					float draw = ease(t, 0, DeadOne.CUT_SIGN - 3), cut = ease(t, DeadOne.CUT_SIGN - 2, DeadOne.CUT_SIGN + 3);
					turn(rightArm, 1, Mth.lerp(cut, -2.7f * draw, -0.55f), Mth.lerp(cut, 0.3f * draw, -0.7f), 0.12f);
					turn(rightFore, 1, Mth.lerp(cut, -0.9f * draw, -0.1f), 0, 0);
					turn(leftArm, 1, 0.25f, 0, -0.65f);
					chest.yRot = Mth.lerp(cut, 0.4f * draw, -0.5f);
					chest.xRot += Mth.lerp(cut, -0.18f * draw, 0.28f);
					head.yRot -= chest.yRot;
				}
				case DeadOne.BREAK, Trooper.STAGGER, Trooper.DAZED -> reel(state);
				default -> { }
			}
		}

		private void bow(State state, float t, float in) {
			ModelPart bow = joint("bow"), arrow = joint("arrow"), top = joint("string_top"), low = joint("string_low");
			boolean draws = state.action == DeadOne.DRAW;
			float drawn = draws ? DRAWN * ease(t, 7, DeadOne.DRAW_SIGN - DeadOne.DRAW_SET) * (t < DeadOne.DRAW_SIGN ? 1 : 0) : 0, look = state.xRot * Mth.DEG_TO_RAD;
			arrow.visible = draws && t > 4 && t < DeadOne.DRAW_SIGN;
			arrow.y -= drawn;
			// The string is two threads: each turns towards the hand, and gets longer.
			top.xRot = (float) Math.atan(drawn / STRING);
			low.xRot = -top.xRot;
			top.zScale = low.zScale = (float) Math.sqrt(1 + drawn * drawn / (STRING * STRING));
			turn(leftArm, 1, -0.3f, 0, -0.1f);
			turn(leftFore, 1, -0.4f, 0, 0);
			if (!draws) return;
			float pull = drawn / DRAWN;
			chest.xRot = Mth.lerp(in, chest.xRot, 0);
			chest.yRot = -0.5f * in;
			head.yRot += 0.5f * in;
			turn(leftArm, in, -Mth.HALF_PI + look, 0.5f, 0);
			turn(leftFore, in, 0, 0, 0);
			turn(rightArm, in, -1.5f + look, Mth.lerp(pull, -0.35f, 0.25f), 0);
			turn(rightFore, in, Mth.lerp(pull, -0.2f, -0.55f), 0, Mth.lerp(pull, 0.35f, 1.5f));
		}
	}

	private final Identifier texture;

	DeadRenderer(EntityRendererProvider.Context context, boolean archer) {
		super(context, new Model(context.bakeLayer(JointedModel.location(archer ? "dead_archer" : "dead_warrior")), archer), 0.45f);
		String name = archer ? "dead_archer" : "dead_warrior";
		texture = McuMod.id("textures/entity/hela/" + name + ".png");
		addLayer(new Glow<>(this, name, state -> state.deathTime > 0 ? 0 : 0.85f + 0.15f * Mth.sin(state.ageInTicks * 0.17f)));
	}

	@Override
	public WalkingModel.State createRenderState() {
		return new WalkingModel.State();
	}

	@Override
	public void extractRenderState(DeadOne one, WalkingModel.State state, float partialTick) {
		super.extractRenderState(one, state, partialTick);
		WalkingModel.read(one, state, partialTick);
	}

	@Override
	protected void scale(WalkingModel.State state, PoseStack pose) {
		pose.scale(0.98f, 0.98f, 0.98f);
	}

	@Override
	public Identifier getTextureLocation(WalkingModel.State state) {
		return texture;
	}
}
