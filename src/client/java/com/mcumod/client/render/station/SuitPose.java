package com.mcumod.client.render.station;

import com.mcumod.core.suit.SuitMotion.Frame;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * How an empty suit holds itself in the air, over the pose it has when it stands: at rest it changes nothing. The arms, the legs and the eyes
 * are those of a player who flies in one, see {@code BodyAnim}; the bent knees are those of whoever crouches.
 *
 * @param limbs   of somebody a part is about to close on, as {@code BodyAnim.standing} gives them, or null
 * @param gesture of one that aims at somebody or is out of power, or null
 */
public record SuitPose(Frame frame, float[] limbs, Gesture gesture) {

	/**
	 * @param target      as the model sees it, see {@link SuitJets#seen}, or null
	 * @param right       how far that arm is stretched towards it, 0 to 1; left: the other one
	 * @param recoilRight how far a shot has thrown that arm back, 0 to 1; recoilLeft: the other one
	 * @param slump       how far it hangs its head, 0 to 1
	 * @param legs        how far the right leg is in front of the left one, radians
	 */
	public record Gesture(Vec3 target, float right, float left, float recoilRight, float recoilLeft, float slump, float legs) {
	}

	public SuitPose(Frame frame, float[] limbs) {
		this(frame, limbs, null);
	}

	/** The body turns around this height. */
	private static final float HIPS = 0.9f;

	/** Leans the whole body, whose feet are at the origin and which is turned already. */
	public void lean(PoseStack pose) {
		if (limbs == null) lean(frame, pose);
	}

	static void lean(Frame frame, PoseStack pose) {
		pose.translate(0f, HIPS, 0f);
		pose.rotateDegrees(Axis.ZP, -frame.roll());
		pose.rotateDegrees(Axis.XP, -frame.lean());
		pose.translate(0f, -HIPS, 0f);
	}

	/** Last word on the limbs, after the vanilla animation. */
	public void apply(HumanoidModel<?> model) {
		if (limbs != null) {
			follow(model, 1 - frame.air());
			return;
		}
		float air = frame.air(), bent = frame.crouch(), open = frame.open();
		arm(model.rightArm, air, 0.12f - 0.35f * open, 0.12f + open);
		arm(model.leftArm, air, 0.12f - 0.35f * open, -0.12f - open);
		model.rightLeg.xRot = Mth.lerp(air, model.rightLeg.xRot, 0.1f) - frame.kick() * 1.15f;
		model.leftLeg.xRot = Mth.lerp(air, model.leftLeg.xRot, 0.02f) - frame.kick() * 0.8f;
		model.head.xRot = Math.max(-1.45f, model.head.xRot - frame.lean() * Mth.DEG_TO_RAD * 0.9f);
		if (bent > 0f) crouch(model, bent);
		if (gesture == null) return;
		model.head.xRot += 0.62f * gesture.slump;
		model.head.zRot += 0.09f * gesture.slump;
		model.rightLeg.xRot -= gesture.legs;
		model.leftLeg.xRot += 0.7f * gesture.legs;
		if (gesture.target == null) return;
		aim(model.rightArm, gesture.right, gesture.recoilRight);
		aim(model.leftArm, gesture.left, gesture.recoilLeft);
	}

	/** Straight at the target from the shoulder, wherever that is by now. */
	private void aim(ModelPart arm, float far, float recoil) {
		if (far <= 0f) return;
		Vec3 way = gesture.target.subtract(arm.x / 16, arm.y / 16, arm.z / 16).normalize();
		arm.xRot = Mth.lerp(far, arm.xRot, -(float) Math.acos(way.y) - 0.42f * recoil);
		arm.yRot = Mth.rotLerpRad(far, arm.yRot, (float) Math.atan2(-way.x, -way.z));
		arm.zRot = Mth.lerp(far, arm.zRot, 0f);
		arm.z += 1.6f * recoil * far;
	}

	private static void crouch(HumanoidModel<?> model, float bent) {
		// One foot in front, the other behind: the hips come down by as much as that takes.
		float apart = 0.42f * bent, down = 12 * (1 - Mth.cos(apart));
		model.rightLeg.xRot -= apart;
		model.leftLeg.xRot += apart;
		for (ModelPart part : new ModelPart[]{model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg}) part.y += down;
		model.body.xRot += 0.5f * bent;
		model.head.y += 4.2f * bent;
		model.body.y += 3.2f * bent;
		for (ModelPart arm : new ModelPart[]{model.rightArm, model.leftArm}) {
			arm.y += 3.2f * bent;
			arm.xRot += 0.55f * bent;
		}
		model.rightLeg.z += 4 * bent;
		model.leftLeg.z += 4 * bent;
	}

	private static void arm(ModelPart arm, float air, float x, float z) {
		arm.xRot = Mth.lerp(air, arm.xRot, x);
		arm.yRot = Mth.lerp(air, arm.yRot, 0f);
		arm.zRot = Mth.lerp(air, arm.zRot, z);
	}

	/** Lines up with the head, the arms and the legs of that body. */
	private void follow(HumanoidModel<?> model, float near) {
		model.head.xRot += limbs[0] * near;
		model.head.yRot += limbs[1] * near;
		model.rightArm.setRotation(limbs[2] * near, limbs[3] * near, limbs[4] * near);
		model.leftArm.setRotation(limbs[5] * near, limbs[6] * near, limbs[7] * near);
		model.rightLeg.zRot += limbs[8] * near;
		model.leftLeg.zRot -= limbs[8] * near;
	}
}
