package com.mcumod.client.render.octopus;

import com.mcumod.client.anim.OwnSight;
import com.mcumod.phases.octopus.ArmBody;
import com.mcumod.phases.octopus.ArmChain;
import com.mcumod.phases.octopus.ArmMotion;
import com.mcumod.phases.octopus.ArmPose;
import com.mcumod.phases.octopus.ArmSight;
import com.mcumod.phases.octopus.BodyFrame;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * One's own arms through one's own eyes: the two upper claws at the edges of the screen ({@link ArmSight}), and any arm that goes somewhere
 * where it really is, as the world is seen.
 */
public final class OwnArms {

	private static final ArmsFrame FRAME = new ArmsFrame();
	private static final ArmPose EDGE = new ArmPose(), REAL = new ArmPose();
	private static final BodyFrame AT = new BodyFrame(), SIGHT = new BodyFrame();
	private static final Vector3f SOCKET = new Vector3f(), REAL_SOCKET = new Vector3f(), SCRATCH = new Vector3f();

	private OwnArms() {
	}

	/** @param pose that of the body in front of the camera, in blocks from the neck, see {@code OwnWeaponsView} */
	public static void submit(LocalPlayer me, PoseStack pose, SubmitNodeCollector collector, int light, float partial) {
		ArmsView.Seen seen = ArmsView.isWorn(me) ? ArmsView.of(me) : null;
		if (seen == null || me.isSpectator()) return;
		Minecraft mc = Minecraft.getInstance();
		float aspect = mc.getWindow().getWidth() / (float) Math.max(1, mc.getWindow().getHeight()), lens = OwnSight.lens(mc.gameRenderer.mainCamera().getFov(), Camera.BASE_HUD_FOV);
		float yaw = me.getViewYRot(partial), pitch = me.getViewXRot(partial) * Mth.DEG_TO_RAD, time = ArmMotion.time(me.level().getGameTime(), partial);
		boolean crouches = me.isCrouching();
		AT.set(Mth.lerp(partial, me.xo, me.getX()), Mth.lerp(partial, me.yo, me.getY()), Mth.lerp(partial, me.zo, me.getZ()), Mth.rotLerp(partial, me.yBodyRotO, me.yBodyRot), me.getScale(), crouches);
		SIGHT.set(0, 0, 0, yaw, me.getScale(), false);
		FRAME.fit = null;
		FRAME.halo = false;
		boolean any = false;
		for (int arm = 0; arm < ArmChain.ARMS; arm++) {
			float real = ArmChain.smooth(Mth.lerp(partial, seen.realBefore[arm], seen.real[arm]));
			boolean upper = ArmChain.isUpper(arm);
			FRAME.shown[arm] = upper && me.getScale() > 0.5f || real > 0f;
			if (!FRAME.shown[arm]) continue;
			any = true;
			ArmPose shown = seen.motion.pose(arm, partial, AT, REAL);
			ArmChain.socket(arm, seen.fit.depth(), SOCKET);
			if (real > 0f || !upper) {
				look(SOCKET, REAL_SOCKET, pitch, lens, true);
				if (upper && real < 1f) ArmSight.edge(arm, EDGE.set(shown), aspect);
				look(shown.tip, shown.tip, pitch, lens, true);
				look(shown.aim, shown.aim, pitch, lens, false).normalize();
				look(shown.out, shown.out, pitch, lens, false);
				look(shown.bend, shown.bend, pitch, lens, false);
				if (upper && real < 1f) shown.glide(EDGE, 1f - real);
				SOCKET.lerp(REAL_SOCKET, upper ? real : 1f);
			} else {
				ArmSight.edge(arm, shown, aspect);
			}
			shown.length = ArmMotion.length(shown.tip.distance(SOCKET), ArmChain.LONGEST); // the lens and the edge of the screen have moved both ends
			FRAME.chains[arm].solve(SOCKET, shown, time, seen.motion.own(arm), ArmBody.NO_FLOOR, ArmChain.Around.NOTHING);
			FRAME.hand(arm, shown);
		}
		if (!any) return;
		pose.pushPose();
		pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
		ArmsMesh.get().submit(FRAME, pose, collector, light, OverlayTexture.NO_OVERLAY);
		pose.popPose();
	}

	/** From the trunk to in front of the eyes, through the lens of the hands. */
	private static Vector3f look(Vector3f from, Vector3f to, float pitch, float lens, boolean place) {
		SCRATCH.set(from);
		AT.turnToWorld(SCRATCH.x, SCRATCH.y + (place ? ArmSight.EYES : 0f), SCRATCH.z, SCRATCH);
		SIGHT.turnToBody(SCRATCH.x, SCRATCH.y, SCRATCH.z, to).rotateX(-pitch);
		if (place) to.set(to.x / lens, to.y / lens - ArmSight.EYES, to.z);
		return to;
	}
}
