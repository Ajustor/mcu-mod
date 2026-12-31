package com.mcumod.client.render.falcon;

import com.mcumod.McuMod;
import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.client.render.SuitModelLoader;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** The pack, its two wings of three segments each, and a pistol in each hand while they fire. Drawn by tools/gen_falcon.py, with the same joints. */
public class WingsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

	private static final String ID = "falcon_wings", DRONE = "redwing";
	private static final String[] SEGMENTS = {"inner", "middle", "outer"};
	/** How long each is, and where its blades come out from under their cover, in pixels. */
	private static final float[] LONG = {9, 11, 13}, ROOT = {2.4f, 2.4f, 1.9f};
	private static final float JOINT_X = 2.5f, JOINT_Y = 2.5f, JOINT_Z = 4.2f, NOZZLE_X = 2.75f, NOZZLE_Y = 10.6f, NOZZLE_Z = 4.15f;
	/** Degrees of each segment from the one before, folded, half way, spread: around z. And in front of the chest: around y, then around z. */
	private static final float[][] FOLDED = {{-86, 175, -177}, {-28, 52, -40}, {14, -6, -8}};
	private static final float[] AROUND = {-32, -88, -52}, RAISED = {22, -6, -4};

	private static WingsLayer latest;
	private final ModelPart pack, pistol, pistolLeft;
	private final ModelPart[][] arms = new ModelPart[2][3], blades = new ModelPart[2][3];
	private final RenderType solid = RenderTypes.entityCutout(texture(ID, "")), glow = RenderTypes.entityTranslucentEmissive(texture(ID, "_emissive")), metal = RenderTypes.entityCutout(texture(DRONE, ""));

	static Identifier texture(String id, String suffix) {
		return McuMod.id("textures/entity/suit/" + id + suffix + ".png");
	}

	static ModelLayerLocation layer(String id, String part, boolean mirror) {
		return new ModelLayerLocation(McuMod.id("limb_" + id), mirror ? part + "_mirrored" : part);
	}

	static void register() {
		register(ID, "pack", false);
		register(DRONE, "body", false);
		for (boolean mirror : new boolean[]{false, true}) {
			register(DRONE, "pistol", mirror);
			for (String segment : SEGMENTS) {
				register(ID, segment, mirror);
				register(ID, segment + "_blades", mirror);
			}
		}
	}

	private static void register(String id, String part, boolean mirror) {
		ModelLayerRegistry.registerModelLayer(layer(id, part, mirror), () -> SuitModelLoader.loadLimb(id, part, mirror));
	}

	public WingsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityRendererProvider.Context context) {
		super(parent);
		pack = context.bakeLayer(layer(ID, "pack", false));
		pistol = context.bakeLayer(layer(DRONE, "pistol", false));
		pistolLeft = context.bakeLayer(layer(DRONE, "pistol", true));
		for (int side = 0; side < 2; side++) for (int i = 0; i < 3; i++) {
			arms[side][i] = context.bakeLayer(layer(ID, SEGMENTS[i], side == 1));
			blades[side][i] = context.bakeLayer(layer(ID, SEGMENTS[i] + "_blades", side == 1));
		}
		latest = this;
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		WingsView.Frame frame = state.getData(WingsView.WINGS);
		if (frame == null || state.isInvisible) return;
		if (frame.guns() > 0.5f) for (int side = 0; side < 2; side++) {
			pose.pushPose();
			(side == 0 ? getParentModel().rightArm : getParentModel().leftArm).translateAndRotate(pose);
			gun(side, pose, collector, light);
			pose.popPose();
		}
		pose.pushPose();
		getParentModel().body.translateAndRotate(pose);
		draw(pack, pose, collector, light);
		collector.order(1).submitModelPart(pack, pose, glow, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, (int) (70 + 185 * frame.push()) << 24 | 0xFFFFFF);
		if (frame.push() > 0.03f) {
			float length = (0.35f + 0.75f * frame.push()) * (0.9f + 0.1f * Mth.sin(state.ageInTicks * 2.3f));
			for (int side = -1; side <= 1; side += 2) {
				Vec3 from = new Vec3(side * NOZZLE_X / 16, NOZZLE_Y / 16, NOZZLE_Z / 16);
				BeamRenderer.jet(pose, collector, from, from.add(0, length, 0), 0.13f * frame.push());
			}
		}
		for (int side = 0; side < 2; side++) wing(side, frame, pose, collector, light);
		pose.popPose();
	}

	private void gun(int side, PoseStack pose, SubmitNodeCollector collector, int light) {
		collector.submitModelPart(side == 0 ? pistol : pistolLeft, pose, metal, light, OverlayTexture.NO_OVERLAY, null);
	}

	/** On one's own arm, already posed. */
	public static void renderHand(WingsView.Frame frame, PoseStack pose, SubmitNodeCollector collector, int light, ModelPart arm, boolean right) {
		if (latest == null || frame == null || frame.guns() <= 0.5f) return;
		pose.pushPose();
		arm.translateAndRotate(pose);
		latest.gun(right ? 0 : 1, pose, collector, light);
		pose.popPose();
	}

	private void draw(ModelPart part, PoseStack pose, SubmitNodeCollector collector, int light) {
		collector.submitModelPart(part, pose, solid, light, OverlayTexture.NO_OVERLAY, null);
	}

	private static float smooth(float t) {
		return t * t * (3 - 2 * t);
	}

	/** Each segment hangs from the end of the one before: folded they lie one behind the other on the back. */
	private void wing(int side, WingsView.Frame frame, PoseStack pose, SubmitNodeCollector collector, int light) {
		float way = side == 0 ? 1 : -1, guard = smooth(frame.shield()), out = Math.max(smooth(frame.open()), guard);
		float folded = 1 - out, behind = folded * 1.7f, apart = folded * 1.15f, shown = Mth.clamp(out * 1.6f - 0.6f, 0, 1);
		pose.pushPose();
		pose.translate(-way * JOINT_X / 16, JOINT_Y / 16, (JOINT_Z + behind) / 16);
		if (out > 0) pose.rotate(new Quaternionf().rotationZ(frame.bank() * out));
		for (int i = 0; i < 3; i++) {
			float half = Math.min(1, out * 2), rest = Math.max(0, out * 2 - 1);
			float open = Mth.lerp(rest, Mth.lerp(half, FOLDED[0][i], FOLDED[1][i]), FOLDED[2][i]) + (float) Math.toDegrees(frame.flex()) * out * i;
			float turn = Mth.lerp(guard, open, RAISED[i]) * Mth.DEG_TO_RAD;
			if (i > 0) pose.translate(-way * LONG[i - 1] / 16, 0, apart / 16);
			pose.rotate(new Quaternionf().rotationY(way * AROUND[i] * guard * Mth.DEG_TO_RAD).rotateZ(way * turn));
			draw(arms[side][i], pose, collector, light);
			if (shown > 0) { // they slide out, and get longer
				pose.pushPose();
				float size = 0.08f + 0.92f * shown;
				pose.translate(0, (ROOT[i] * (1 - size) - 1.5f * (1 - shown)) / 16, 0);
				pose.scale(1, size, 1);
				draw(blades[side][i], pose, collector, light);
				pose.popPose();
			}
		}
		pose.popPose();
	}
}
