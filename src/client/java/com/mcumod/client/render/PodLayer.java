package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.anim.PodPose;
import com.mcumod.client.anim.PodPose.Frame;
import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.client.render.CasePlates.Quad;
import com.mcumod.client.render.PodPlates.Skin;
import com.mcumod.core.suit.CaseRig.Limb;
import com.mcumod.core.suit.PlateSequence.Plate;
import com.mcumod.core.suit.PodFlight;
import com.mcumod.core.suit.PodRig;
import com.mcumod.core.suit.PodRig.Group;
import com.mcumod.core.suit.PodRig.Shell;
import com.mcumod.core.suit.PodSequence;
import com.mcumod.core.suit.SuitPiece;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The pod of the Mark VII around its owner, and the suit it shuts on them: the {@link PodPlates}, on their limbs. */
public class PodLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

	private static final Identifier SUIT = McuMod.id("textures/entity/suit/mark7.png"), LINING = McuMod.id("textures/entity/suit_lining.png"), POD = McuMod.id("textures/entity/mark7_pod.png");
	private static final RenderType LAMPS = RenderTypes.entityTranslucentEmissive(McuMod.id("textures/entity/suit/mark7_emissive.png")), LIT = RenderTypes.entityTranslucentEmissive(McuMod.id("textures/entity/mark7_pod_emissive.png"));
	private static final RenderType HALO = RenderTypes.eyes(McuMod.id("textures/entity/glow.png"));
	/** Under the pod: how far from its middle its four jets are, and how low, in pixels. */
	private static final float ACROSS = 3.5f, ALONG = 3f, UNDER = 29.5f;
	/** How long those are at their most and when the pod only keeps its place; those of the suit as it wakes up, and ticks these last. */
	private static final float FULL = 26f, LEAST = 5f, PUFF = 6f, WAKES = 12f;
	private static final int BLUE = 0x7FDFFF;

	/** Shut, with nobody around. */
	private static final Frame ALONE = new Frame(0f, false, EnumSet.allOf(SuitPiece.class), Set.of(), Set.of(), null, 0f, 0f, null, true);

	private static PodPlates plates;
	/** Of a part, whatever draws it: they never change. */
	private static final Map<ModelPart, List<Quad>> FACES = new IdentityHashMap<>();

	/** What is drawn of all that. */
	interface Which {
		boolean isDrawn(Skin skin, SuitPiece piece);
	}

	public PodLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		Frame frame = state.getData(McuRenderData.POD);
		if (frame == null) return;
		boolean ghost = McuRenderData.isGhost(state);
		Function<Limb, Matrix4f> limbs = limb -> PodPose.limb(getParentModel(), limb);
		// Once it is on its own the pod is somewhere in the world, see SuitCarrierRenderer.
		draw(frame, PodPose.lean(state), limbs, (skin, piece) -> frame.base() == null || skin != Skin.POD, ghost, pose, collector, light);
		if (ghost) return;
		wrist(frame, limbs.apply(Limb.RIGHT_ARM), pose, collector);
		wrist(frame, limbs.apply(Limb.LEFT_ARM), pose, collector);
		if (frame.stands()) wakes(frame, limbs, pose, collector);
	}

	private static PodPlates plates() {
		if (plates == null) plates = new PodPlates();
		return plates;
	}

	/** @param limbs where each of them is, in pixels */
	static void draw(Frame frame, float lean, Function<Limb, Matrix4f> limbs, Which which, boolean ghost, PoseStack pose, SubmitNodeCollector collector, int light) {
		draw(frame, lean, limbs, which, ghost, PodSequence.jets(frame.t()), frame.t(), pose, collector, light);
	}

	/**
	 * The pod alone, shut, on its ramp or on its way.
	 *
	 * @param hull where it is, from its own pixels, in blocks
	 * @param push how hard its jets do, less than 0 when they are out; time: for them to flicker
	 */
	static void draw(Matrix4f hull, float push, float time, PoseStack pose, SubmitNodeCollector collector, int light) {
		pose.pushPose();
		pose.mulPose(PodFlight.around(hull).scale(16f)); // what is drawn there is in blocks
		draw(ALONE, 0f, limb -> PodPose.rest(limb, 0f), (skin, piece) -> skin == Skin.POD, false, push, time, pose, collector, light);
		pose.popPose();
	}

	private static void draw(Frame frame, float lean, Function<Limb, Matrix4f> limbs, Which which, boolean ghost, float push, float time, PoseStack pose, SubmitNodeCollector collector, int light) {
		List<Quad> suit = new ArrayList<>(), foil = new ArrayList<>(), lining = new ArrayList<>(), pod = new ArrayList<>(), lamps = new ArrayList<>(), eyes = new ArrayList<>();
		PodRig.Load load = frame.load(lean);
		plates().draw(frame.t(), load, frame.drawn(), limbs, (skin, piece, part, at) -> {
			if (!which.isDrawn(skin, piece)) return;
			List<Quad> placed = placed(part, at);
			(skin == Skin.POD ? pod : skin == Skin.LINING ? lining : frame.foil().contains(piece) ? foil : suit).addAll(placed);
			if (skin == Skin.SUIT) (piece == SuitPiece.HELMET ? eyes : lamps).addAll(placed);
		});
		if (ghost) {
			CaseLayer.submit(suit, RenderTypes.entityTranslucent(SUIT), pose, collector, light, McuRenderData.GLASS);
			CaseLayer.submit(foil, RenderTypes.entityTranslucent(SUIT), pose, collector, light, McuRenderData.GLASS);
			CaseLayer.submit(lining, RenderTypes.entityTranslucent(LINING), pose, collector, light, McuRenderData.GLASS);
			CaseLayer.submit(pod, RenderTypes.entityTranslucent(POD), pose, collector, light, McuRenderData.GLASS);
			return;
		}
		CaseLayer.submit(suit, RenderTypes.entityCutout(SUIT), pose, collector, light, -1);
		CaseLayer.submit(foil, RenderTypes.armorCutoutNoCullGlint(SUIT), pose, collector, light, -1);
		CaseLayer.submit(lining, RenderTypes.entityCutout(LINING), pose, collector, light, -1);
		CaseLayer.submit(pod, RenderTypes.entityCutout(POD), pose, collector, light, -1);
		CaseLayer.submit(pod, LIT, pose, collector.order(1), LightCoordsUtil.FULL_BRIGHT, -1);
		CaseLayer.submit(lamps, LAMPS, pose, collector.order(1), LightCoordsUtil.FULL_BRIGHT, -1);
		// Out while the helmet comes: they light up once the mask has shut.
		float awake = frame.storing() || frame.t() < PodSequence.BACK ? 1f : PodSequence.eyes(frame.t());
		CaseLayer.submit(eyes, LAMPS, pose, collector.order(1), LightCoordsUtil.FULL_BRIGHT, Math.round(255 * awake) << 24 | 0xFFFFFF);
		if (which.isDrawn(Skin.POD, null) && frame.t() < PodSequence.GONE) jets(PodRig.place(Shell.HULL, frame.t(), limbs.apply(Limb.BODY), load), push, time, pose, collector);
		if (frame.reactor() != null && frame.drawn().contains(SuitPiece.CHEST) && which.isDrawn(Skin.SUIT, SuitPiece.CHEST) && frame.t() > PodSequence.DOORS) {
			pose.pushPose();
			pose.mulPose(PodPlates.blocks(PodRig.place(Group.TORSO, Math.min(frame.t(), PodSequence.LENGTH), limbs, load)));
			ArcReactorLayer.onSuit(pose, collector, light, 0, frame.reactor(), PodSequence.open(Plate.LEFT_DOOR, frame.t()), ArcReactorLayer.pulseColor(0f, 1f, 0f));
			pose.popPose();
		}
	}

	/** One of its arms alone. */
	static void arm(PodRig.Arm arm, PoseStack pose, SubmitNodeCollector collector, int light) {
		List<Quad> quads = new ArrayList<>();
		plates().arm(arm, (skin, piece, part, at) -> quads.addAll(placed(part, at)));
		CaseLayer.submit(quads, RenderTypes.entityCutout(POD), pose, collector, light, -1);
	}

	/** @param at in blocks, when the quads are in pixels */
	private static List<Quad> placed(ModelPart part, Matrix4f at) {
		return CaseLayer.placed(FACES.computeIfAbsent(part, PodLayer::faces), new Matrix4f(at).setTranslation(at.m30() * 16f, at.m31() * 16f, at.m32() * 16f));
	}

	private static List<Quad> faces(ModelPart part) {
		List<Quad> all = new ArrayList<>();
		part.visit(new PoseStack(), (pose, path, index, cube) -> {
			for (ModelPart.Polygon face : cube.polygons) {
				if (face == null) continue;
				float[][] at = new float[face.vertices().length][];
				for (int k = 0; k < at.length; k++) {
					ModelPart.Vertex v = face.vertices()[k];
					Vector3f p = pose.pose().transformPosition(new Vector3f(v.x(), v.y(), v.z()).div(16f)).mul(16f);
					at[k] = new float[]{p.x, p.y, p.z, v.u(), v.v()};
				}
				all.add(new Quad(at, pose.pose().transformDirection(new Vector3f(face.normal())).normalize()));
			}
		});
		return all;
	}

	// ------------------------------------------------------------------------------------------------ light

	private static void jets(Matrix4f hull, float push, float time, PoseStack pose, SubmitNodeCollector collector) {
		if (push < 0f) return;
		float flicker = 0.92f + 0.08f * (float) Math.sin(time * 4.3f), length = (LEAST + (FULL - LEAST) * Math.max(0f, 2f * push - 1f)) * flicker;
		for (int side = -1; side <= 1; side += 2) for (int row = -1; row <= 1; row += 2) flame(hull, side * ACROSS, UNDER, row * ALONG, length, 0.17f, 0.9f, pose, collector);
	}

	/** Along the y of that place. */
	private static void flame(Matrix4f from, float x, float y, float z, float length, float width, float strong, PoseStack pose, SubmitNodeCollector collector) {
		Vector3f a = from.transformPosition(new Vector3f(x, y, z)).div(16f), b = from.transformPosition(new Vector3f(x, y + length, z)).div(16f);
		BeamRenderer.beam(pose, collector, new Vec3(a.x, a.y, a.z), new Vec3(b.x, b.y, b.z), BLUE, width, strong);
	}

	/** Its palms and its soles light up for a moment, for whoever stays on the ground: in the air they are those of the flight. */
	private static void wakes(Frame frame, Function<Limb, Matrix4f> limbs, PoseStack pose, SubmitNodeCollector collector) {
		float since = frame.t() - PodSequence.THRUST, strong = PodSequence.thrusters(frame.t()) * Math.clamp((WAKES - since) / 4f, 0f, 1f);
		if (frame.storing() || strong <= 0f) return;
		if (frame.pieces().contains(SuitPiece.CHEST)) for (Limb arm : new Limb[]{Limb.RIGHT_ARM, Limb.LEFT_ARM}) flame(limbs.apply(arm), Math.signum(arm.x), 10.6f, 0f, PUFF, 0.12f, strong, pose, collector);
		if (frame.pieces().contains(SuitPiece.BOOTS)) for (Limb leg : new Limb[]{Limb.RIGHT_LEG, Limb.LEFT_LEG}) flame(limbs.apply(leg), 0f, 12f, 0f, PUFF / 3f, 0.14f, strong, pose, collector);
	}

	/** The bracelets call the pod: they blink until its suit is there. @return how bright, 0 to 1 */
	static float blinks(Frame frame) {
		return frame.storing() || frame.t() >= PodSequence.ARMS || frame.t() % 6f > 3f ? 0f : 1f;
	}

	private static void wrist(Frame frame, Matrix4f arm, PoseStack pose, SubmitNodeCollector collector) {
		if (blinks(frame) <= 0f) return;
		float middle = arm.m30() < 0f ? -1f : 1f;
		for (Vector3f out : new Vector3f[]{new Vector3f(0f, 0f, 2.4f), new Vector3f(0f, 0f, -2.4f), new Vector3f(2.4f, 0f, 0f), new Vector3f(-2.4f, 0f, 0f)}) {
			Vector3f at = arm.transformPosition(new Vector3f(middle, 8.5f, 0f).add(out)).div(16f), way = arm.transformDirection(out.normalize(new Vector3f()));
			RuneDisc.submit(collector, pose, HALO, new Vec3(at.x, at.y, at.z), new Vec3(way.x, way.y, way.z), 0.13, 0, RuneDisc.argb(BLUE, 1f));
		}
	}

	/** The same on one's own arm on the screen, which is in its place already. */
	static void ownWrist(Frame frame, ModelPart arm, boolean right, PoseStack pose, SubmitNodeCollector collector) {
		if (blinks(frame) <= 0f) return;
		pose.pushPose();
		arm.translateAndRotate(pose);
		wrist(frame, new Matrix4f().translation(right ? -0.001f : 0.001f, 0f, 0f), pose, collector);
		pose.popPose();
	}
}
