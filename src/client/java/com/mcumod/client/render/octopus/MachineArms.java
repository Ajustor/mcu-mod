package com.mcumod.client.render.octopus;

import com.mcumod.core.suit.WorkshopArm;
import com.mcumod.phases.octopus.ArmChain;
import com.mcumod.phases.octopus.ArmChain.Around;
import com.mcumod.phases.octopus.ArmClaw;
import com.mcumod.phases.octopus.ArmPose;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Vector3f;

/**
 * The same arms as those of the harness, for a machine of the workshop: their links slide out of its frame, as many as it takes to get there.
 * In blocks. One for each picture of a machine: they are drawn after they have been told where to be.
 */
public final class MachineArms {

	/** Fewer links than on a back, where they never get shorter. */
	private static final int LEAST = 3;
	/** The claw holds a piece a little before the ends of its fingers; and how long an arm is for the way it goes. */
	private static final float GRIP = 0.8f, SLACK = 1.1f;

	private final ArmsFrame frame;
	private final ArmPose pose = new ArmPose();
	private final Vector3f socket = new Vector3f();
	private final float pixel;

	/** @param pixel of the arms, in blocks: how big they are */
	public MachineArms(int many, float pixel) {
		this.pixel = pixel;
		frame = new ArmsFrame(many);
		frame.fit = null;
		for (int i = 0; i < many; i++) {
			frame.chains[i].least = LEAST;
			frame.shown[i] = false;
		}
	}

	/** None of them, until they are told where to be. */
	public void clear() {
		for (int i = 0; i < frame.count; i++) frame.shown[i] = false;
	}

	/**
	 * @param hold how far its claw is shut
	 * @param out  how much of it has come out of the machine
	 * @param tool it ends with something else than its claw
	 */
	public void put(int which, WorkshopArm bones, float hold, float out, float time, boolean tool) {
		if (out <= 0f) {
			frame.shown[which] = false;
			return;
		}
		pose.open = 0.85f - 0.75f * hold;
		pose.glow = 0.35f + 0.65f * hold;
		pose.aim.set(bones.tip()).sub(bones.wrist()).normalize();
		pose.tip.set(bones.tip()).div(pixel);
		if (tool) pose.tip.set(bones.wrist()).div(pixel);
		else pose.tip.fma(-GRIP * ArmClaw.reach(pose.open), pose.aim);
		socket.set(bones.foot()).div(pixel);
		pose.out.set(bones.elbow()).sub(bones.foot()).normalize();
		pose.bend.set(bones.elbow()).mul(2f).sub(bones.foot()).sub(bones.wrist()).mul(0.6f);
		pose.length = SLACK * socket.distance(pose.tip);
		pose.in = 1f - Math.min(1f, out);
		ArmChain chain = frame.chains[which];
		chain.solve(socket, pose, time, which * 1.7f, 0f, Around.NOTHING);
		frame.hand(which, pose);
		frame.claw[which] = !tool;
		if (tool) frame.glow[which] = 0f;
	}

	public void submit(PoseStack pose, SubmitNodeCollector collector, int light) {
		pose.pushPose();
		pose.scale(pixel, pixel, pixel);
		ArmsMesh.get().submit(frame, pose, collector, light, OverlayTexture.NO_OVERLAY);
		pose.popPose();
	}
}
