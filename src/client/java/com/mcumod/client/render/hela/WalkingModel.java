package com.mcumod.client.render.hela;

import com.mcumod.phases.story.entity.Trooper;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.util.Mth;

/** What Hela and her dead have in common: hips, a chest, a head, and limbs in two pieces. */
public abstract class WalkingModel extends JointedModel<WalkingModel.State> {

	public static class State extends LivingEntityRenderState {
		public int action;
		public float time;
		boolean crowned;
		/** What the left hand shows, if anything. */
		final ItemStackRenderState held = new ItemStackRenderState();
	}

	protected final ModelPart hips = joint("hips"), chest = joint("chest"), head = joint("head"), rightArm = joint("right_arm"), leftArm = joint("left_arm"), rightFore = joint("right_fore"), leftFore = joint("left_fore"),
			rightLeg = joint("right_leg"), leftLeg = joint("left_leg"), rightShin = joint("right_shin"), leftShin = joint("left_shin");

	protected WalkingModel(ModelPart root, String name) {
		super(root, name);
	}

	/** Walks, breathes, and looks where it must. */
	protected void stand(State state) {
		float stride = Math.min(1f, state.walkAnimationSpeed), step = state.walkAnimationPos * 0.62f, breath = Mth.sin(state.ageInTicks * 0.07f);
		float swing = Mth.cos(step) * stride;
		rightLeg.xRot = swing * 0.85f;
		leftLeg.xRot = -swing * 0.85f;
		// The knee bends while the leg comes forward.
		rightShin.xRot = Math.max(0, -Mth.sin(step)) * stride * 1.1f + 0.04f;
		leftShin.xRot = Math.max(0, Mth.sin(step)) * stride * 1.1f + 0.04f;
		rightLeg.zRot = 0.04f;
		leftLeg.zRot = -0.04f;
		rightArm.xRot = -swing * 0.5f;
		leftArm.xRot = swing * 0.5f;
		rightArm.zRot = 0.1f + breath * 0.02f;
		leftArm.zRot = -0.1f - breath * 0.02f;
		rightFore.xRot = leftFore.xRot = -0.25f;
		chest.xRot = 0.02f + breath * 0.012f + stride * 0.06f;
		hips.y += Math.abs(Mth.sin(step)) * stride * -0.5f;
		head.yRot = state.yRot * Mth.DEG_TO_RAD;
		head.xRot = state.xRot * Mth.DEG_TO_RAD - chest.xRot;
	}

	/** Knees and hips give way, and the feet stay where they are. */
	protected void crouch(float in) {
		hips.y += 3.4f * in;
		rightLeg.xRot -= 0.75f * in;
		leftLeg.xRot -= 0.45f * in;
		rightShin.xRot += 1.25f * in;
		leftShin.xRot += 1.05f * in;
	}

	/** Out of the ground, up to where it stands. */
	void emerge(float in) {
		hips.y += 34 * (1 - in);
	}

	/** Hit so hard that it cannot stand straight. */
	protected void reel(State state) {
		float in = Mth.clamp(state.time / 5f, 0f, 1f), sway = Mth.sin(state.ageInTicks * 0.35f) * 0.08f;
		turn(chest, in, 0.35f, sway, sway);
		turn(rightArm, in, 0.3f, 0, 0.5f);
		turn(leftArm, in, 0.3f, 0, -0.5f);
		head.xRot += 0.35f * in;
		crouch(0.35f * in);
	}

	public static void read(Trooper one, State state, float partialTick) {
		state.action = one.action();
		state.time = one.actionTime() + partialTick;
	}
}
