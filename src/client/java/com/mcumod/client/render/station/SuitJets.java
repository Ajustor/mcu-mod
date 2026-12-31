package com.mcumod.client.render.station;

import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.client.render.McuRenderData;
import com.mcumod.client.render.SuitSentryRenderer;
import com.mcumod.core.suit.SuitMotion.Frame;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Where the palms and the soles of an empty suit are, whatever its pose, and what comes out of them. The pose is that of its {@link SuitPose}. */
public final class SuitJets {

	/** How far along an arm the palm is, and along a leg the sole, in pixels. */
	private static final float PALM = 10.4f, SOLE = 12.3f;

	/** Only to know where the limbs are. */
	private final HumanoidModel<HumanoidRenderState> body;

	public SuitJets(EntityRendererProvider.Context context) {
		body = new HumanoidModel<>(context.bakeLayer(SuitSentryRenderer.BODY));
	}

	/** From its feet to where its model is drawn, upside down as models are. */
	private static void enter(Frame frame, PoseStack pose) {
		pose.rotateDegrees(Axis.YP, 180 - frame.yaw());
		SuitPose.lean(frame, pose);
		pose.scale(-0.9375f, -0.9375f, 0.9375f);
		pose.translate(0f, -1.501f, 0f);
	}

	/** Something that far from its feet, as its model sees it. */
	public static Vec3 seen(Frame frame, Vec3 at) {
		PoseStack pose = new PoseStack();
		enter(frame, pose);
		Vector3f there = new Matrix4f(pose.last().pose()).invert().transformPosition(at.toVector3f());
		return new Vec3(there);
	}

	/** One of its palms, from its feet. */
	public Vec3 palm(HumanoidRenderState suit, Frame frame, boolean right) {
		body.setupAnim(suit);
		PoseStack pose = new PoseStack();
		enter(frame, pose);
		(right ? body.rightArm : body.leftArm).translateAndRotate(pose);
		return new Vec3(pose.last().pose().transformPosition(new Vector3f((right ? -1 : 1) / 16f, PALM / 16, 0)));
	}

	/** Out of the palms and the soles. An arm that aims at something has no flame to give. */
	public void submit(HumanoidRenderState suit, Frame frame, float flicker, PoseStack pose, SubmitNodeCollector collector) {
		if (frame.thrust() <= 0.03f) return;
		SuitPose.Gesture gesture = suit.getData(McuRenderData.SUIT_POSE) instanceof SuitPose held ? held.gesture() : null;
		body.setupAnim(suit);
		pose.pushPose();
		enter(frame, pose);
		float strong = frame.thrust() * flicker, right = gesture == null ? 1 : 1 - gesture.right(), left = gesture == null ? 1 : 1 - gesture.left();
		jet(body.rightLeg, 0, SOLE, 0.75f * strong, 0.14f, pose, collector);
		jet(body.leftLeg, 0, SOLE, 0.75f * strong, 0.14f, pose, collector);
		if (right > 0.1f) jet(body.rightArm, -1, PALM, 0.5f * strong * right, 0.1f, pose, collector);
		if (left > 0.1f) jet(body.leftArm, 1, PALM, 0.5f * strong * left, 0.1f, pose, collector);
		pose.popPose();
	}

	private static void jet(ModelPart limb, float x, float tip, float length, float width, PoseStack pose, SubmitNodeCollector collector) {
		pose.pushPose();
		limb.translateAndRotate(pose);
		Vec3 from = new Vec3(x / 16, tip / 16, 0);
		BeamRenderer.jet(pose, collector, from, from.add(0, length, 0), width);
		pose.popPose();
	}
}
