package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.anim.CasePose;
import com.mcumod.client.anim.CasePose.Frame;
import com.mcumod.client.anim.OwnSight;
import com.mcumod.client.render.CasePlates.Quad;
import com.mcumod.core.suit.CaseRig;
import com.mcumod.core.suit.CaseRig.Limb;
import com.mcumod.core.suit.CaseSequence;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The Mark V suitcase through one's own eyes: it comes up against oneself, the plates run along both arms, held out in front rather than to
 * the sides, then the visor shuts over the view.
 */
public final class OwnCase {

	private static final Identifier LINING = McuMod.id("textures/entity/suit_lining.png");
	/** How far down the head is bent over all this once it is in the hands, degrees, and how far above the neck the eyes are, in pixels. */
	static final float NODS = 18f, EYES = OwnSight.EYES;
	/** The visor from inside, in pixels: how far, how wide, from where to where; and its two slits. */
	private static final float NEAR = -4.3f, SIDE = 4.35f, TOP = -8.6f, CHIN = 0.4f, SLIT_TOP = -4.2f, SLIT_FOOT = -3.15f, SLIT_IN = 0.8f, SLIT_OUT = 3.1f;
	/** When the hand on the screen has gone down with it. */
	private static final float LEFT = 2f;
	private static final float LINED = 64f, LINING_V = 14.5f;

	private OwnCase() {
	}

	/** @param pose that of the hands, in front of the camera */
	public static void submit(AvatarRenderState me, Frame frame, PoseStack pose, SubmitNodeCollector collector, int light) {
		pose.pushPose();
		turn(me, frame.t, pose);
		look(pose);
		Matrix4f right = CasePose.ownArm(frame, -1), left = CasePose.ownArm(frame, 1);
		if (frame.t > CaseSequence.DOWN && frame.t < CaseSequence.VISOR) {
			PlayerModel body = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(me).getModel();
			var skin = RenderTypes.entityTranslucent(me.skin.body().texturePath());
			CaseLayer.submit(CaseLayer.placed(faces(body.rightArm), right), skin, pose, collector, light, -1);
			CaseLayer.submit(CaseLayer.placed(faces(body.leftArm), left), skin, pose, collector, light, -1);
			CaseLayer.draw(frame, plate -> isOwn(plate.limb) && (plate.limb != Limb.CASE || frame.t > CaseSequence.STEP), limb -> limb == Limb.RIGHT_ARM ? right : limb == Limb.LEFT_ARM ? left : limb == Limb.CASE ? frame.suitcase() : new Matrix4f(), false, pose, collector, light);
		}
		pose.popPose();
		float dark = dark(frame.t);
		if (dark <= 0f || frame.t < CaseSequence.HELMET) return;
		pose.pushPose();
		look(pose);
		CaseLayer.submit(helmet(frame.t), RenderTypes.entityTranslucent(LINING), pose, collector.order(3), light, Math.round(255 * dark) << 24 | 0xFFFFFF);
		pose.popPose();
	}

	/** What is lifted is where it is in the world at first, wherever one looks; then it goes with the view, or one would see nothing of it. */
	private static void turn(AvatarRenderState me, float t, PoseStack pose) {
		Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
		float with = Mth.smoothstep(Mth.clamp((t - CaseSequence.STEP) / (CaseSequence.CLAMP - CaseSequence.STEP), 0f, 1f));
		// The hands have a lens of their own.
		float lens = Mth.lerp(with, (float) (Math.tan(Math.toRadians(Camera.BASE_HUD_FOV / 2)) / Math.tan(Math.toRadians(camera.getFov() / 2))), 1f);
		pose.scale(lens, lens, 1f);
		pose.rotateDegrees(Axis.XP, Mth.lerp(with, camera.xRot(), NODS));
		pose.rotateDegrees(Axis.YP, (1f - with) * Mth.wrapDegrees(camera.yRot() - me.bodyRot));
	}

	/** On the ground in front of one's feet, for who looks down, between the hand that has just let go of it and those that lift it. @param pose at the feet of the player */
	static void submitGround(Frame frame, float bodyYaw, float size, PoseStack pose, SubmitNodeCollector collector, int light) {
		if (frame.t < LEFT || frame.t > CaseSequence.STEP) return;
		frame.hanging();
		pose.pushPose();
		pose.rotateDegrees(Axis.YP, 180f - bodyYaw);
		pose.scale(-size, -size, size);
		pose.translate(0f, -1.501f, 0f);
		CaseLayer.draw(frame, plate -> plate.limb == Limb.CASE, limb -> frame.suitcase(), false, pose, collector, light);
		pose.popPose();
	}

	/** From the space of the models, upside down, to that of the camera. */
	private static void look(PoseStack pose) {
		pose.scale(-1f, -1f, 1f);
		pose.translate(0f, EYES / 16f, 0f);
	}

	/** What one can see of oneself: the rest is behind, or would be right in one's eyes. */
	static boolean isOwn(Limb limb) {
		return limb == Limb.CASE || limb == Limb.RIGHT_ARM || limb == Limb.LEFT_ARM;
	}

	/** How opaque the helmet is from inside: once its eyes are on, one sees through it. */
	static float dark(float t) {
		return 1f - Mth.clamp((t - CaseSequence.EYES) / 4f, 0f, 1f);
	}

	/** The helmet from inside: its cheeks come up on both sides, then the visor shuts. */
	static List<Quad> helmet(float t) {
		List<Quad> all = new ArrayList<>();
		for (CaseRig.Plate plate : CaseRig.plates()) {
			if (plate.limb != Limb.HEAD || plate.side.x == 0 || !plate.isSeen(t)) continue;
			float x = plate.side.x * SIDE, y0 = Math.max(TOP, plate.region[1]), y1 = Math.min(CHIN, plate.region[4]);
			all.addAll(CaseLayer.placed(List.of(lined(new float[][]{{x, y0, NEAR}, {x, y1, NEAR}, {x, y1, 3f}, {x, y0, 3f}}, plate.side.x)), plate.place(t)));
		}
		if (t < CaseSequence.VISOR) return all;
		List<Quad> visor = new ArrayList<>(); // all of it but the slits
		for (float[] r : new float[][]{{-SIDE, TOP, SIDE, SLIT_TOP}, {-SIDE, SLIT_FOOT, SIDE, CHIN}, {-SIDE, SLIT_TOP, -SLIT_OUT, SLIT_FOOT}, {-SLIT_IN, SLIT_TOP, SLIT_IN, SLIT_FOOT}, {SLIT_OUT, SLIT_TOP, SIDE, SLIT_FOOT}}) {
			visor.add(lined(new float[][]{{r[0], r[1], NEAR}, {r[0], r[3], NEAR}, {r[2], r[3], NEAR}, {r[2], r[1], NEAR}}, 0));
		}
		all.addAll(CaseLayer.placed(visor, CaseRig.mask().place(t)));
		return all;
	}

	/** Painted with the lining, a pixel for a pixel. */
	private static Quad lined(float[][] at, int side) {
		float[][] corners = new float[4][];
		for (int i = 0; i < 4; i++) corners[i] = new float[]{at[i][0], at[i][1], at[i][2], ((side == 0 ? at[i][0] : at[i][2]) + SIDE) / LINED, (at[i][1] - TOP + LINING_V) / LINED};
		return new Quad(corners, new Vector3f(-side, 0f, side == 0 ? 1f : 0f));
	}

	/** Of a limb, whatever its pose is right now. */
	static List<Quad> faces(ModelPart limb) {
		List<Quad> all = new ArrayList<>();
		limb.visit(new PoseStack(), (pose, path, index, cube) -> {
			for (ModelPart.Polygon face : cube.polygons) {
				float[][] at = new float[4][];
				for (int k = 0; k < 4; k++) {
					ModelPart.Vertex v = face.vertices()[k];
					Vector3f p = pose.pose().transformPosition(new Vector3f(v.x(), v.y(), v.z()).div(16f)).mul(16f);
					at[k] = new float[]{p.x, p.y, p.z, v.u(), v.v()};
				}
				all.add(new Quad(at, pose.pose().transformDirection(new Vector3f(face.normal())).normalize()));
			}
		});
		return CaseLayer.placed(all, CasePose.of(limb).invert());
	}
}
