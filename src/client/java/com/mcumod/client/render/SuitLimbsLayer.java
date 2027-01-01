package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.anim.SuitLimbs;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draws the {@link SuitLimbs}: what those suits have that no humanoid model has a bone for. */
public class SuitLimbsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

	private static final String LEGS = "iron_spider_legs", SAILS = "web_wings", WINGS = "wasp_wings", FINS = "mark85_fins", SABER = "mark85_blade", GUN = "war_machine_gun";
	/** Length of the two halves of a leg, and where the four come out of the back, in pixels. */
	private static final float THIGH = 12f, BLADE = 15f, ROOT_X = 1.5f, ROOT_Z = 2.4f;
	private static final float[] ROOT_Y = {2f, 5f};

	/** Where the four segments of the Mark 85 hang from, and their angle from straight down, flat then open, in degrees: the outer ones first. */
	private static final float[][] FIN = {{2.1f, 1.4f, 16f, 104f}, {0.8f, 1f, 4f, 150f}};
	private static final float FIN_Z = 3.15f;
	/** Where the blade of light leaves the forearm, in pixels from the shoulder. */
	private static final float EMITTER = 7f;
	/** The six stones on the right hand, in pixels from the shoulder: height, then depth, half its size; the Mind in the middle of the back of the hand, the others on the knuckles, the Time on the side of the thumb. */
	private static final float[][] GEMS = {{8.6f, 0.55f, 0.42f}, {6.4f, 0f, 0.8f}, {8.6f, -0.55f, 0.42f}, {8.6f, -1.65f, 0.42f}, {7.4f, 0f, 0.5f}, {8.6f, 1.65f, 0.42f}};
	/** How far out the metal of that gauntlet is, from the middle of the shoulder to the outside and to the front. */
	private static final float OUTSIDE = 4.05f, AHEAD = 3.05f;
	private static final RenderType GEM = RenderTypes.entityTranslucentEmissive(texture("mark85_gem", "")), SOCKET = RenderTypes.entityCutout(texture("mark85_socket", ""));
	/** The same model for one's own arm on the screen, which no layer draws. */
	private static SuitLimbsLayer latest;

	private final ModelPart breech, barrels, pod;
	private final Look gun = new Look(GUN);
	private final ModelPart fin, emitter, core, halo;
	private final Look fins = new Look(FINS), saber = new Look(SABER);
	private final RenderType light = RenderTypes.entityTranslucentEmissive(texture(SABER, ""));
	private final ModelPart thigh, blade, fore, hind, foreLeft, hindLeft, sail, sailLeft;
	private final Look legs = new Look(LEGS), sails = new Look(SAILS), wings = new Look(WINGS);

	private record Look(RenderType solid, RenderType clear, RenderType glow) {
		Look(String id) {
			this(RenderTypes.entityCutout(texture(id, "")), RenderTypes.entityTranslucent(texture(id, "")), RenderTypes.entityTranslucentEmissive(texture(id, "_emissive")));
		}
	}

	static Identifier texture(String id, String suffix) {
		return McuMod.id("textures/entity/suit/" + id + suffix + ".png");
	}

	public SuitLimbsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityRendererProvider.Context context) {
		super(parent);
		thigh = context.bakeLayer(layer(LEGS, "thigh", false));
		blade = context.bakeLayer(layer(LEGS, "blade", false));
		fore = context.bakeLayer(layer(WINGS, "fore", false));
		hind = context.bakeLayer(layer(WINGS, "hind", false));
		foreLeft = context.bakeLayer(layer(WINGS, "fore", true));
		hindLeft = context.bakeLayer(layer(WINGS, "hind", true));
		sail = context.bakeLayer(layer(SAILS, "wing", false));
		sailLeft = context.bakeLayer(layer(SAILS, "wing", true));
		fin = context.bakeLayer(layer(FINS, "fin", false));
		emitter = context.bakeLayer(layer(SABER, "emitter", false));
		core = context.bakeLayer(layer(SABER, "core", false));
		halo = context.bakeLayer(layer(SABER, "halo", false));
		breech = context.bakeLayer(layer(GUN, "breech", false));
		barrels = context.bakeLayer(layer(GUN, "barrels", false));
		pod = context.bakeLayer(layer(GUN, "pod", false));
		latest = this;
	}

	private static ModelLayerLocation layer(String id, String part, boolean mirror) {
		return new ModelLayerLocation(McuMod.id("limb_" + id), mirror ? part + "_mirrored" : part);
	}

	public static void register() {
		register(LEGS, "thigh", false);
		register(LEGS, "blade", false);
		register(FINS, "fin", false);
		register(GUN, "breech", false);
		register(GUN, "barrels", false);
		register(GUN, "pod", false);
		for (String part : new String[]{"emitter", "core", "halo"}) register(SABER, part, false);
		for (boolean mirror : new boolean[]{false, true}) {
			register(WINGS, "fore", mirror);
			register(WINGS, "hind", mirror);
			register(SAILS, "wing", mirror);
		}
	}

	private static void register(String id, String part, boolean mirror) {
		ModelLayerRegistry.registerModelLayer(layer(id, part, mirror), () -> SuitModelLoader.loadLimb(id, part, mirror));
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		if (!state.isInvisible) SuitArmorRenderer.renderLeaving(state, pose, collector, light, wearer());
		SuitLimbs.Frame limbs = state.getData(McuRenderData.LIMBS);
		if (limbs == null || state.isInvisible) return;
		if (limbs.sail() > 0f) {
			sail(getParentModel().rightArm, sail, 1f, limbs.sail(), pose, collector, light);
			sail(getParentModel().leftArm, sailLeft, -1f, limbs.sail(), pose, collector, light);
		}
		if (limbs.blade() > 0f) saber(getParentModel().rightArm, limbs.blade(), pose, collector, light);
		if (limbs.gems() > 0f) gems(getParentModel().rightArm, limbs, pose, collector, light);
		if (limbs.out() <= 0f && limbs.wings() <= 0f && limbs.fins() <= 0f && limbs.gun() < 0f) return;
		pose.pushPose();
		getParentModel().body.translateAndRotate(pose);
		if (limbs.gun() >= 0f) minigun(limbs.gun(), limbs.spin(), xRot, pose, collector, light);
		if (limbs.fins() > 0f) for (int i = 0; i < 4; i++) fin(FIN[i / 2], i % 2 == 0 ? 1 : -1, limbs, pose, collector, light);
		if (limbs.out() > 0f) for (int leg = 0; leg < 4; leg++) leg(limbs, leg, pose, collector, light);
		if (limbs.wings() > 0f) for (int side = -1; side <= 1; side += 2) {
			wing(side < 0 ? foreLeft : fore, side, 1.5f, -0.35f, limbs.beat(), limbs.wings(), pose, collector, light);
			wing(side < 0 ? hindLeft : hind, side, 4f, 0.35f, limbs.beat() * 0.8f, limbs.wings(), pose, collector, light);
		}
		pose.popPose();
	}

	/** Any humanoid will do for what follows its limbs. */
	@SuppressWarnings("unchecked")
	private HumanoidModel<HumanoidRenderState> wearer() {
		return (HumanoidModel<HumanoidRenderState>) (HumanoidModel<?>) getParentModel();
	}

	/** Flat on the back; open, it grows a little and stands away from it. */
	private void fin(float[] at, int side, SuitLimbs.Frame limbs, PoseStack pose, SubmitNodeCollector collector, int light) {
		float open = limbs.fan() * limbs.fan() * (3f - 2f * limbs.fan());
		pose.pushPose();
		pose.translate(side * at[0] / 16f, at[1] / 16f, (FIN_Z + open * (at[0] > 1f ? 0.5f : 0.9f)) / 16f);
		pose.rotate(new Quaternionf().rotationZ(-side * Mth.DEG_TO_RAD * Mth.lerp(open, at[2], at[3])).rotateX((0.02f + 0.3f * open)));
		float size = limbs.fins();
		pose.scale(size * (1f + 0.2f * open), size * (1f + 0.45f * open), size);
		collector.submitModelPart(fin, pose, fins.solid, light, OverlayTexture.NO_OVERLAY, null);
		collector.order(1).submitModelPart(fin, pose, fins.glow, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, (int) (110 + 145 * open) << 24 | 0xFFFFFF);
		pose.popPose();
	}

	/** The box of missiles on one shoulder, and the gun: barrels down along the back; to fire it swings up and over the shoulder, and then follows the eyes. */
	private void minigun(float out, float spin, float pitch, PoseStack pose, SubmitNodeCollector collector, int light) {
		collector.submitModelPart(pod, pose, gun.solid, light, OverlayTexture.NO_OVERLAY, null);
		float up = out * out * (3f - 2f * out);
		pose.pushPose();
		pose.translate(Mth.lerp(up, -2.6f, -5.6f) / 16f, (Mth.lerp(up, 1.5f, -5.2f) - 2f * Mth.sin(up * Mth.PI)) / 16f, (Mth.lerp(up, 5f, 0.5f) + 2f * Mth.sin(up * Mth.PI)) / 16f);
		pose.rotate(new Quaternionf().rotationX(Mth.DEG_TO_RAD * (Mth.lerp(up, 90f, 360f) + pitch * up)));
		collector.submitModelPart(breech, pose, gun.solid, light, OverlayTexture.NO_OVERLAY, null);
		pose.rotate(new Quaternionf().rotationZ(spin));
		collector.submitModelPart(barrels, pose, gun.solid, light, OverlayTexture.NO_OVERLAY, null);
		pose.popPose();
	}

	private void saber(ModelPart arm, float out, PoseStack pose, SubmitNodeCollector collector, int lightAround) {
		pose.pushPose();
		arm.translateAndRotate(pose);
		collector.submitModelPart(emitter, pose, saber.solid, lightAround, OverlayTexture.NO_OVERLAY, null);
		collector.order(1).submitModelPart(emitter, pose, saber.glow, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, -1);
		pose.translate(0f, EMITTER / 16f, 0f);
		pose.scale(1f, out, 1f);
		pose.translate(0f, -EMITTER / 16f, 0f);
		collector.order(1).submitModelPart(core, pose, light, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, -1);
		collector.order(2).submitModelPart(halo, pose, light, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, -1);
		pose.popPose();
	}

	/** They come down from the shoulder in their sockets, one after the other; the one in use is the brightest. */
	private void gems(ModelPart arm, SuitLimbs.Frame limbs, PoseStack pose, SubmitNodeCollector collector, int light) {
		pose.pushPose();
		arm.translateAndRotate(pose);
		for (InfinityStone stone : InfinityStone.values()) {
			int i = stone.ordinal();
			if (!limbs.stones().has(i)) continue;
			float come = Mth.clamp(limbs.gems() * 1.8f - i * 0.16f, 0f, 1f), y = Mth.lerp(come, -1f, GEMS[i][0]), half = GEMS[i][2];
			if (come <= 0f) continue;
			boolean thumb = stone == InfinityStone.TIME;
			float across = thumb ? -1f : -OUTSIDE, along = thumb ? -AHEAD : GEMS[i][1];
			int colour = (stone.ordinal() == limbs.stones().selected() ? 0xFF : 0xC8) << 24 | stone.color;
			collector.submitCustomGeometry(pose, SOCKET, (p, vc) -> plate(p, vc, thumb, across, y, along, half + 0.28f, 0.22f, 0xFFFFFFFF, light));
			collector.order(1).submitCustomGeometry(pose, GEM, (p, vc) -> plate(p, vc, thumb, across, y, along, half, 0.5f, colour, LightCoordsUtil.FULL_BRIGHT));
		}
		pose.popPose();
	}

	/** A small square block on the outside of the arm, or on its front. */
	private static void plate(PoseStack.Pose pose, VertexConsumer vc, boolean front, float x, float y, float z, float half, float thick, int argb, int light) {
		float dx = front ? half : thick, dz = front ? thick : half;
		GeometryUtil.box(pose, vc, (x - dx) / 16f, (y - half) / 16f, (z - dz) / 16f, (x + dx) / 16f, (y + half) / 16f, (z + dz) / 16f, argb, light);
	}

	/** On one's own right arm, already posed. */
	static void renderHand(SuitLimbs.Frame limbs, PoseStack pose, SubmitNodeCollector collector, int light, ModelPart arm) {
		if (latest == null || limbs == null) return;
		if (limbs.blade() > 0f) latest.saber(arm, limbs.blade(), pose, collector, light);
		if (limbs.gems() > 0f) latest.gems(arm, limbs, pose, collector, light);
	}

	/** The minigun of a War Machine that nobody is in, folded on its back. */
	static void renderFolded(ModelPart body, PoseStack pose, SubmitNodeCollector collector, int light) {
		if (latest == null) return;
		pose.pushPose();
		body.translateAndRotate(pose);
		latest.minigun(0f, 0f, 0f, pose, collector, light);
		pose.popPose();
	}

	/** The four legs through one's own eyes: what of them comes in front. @param pose that of the body, in front of the camera */
	static void renderOwn(SuitLimbs.Frame limbs, PoseStack pose, SubmitNodeCollector collector, int light) {
		if (latest != null && limbs != null && limbs.out() > 0f) for (int leg = 0; leg < 4; leg++) latest.leg(limbs, leg, pose, collector, light);
	}

	/** Between the inside of an arm and the flank, as wide as the arm is raised. */
	private void sail(ModelPart arm, ModelPart cloth, float side, float open, PoseStack pose, SubmitNodeCollector collector, int light) {
		pose.pushPose();
		arm.translateAndRotate(pose);
		pose.translate(side / 16f, 0f, 0f);
		pose.scale(open, 1f, 1f);
		collector.submitModelPart(cloth, pose, sails.solid, light, OverlayTexture.NO_OVERLAY, null);
		pose.popPose();
	}

	private void wing(ModelPart wing, int side, float y, float droop, float beat, float out, PoseStack pose, SubmitNodeCollector collector, int light) {
		pose.pushPose();
		pose.translate(side * 1f / 16f, y / 16f, 2.6f / 16f);
		pose.rotate(new Quaternionf().rotationY(-side * (0.35f + beat)).rotateZ(side * droop));
		pose.scale(out, out, out);
		collector.order(1).submitModelPart(wing, pose, wings.clear, light, OverlayTexture.NO_OVERLAY, null);
		collector.order(2).submitModelPart(wing, pose, wings.glow, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, -1);
		pose.popPose();
	}

	private void leg(SuitLimbs.Frame limbs, int leg, PoseStack pose, SubmitNodeCollector collector, int light) {
		float[] p = limbs.legs();
		int i = leg * 6;
		Vector3f root = new Vector3f(leg < 2 ? -ROOT_X : ROOT_X, ROOT_Y[leg % 2], ROOT_Z);
		// Grows out of the back.
		Vector3f knee = root.lerp(new Vector3f(p[i], p[i + 1], p[i + 2]), limbs.out(), new Vector3f());
		Vector3f tip = root.lerp(new Vector3f(p[i + 3], p[i + 4], p[i + 5]), limbs.out(), new Vector3f());
		segment(thigh, THIGH, root, knee, pose, collector, light);
		segment(blade, BLADE, knee, tip, pose, collector, light);
	}

	/** Stretched a little when it has to: these are nanites. */
	private void segment(ModelPart part, float length, Vector3f from, Vector3f to, PoseStack pose, SubmitNodeCollector collector, int light) {
		Vector3f along = to.sub(from, new Vector3f());
		float far = along.length();
		if (far < 0.5f) return;
		pose.pushPose();
		pose.translate(from.x / 16f, from.y / 16f, from.z / 16f);
		pose.rotate(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), along.div(far)));
		pose.scale(1f, far / length, 1f);
		collector.submitModelPart(part, pose, legs.solid, light, OverlayTexture.NO_OVERLAY, null);
		collector.order(1).submitModelPart(part, pose, legs.glow, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, -1);
		pose.popPose();
	}
}
