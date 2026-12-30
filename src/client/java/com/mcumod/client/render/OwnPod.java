package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.anim.OwnSight;
import com.mcumod.client.anim.PodPose;
import com.mcumod.client.anim.PodPose.Base;
import com.mcumod.client.anim.PodPose.Frame;
import com.mcumod.client.render.CasePlates.Quad;
import com.mcumod.client.render.PodPlates.Skin;
import com.mcumod.core.suit.CaseRig.Limb;
import com.mcumod.core.suit.PlateSequence.Plate;
import com.mcumod.core.suit.PodRig;
import com.mcumod.core.suit.PodSequence;
import com.mcumod.core.suit.SuitPiece;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The pod of the Mark VII through one's own eyes. All of it is in the world, around the body one has there: whoever turns round sees the suit
 * come at their back, and whoever looks up its helmet. Only the arms come before the eyes, wherever these look, for the plates to be seen
 * shutting on them; then the mask falls over the view.
 */
public final class OwnPod {

	private static final Identifier LINING = McuMod.id("textures/entity/suit_lining.png");
	/** The mask from inside, in pixels: how far, how wide, from where to where; and its two slits. */
	private static final float NEAR = -4.3f, SIDE = 4.35f, TOP = -8.6f, CHIN = 0.4f, SLIT_TOP = -4.2f, SLIT_FOOT = -3.1f, SLIT_IN = 0.7f, SLIT_OUT = 3.3f;
	private static final float LINED = 64f, LINING_V = 14.5f;
	/** How far the mask is raised, radians. */
	private static final float RAISED = 1.9f;
	/** Ticks one sees through it after it has shut, little by little. */
	private static final float CLEARS = 3f;
	/** From then on the helmet is the one before the eyes, not that of the rails. */
	private static final float COMES = PodSequence.HELMET + 1.5f;
	/** The sleeves begin to come before one's eyes, held by the arms of the pod. */
	private static final float COMES_NEAR = PodSequence.UNFOLD + 9f;
	/** Once their last plate is shut, those let go. */
	private static final float LETS = PodSequence.inPlace(SuitPiece.CHEST), GOES = 5f;
	/** How low the arms are when they are not to be seen, in pixels. */
	private static final float LOWERED = 14f;

	private OwnPod() {
	}

	/** How far the hands of the screen have left it to those: 0 to 1. */
	public static float hidden(float t) {
		return shown(t, PodSequence.UNFOLD + 3f, PodSequence.UNFOLD + 7f, PodSequence.MASK - 1f, PodSequence.LENGTH - 2f);
	}

	/** How far one's arms are held before one's eyes. */
	private static float raised(float t) {
		return shown(t, PodSequence.UNFOLD + 5f, COMES_NEAR + 2f, PodSequence.MASK - 3f, PodSequence.MASK + 1f);
	}

	private static float shown(float t, float from, float full, float leaves, float gone) {
		return Mth.smoothstep(Mth.clamp((t - from) / (full - from), 0f, 1f)) * (1f - Mth.smoothstep(Mth.clamp((t - leaves) / (gone - leaves), 0f, 1f)));
	}

	/** @param base one's own body, its eyes where one looks from @param pose there */
	static void submit(LocalPlayer me, Frame frame, Base base, PoseStack pose, SubmitNodeCollector collector, int light) {
		Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
		float t = frame.t();
		Matrix4f view = base.matrix().invert().mul(eyes(base, camera.yRot(), camera.xRot()));
		Function<Limb, Matrix4f> limbs = limb -> switch (limb) {
			case HEAD -> new Matrix4f(view);
			default -> PodPose.rest(limb, t);
		};
		boolean near = t > COMES_NEAR && t < PodSequence.LOCK && frame.pieces().contains(SuitPiece.CHEST);
		PodLayer.draw(frame, base.lean(), limbs, (skin, piece) -> skin == Skin.POD ? frame.base() == null : piece == SuitPiece.CHEST ? t <= COMES_NEAR : isSeen(piece, t), false, pose, collector, light);
		Function<Limb, Matrix4f> arms = limb -> new Matrix4f(view).mul(arm(Math.signum(limb.x), t));
		if (near) {
			float left = 1f - Mth.clamp((t - COMES_NEAR) / (PodSequence.BACK - COMES_NEAR), 0f, 1f), away = left * left, back = Mth.smoothstep(Mth.clamp((t - LETS) / GOES, 0f, 1f));
			Function<Limb, Matrix4f> sleeves = limb -> {
				float s = Math.signum(limb.x);
				return s == 0f ? limbs.apply(limb).translate(0f, 1.5f, 4.5f + 20f * away) : new Matrix4f(view).translate(s * 12f * away, -2f * away, 0f).mul(arm(s, t));
			};
			PodLayer.draw(frame.at(Math.max(t, PodSequence.BACK)), base.lean(), sleeves, (skin, piece) -> skin != Skin.POD && piece == SuitPiece.CHEST, false, pose, collector, light);
			if (back < 1f) for (Limb limb : new Limb[]{Limb.RIGHT_ARM, Limb.LEFT_ARM}) {
				float s = Math.signum(limb.x);
				PodLayer.arm(PodRig.reach(s, view.transformPosition(new Vector3f(s * 27f, -10f, -4f)), sleeves.apply(limb), view.transformDirection(new Vector3f(0.3f * s, -1f, 0f)), back), pose, collector, light);
			}
		}
		if (raised(t) > 0f) {
			EntityRenderer<?, ?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(me);
			PlayerModel body = ((AvatarRenderer<?>) renderer).getModel();
			var skin = RenderTypes.entityTranslucent(me.getSkin().body().texturePath());
			CaseLayer.submit(CaseLayer.placed(OwnCase.faces(body.rightArm), arms.apply(Limb.RIGHT_ARM)), skin, pose, collector, light, -1);
			CaseLayer.submit(CaseLayer.placed(OwnCase.faces(body.leftArm), arms.apply(Limb.LEFT_ARM)), skin, pose, collector, light, -1);
		}
	}

	/** On its way all of it is; around oneself only what is before one's eyes: the rest would be a shell with nobody in it. */
	private static boolean isSeen(SuitPiece piece, float t) {
		if (t < PodSequence.BACK) return true;
		return piece == SuitPiece.HELMET && t < COMES;
	}

	/** Where the eyes are, as if the body went with them. */
	private static Matrix4f eyes(Base base, float yaw, float pitch) {
		Vector3f at = base.matrix().transformPosition(new Vector3f(0f, -OwnSight.EYES, 0f));
		float pixel = 0.9375f / 16f * base.scale();
		return new Matrix4f().translation(at).rotateY((180f - yaw) * Mth.DEG_TO_RAD).rotateX(-pitch * Mth.DEG_TO_RAD).scale(-pixel, -pixel, pixel).translate(0f, OwnSight.EYES, 0f);
	}

	/** Held out ahead, a little inwards. @param side -1 for the right one */
	private static Matrix4f arm(float side, float t) {
		return new Matrix4f().translation(side * 6.2f, 2.2f + LOWERED * (1f - raised(t)), -2f).rotateY(side * 0.16f).rotateX(-1.62f);
	}

	// ------------------------------------------------------------------------------------------------ the mask

	/** How opaque the helmet is from inside. */
	public static float dark(float t) {
		return 1f - Mth.clamp((t - PodSequence.LENGTH) / CLEARS, 0f, 1f);
	}

	/** @param pose that of the hands, in front of the camera */
	public static void submitMask(Frame frame, PoseStack pose, SubmitNodeCollector collector, int light) {
		if (!frame.pieces().contains(SuitPiece.HELMET) || frame.t() <= PodSequence.HELMET || frame.storing() && frame.t() >= PodSequence.LENGTH) return;
		float dark = dark(frame.t());
		if (dark <= 0f) return;
		pose.pushPose();
		pose.scale(-1f, -1f, 1f);
		pose.translate(0f, OwnSight.EYES / 16f, 0f);
		CaseLayer.submit(mask(frame.t()), RenderTypes.entityTranslucent(LINING), pose, collector.order(3), light, Math.round(255 * dark) << 24 | 0xFFFFFF);
		pose.popPose();
	}

	/** The cheeks come down on both sides, then the mask falls. */
	static List<Quad> mask(float t) {
		float above = -12f * (1f - Mth.smoothstep(Mth.clamp((t - PodSequence.HELMET) / (PodSequence.MASK - 1f - PodSequence.HELMET), 0f, 1f)));
		List<Quad> all = new ArrayList<>();
		for (int side = -1; side <= 1; side += 2) {
			float x = side * SIDE;
			all.addAll(CaseLayer.placed(List.of(lined(new float[][]{{x, TOP, NEAR}, {x, CHIN, NEAR}, {x, CHIN, 3f}, {x, TOP, 3f}}, side)), new Matrix4f().translation(0f, above, 0f)));
		}
		float open = PodSequence.open(Plate.VISOR, t);
		if (t < PodSequence.MASK || open >= 1f) return all;
		List<Quad> visor = new ArrayList<>(); // all of it but the slits
		for (float[] r : new float[][]{{-SIDE, TOP, SIDE, SLIT_TOP}, {-SIDE, SLIT_FOOT, SIDE, CHIN}, {-SIDE, SLIT_TOP, -SLIT_OUT, SLIT_FOOT}, {-SLIT_IN, SLIT_TOP, SLIT_IN, SLIT_FOOT}, {SLIT_OUT, SLIT_TOP, SIDE, SLIT_FOOT}}) {
			visor.add(lined(new float[][]{{r[0], r[1], NEAR}, {r[0], r[3], NEAR}, {r[2], r[3], NEAR}, {r[2], r[1], NEAR}}, 0));
		}
		all.addAll(CaseLayer.placed(visor, new Matrix4f().translation(0f, TOP, 0f).rotateX(-RAISED * open).translate(0f, -TOP, 0f)));
		return all;
	}

	/** Painted with the lining, a pixel for a pixel. */
	private static Quad lined(float[][] at, int side) {
		float[][] corners = new float[4][];
		for (int i = 0; i < 4; i++) corners[i] = new float[]{at[i][0], at[i][1], at[i][2], ((side == 0 ? at[i][0] : at[i][2]) + SIDE) / LINED, (at[i][1] - TOP + LINING_V) / LINED};
		return new Quad(corners, new Vector3f(-side, 0f, side == 0 ? 1f : 0f));
	}
}
