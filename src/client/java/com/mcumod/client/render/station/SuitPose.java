package com.mcumod.client.render.station;

import com.mcumod.core.suit.SuitMotion.Frame;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * How an empty suit holds itself in the air, over the pose it has when it stands: at rest it changes nothing. The arms, the legs and the eyes
 * are those of a player who flies in one, see {@code BodyAnim}; the bent knees are those of whoever crouches.
 *
 * @param limbs of somebody a part is about to close on, as {@code BodyAnim.standing} gives them, or null
 */
public record SuitPose(Frame frame, float[] limbs) {

	/** The body turns around this height. */
	private static final float HIPS = 0.9f;

	/** Leans the whole body, whose feet are at the origin and which is turned already. */
	public void lean(PoseStack pose) {
		if (limbs != null) return;
		pose.translate(0f, HIPS, 0f);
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
		if (bent <= 0f) return;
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
