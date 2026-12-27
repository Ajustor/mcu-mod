package com.mcumod.client.render.outriders;

import com.mcumod.McuMod;
import com.mcumod.client.render.hela.Glow;
import com.mcumod.client.render.hela.JointedModel;
import com.mcumod.core.energy.EnergyDome;
import com.mcumod.core.energy.EnergyDomes;
import com.mcumod.phases.outriders.entity.Outrider;
import com.mcumod.phases.outriders.entity.OutriderNumbers;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** The Outriders: at a gallop on four of their limbs, the two small ones folded; upright against whatever they climb, and against the dome. */
class OutriderRenderer extends MobRenderer<Outrider, OutriderRenderer.State, OutriderRenderer.Model> {

	private static final Identifier TEXTURE = McuMod.id("textures/entity/outriders/outrider.png");
	/** From there on they lose their smallest pieces, then a good many more and the light in them, then all but the shape of them: they come by the dozen. */
	private static final double NEAR = 12, FAR = 24, FARTHEST = 44;

	static final class State extends LivingEntityRenderState {
		private int action, detail;
		private float time, climbs, lean;
		private boolean left;
	}

	static final class Model extends JointedModel<State> {
		private static final float RAD = Mth.DEG_TO_RAD;
		private final ModelPart body = joint("body"), chest = joint("chest"), spine = joint("spine"), rump = joint("rump"), neck = joint("neck"), head = joint("head"), jaw = joint("jaw"),
				rightArm = joint("right_arm"), leftArm = joint("left_arm"), rightFore = joint("right_fore"), leftFore = joint("left_fore"), rightSmall = joint("right_small"), leftSmall = joint("left_small"),
				rightGrip = joint("right_grip"), leftGrip = joint("left_grip"), rightLeg = joint("right_leg"), leftLeg = joint("left_leg"), rightShin = joint("right_shin"), leftShin = joint("left_shin"),
				rightFoot = joint("right_foot"), leftFoot = joint("left_foot");
		private final List<ModelPart> tiny = small("outrider", 0.6f), small = small("outrider", 2.1f), most = small("outrider", 7f);

		Model(ModelPart root) {
			super(root, "outrider");
		}

		private void pair(ModelPart right, ModelPart left, float x, float z) {
			right.xRot = left.xRot = x * RAD;
			right.zRot = z * RAD;
			left.zRot = -z * RAD;
		}

		@Override
		public void setupAnim(State state) {
			super.setupAnim(state);
			for (ModelPart one : most) one.visible = true;
			for (ModelPart one : state.detail == 0 ? List.<ModelPart>of() : state.detail == 1 ? tiny : state.detail == 2 ? small : most) one.visible = false;
			float t = state.time, age = state.ageInTicks, breath = Mth.sin(age * 0.14f), stride = Math.min(1f, state.walkAnimationSpeed * 1.3f), beat = state.walkAnimationPos * 0.62f;
			boolean hangs = state.action == Outrider.CLING;
			// Low on its four, the shoulders higher than the rump.
			pair(rightArm, leftArm, -4, 34);
			pair(rightFore, leftFore, -15, -34);
			pair(rightSmall, leftSmall, -36 + 4 * breath, 38);
			pair(rightGrip, leftGrip, -44 - 5 * breath, -44);
			pair(rightLeg, leftLeg, -15, 18);
			pair(rightShin, leftShin, 52, 0);
			pair(rightFoot, leftFoot, -38, -14);
			chest.xRot += 0.03f * breath;
			neck.xRot = 0.34f + 0.05f * breath;
			neck.zRot = 0.05f * Mth.sin(age * 0.09f);
			// It has no eyes: it swings its head from side to side, and turns to what it smells.
			neck.yRot = Mth.clamp(state.yRot, -50, 50) * RAD * 0.45f + 0.10f * Mth.sin(age * 0.11f) * (1 - stride);
			head.yRot = Mth.clamp(state.yRot, -50, 50) * RAD * 0.45f;
			head.xRot = -0.10f + state.xRot * RAD * 0.5f;
			jaw.xRot = 0.32f + 0.10f * breath + 0.12f * stride;
			if (stride > 0.02f) gallop(beat, stride);
			switch (state.action) {
				case Outrider.SPRING -> {
					float low = ease(t, 0, 9), shake = Mth.sin(t * 1.9f) * 0.03f * low;
					crouch(low);
					rump.xRot += -0.22f * low;
					chest.xRot += 0.20f * low;
					neck.xRot -= 0.40f * low;
					head.xRot -= 0.12f * low - shake;
					jaw.xRot = 0.35f + 0.45f * low + shake;
					turn(rightSmall, low, -1.35f, 0, 0.95f);
					turn(leftSmall, low, -1.35f, 0, -0.95f);
				}
				case Outrider.LEAP -> {
					float up = Mth.clamp(t / 14f, 0f, 1f), out = ease(t, 0, 4);
					body.xRot = Mth.lerp(up, -0.42f, 0.34f) * (1 - state.climbs);
					turn(rightArm, out, -1.55f, 0.1f, 0.42f);
					turn(leftArm, out, -1.40f, -0.1f, -0.42f);
					turn(rightFore, out, -0.35f, 0, -0.15f);
					turn(leftFore, out, -0.45f, 0, 0.15f);
					turn(rightSmall, out, -1.3f, 0, 0.8f);
					turn(leftSmall, out, -1.3f, 0, -0.8f);
					turn(rightGrip, out, -0.5f, 0, -0.3f);
					turn(leftGrip, out, -0.5f, 0, 0.3f);
					turn(rightLeg, out, Mth.lerp(up, 1.05f, -0.35f), 0, 0.2f);
					turn(leftLeg, out, Mth.lerp(up, 0.95f, -0.45f), 0, -0.2f);
					turn(rightShin, out, 0.3f, 0, 0);
					turn(leftShin, out, 0.35f, 0, 0);
					rump.xRot += 0.18f * (1 - up);
					neck.xRot = -0.05f;
					jaw.xRot = 0.95f;
				}
				case Outrider.CLAW -> {
					ModelPart arm = state.left ? leftArm : rightArm, fore = state.left ? leftFore : rightFore, other = state.left ? rightArm : leftArm;
					float side = state.left ? -1 : 1, draw = ease(t, 0, OutriderNumbers.CLAW_SIGN - 2), cut = ease(t, OutriderNumbers.CLAW_SIGN - 2, OutriderNumbers.CLAW_SIGN + 3), back = ease(t, OutriderNumbers.CLAW_SIGN + 5, Outrider.CLAW_LASTS);
					float in = Math.max(draw, cut) * (1 - back);
					body.xRot = -0.38f * in;
					turn(arm, in, Mth.lerp(cut, -2.3f, -0.9f), side * Mth.lerp(cut, -0.5f, 0.7f), side * Mth.lerp(cut, 1.0f, -0.25f));
					turn(fore, in, Mth.lerp(cut, -0.9f, -0.15f), 0, 0);
					other.xRot -= 0.1f * in;
					chest.yRot += side * Mth.lerp(cut, 0.30f, -0.35f) * in;
					neck.xRot = Mth.lerp(in, neck.xRot, 0.1f);
					jaw.xRot = 0.35f + 0.6f * in;
				}
				case Outrider.CLING -> cling(state);
				default -> { }
			}
			if (state.climbs > 0 && !hangs) {
				// Hand over hand.
				float up = age * 0.55f, in = state.climbs;
				turn(rightArm, in, -1.5f + 0.7f * Mth.sin(up), 0, 0.5f);
				turn(leftArm, in, -1.5f - 0.7f * Mth.sin(up), 0, -0.5f);
				turn(rightSmall, in, -1.1f - 0.4f * Mth.sin(up), 0, 0.8f);
				turn(leftSmall, in, -1.1f + 0.4f * Mth.sin(up), 0, -0.8f);
				turn(rightLeg, in, -0.5f - 0.6f * Mth.sin(up), 0, 0.45f);
				turn(leftLeg, in, -0.5f + 0.6f * Mth.sin(up), 0, -0.45f);
			}
			if (state.deathTime > 0) {
				float gone = Math.min(1, state.deathTime / 14f);
				for (ModelPart limb : new ModelPart[]{rightArm, leftArm, rightLeg, leftLeg, rightSmall, leftSmall}) limb.xRot = Mth.lerp(gone, limb.xRot, -0.9f);
				rightFore.xRot = leftFore.xRot = Mth.lerp(gone, -0.2f, -1.4f);
			}
		}

		/** The two in front together, then the two behind, a little apart; the back bends and stretches between them. */
		private void gallop(float beat, float in) {
			float front = Mth.sin(beat), front2 = Mth.sin(beat - 0.55f), hind = Mth.sin(beat + 2.5f), hind2 = Mth.sin(beat + 2.0f), bend = Mth.cos(beat + 0.4f);
			body.y -= 1.5f * Math.max(0, Mth.sin(beat + 1.1f)) * in;
			body.xRot += 0.09f * bend * in;
			chest.xRot += -0.14f * bend * in;
			rump.xRot += 0.24f * bend * in;
			rightArm.xRot -= 1.0f * front * in;
			leftArm.xRot -= 1.0f * front2 * in;
			rightFore.xRot -= 0.85f * Math.max(0, Mth.cos(beat)) * in;
			leftFore.xRot -= 0.85f * Math.max(0, Mth.cos(beat - 0.55f)) * in;
			rightArm.zRot -= 0.22f * in;
			leftArm.zRot += 0.22f * in;
			rightLeg.xRot -= 0.95f * hind * in;
			leftLeg.xRot -= 0.95f * hind2 * in;
			rightShin.xRot += 0.6f * Math.max(0, Mth.cos(beat + 2.5f)) * in;
			leftShin.xRot += 0.6f * Math.max(0, Mth.cos(beat + 2.0f)) * in;
			rightFoot.xRot += 0.45f * Math.max(0, -hind) * in;
			leftFoot.xRot += 0.45f * Math.max(0, -hind2) * in;
			turn(rightSmall, in, 0.15f + 0.25f * front, 0, 0.35f);
			turn(leftSmall, in, 0.15f + 0.25f * front2, 0, -0.35f);
			neck.xRot += (0.10f - 0.14f * bend) * in;
			head.xRot -= 0.10f * in;
		}

		private void crouch(float in) {
			body.y += 3.4f * in;
			for (int side = -1; side <= 1; side += 2) {
				turn(side < 0 ? rightArm : leftArm, in, 0.35f, 0, -side * 0.95f);
				turn(side < 0 ? rightFore : leftFore, in, -0.75f, 0, side * 0.85f);
				turn(side < 0 ? rightLeg : leftLeg, in, -0.75f, 0, -side * 0.45f);
				turn(side < 0 ? rightShin : leftShin, in, 1.45f, 0, 0);
				turn(side < 0 ? rightFoot : leftFoot, in, -0.70f, 0, side * 0.3f);
			}
		}

		/** Spread out against the dome: it holds with five of its limbs, and tears with the sixth. */
		private void cling(State state) {
			float t = state.time, up = Mth.sin(t * 0.28f), moves = t % 50 < 22 ? 1 : 0.25f;
			turn(rightArm, 1, -1.75f + 0.35f * up * moves, 0, 0.75f);
			turn(leftArm, 1, -1.75f - 0.35f * up * moves, 0, -0.75f);
			turn(rightFore, 1, -0.35f, 0, -0.45f);
			turn(leftFore, 1, -0.35f, 0, 0.45f);
			turn(rightSmall, 1, -1.0f, 0, 1.05f);
			turn(leftSmall, 1, -1.0f, 0, -1.05f);
			turn(rightGrip, 1, -0.5f, 0, -0.7f);
			turn(leftGrip, 1, -0.5f, 0, 0.7f);
			turn(rightLeg, 1, -0.55f - 0.3f * up * moves, 0, 0.75f);
			turn(leftLeg, 1, -0.55f + 0.3f * up * moves, 0, -0.75f);
			turn(rightShin, 1, 1.15f, 0, -0.3f);
			turn(leftShin, 1, 1.15f, 0, 0.3f);
			// One blow after the other, right then left.
			float beat = t % 20, draw = ease(beat, 2, 13), hit = ease(beat, 13, 16), in = Math.max(draw, hit) * (1 - ease(beat, 17, 20));
			boolean left = (int) (t / 20) % 2 == 1;
			float side = left ? -1 : 1;
			turn(left ? leftArm : rightArm, in, Mth.lerp(hit, -1.9f, -1.35f), side * Mth.lerp(hit, -0.7f, 0.3f), side * Mth.lerp(hit, 1.5f, 0.35f));
			turn(left ? leftFore : rightFore, in, Mth.lerp(hit, 0.5f, -0.6f), 0, 0);
			chest.yRot += side * 0.22f * in * (1 - 2 * hit);
			neck.xRot = -0.35f + 0.15f * Mth.sin(t * 0.33f);
			neck.yRot = 0.35f * Mth.sin(t * 0.21f);
			jaw.xRot = 0.55f + 0.35f * Mth.sin(t * 0.5f);
		}
	}

	OutriderRenderer(EntityRendererProvider.Context context) {
		super(context, new Model(context.bakeLayer(JointedModel.location("outrider"))), 0.8f);
		addLayer(new Glow<>(this, "outriders", "outrider", state -> state.detail > 1 || state.deathTime > 0 ? 0 : 0.75f + 0.2f * Mth.sin(state.ageInTicks * 0.25f)));
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Outrider one, State state, float partialTick) {
		super.extractRenderState(one, state, partialTick);
		state.action = one.action();
		state.time = one.actionTime() + partialTick;
		state.left = (one.getId() + one.tickCount / 40) % 2 == 0;
		state.detail = state.distanceToCameraSq < NEAR * NEAR ? 0 : state.distanceToCameraSq < FAR * FAR ? 1 : state.distanceToCameraSq < FARTHEST * FARTHEST ? 2 : 3;
		state.climbs = one.climbs(partialTick);
		state.lean = 0;
		if (state.action != Outrider.CLING && state.climbs <= 0) return;
		for (EnergyDome dome : EnergyDomes.all(one.level())) {
			if (Math.abs(dome.sphere().beyond(one.position())) < 3) state.lean = (float) Math.toDegrees(Math.asin(dome.sphere().outwards(one.position()).y));
		}
	}

	/** Against a wall it is the wall that is under its feet. */
	@Override
	protected void setupRotations(State state, PoseStack pose, float yaw, float scale) {
		super.setupRotations(state, pose, yaw, scale);
		if (state.climbs <= 0) return;
		float middle = state.boundingBoxHeight / 2;
		pose.translate(0, middle * state.climbs, 0);
		pose.rotateDegrees(Axis.XP, (90 - state.lean) * state.climbs);
		pose.translate(0, -middle * state.climbs, 0);
	}

	@Override
	protected AABB getBoundingBoxForCulling(Outrider one, float partialTick) {
		return super.getBoundingBoxForCulling(one, partialTick).inflate(1.2, 1, 1.2);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURE;
	}
}
