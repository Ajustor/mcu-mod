package com.mcumod.client.render.hela;

import com.mcumod.McuMod;
import com.mcumod.client.render.portal.LivePortals;
import com.mcumod.phases.hela.Embers;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Embers that rise all around, as many as the sky has turned. They hang in the world, not on the screen: one walks between them. */
final class RagnarokView {

	private static final RenderType HALO = RenderTypes.eyes(McuMod.id("textures/entity/glow.png"));
	private static final int COUNT = 220;
	/** Side of the block of air that is repeated around the camera. */
	private static final float ROOM = 44, HIGH = 26;

	private RagnarokView() {
	}

	static void register() {
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
			if (LivePortals.isDrawing()) return;
			Embers embers = EmberSky.now();
			if (embers == null) return;
			double time = EmberSky.time();
			float strength = embers.strength(time), red = embers.red(time);
			if (strength < 0.02f) return;
			Vec3 camera = context.levelState().cameraRenderState.pos;
			PoseStack pose = context.poseStack();
			context.submitNodeCollector().submitCustomGeometry(pose, HALO, (p, vc) -> {
				for (int i = 0; i < COUNT * strength; i++) ember(p, vc, i, time, camera, red);
			});
		});
	}

	private static float some(int i, int what) {
		int mixed = (i * 73856093 ^ what * 19349663) * 0x45D9F3B;
		mixed = (mixed ^ mixed >>> 15) * 0x45D9F3B;
		return ((mixed ^ mixed >>> 13) & 0xFFFF) / 65535f;
	}

	/** Where it is in that room, from -half to half around the camera, wherever the camera goes. */
	private static float within(double at, double camera, float side) {
		double x = (at - camera) % side;
		if (x < 0) x += side;
		return (float) (x - side / 2);
	}

	private static void ember(PoseStack.Pose pose, VertexConsumer vc, int i, double time, Vec3 camera, float red) {
		double sway = time * (0.012 + 0.02 * some(i, 5)) + i;
		float x = within(some(i, 1) * ROOM + Math.sin(sway) * 1.4, camera.x, ROOM), y = within(some(i, 2) * HIGH + time * (0.02 + 0.05 * some(i, 3)), camera.y, HIGH), z = within(some(i, 4) * ROOM + Math.cos(sway * 0.8) * 1.4, camera.z, ROOM);
		float away = (float) Math.sqrt(x * x + y * y + z * z);
		// None in the eyes, and none that appears or leaves at the edge of the room.
		float shown = Mth.clamp((away - 1.6f) / 2.5f, 0f, 1f) * Mth.clamp((ROOM / 2 - Math.max(Math.abs(x), Math.abs(z))) / 5, 0f, 1f) * Mth.clamp((HIGH / 2 - Math.abs(y)) / 4, 0f, 1f);
		shown *= 0.55f + 0.45f * Mth.sin((float) (time % 72000) * (0.12f + 0.2f * some(i, 6)) + i);
		if (shown <= 0.03f) return;
		// One after the other, they turn from green to red.
		float own = Mth.clamp(red * 2.2f - some(i, 7) * 1.2f, 0f, 1f);
		int colour = 0xFF000000 | (int) (Mth.lerp(own, 70, 255) * shown) << 16 | (int) (Mth.lerp(own, 235, 104 - 50 * some(i, 8)) * shown) << 8 | (int) (Mth.lerp(own, 150, 30) * shown);
		float size = 0.045f + 0.06f * some(i, 9);
		// Facing the eye.
		float flat = (float) Math.sqrt(x * x + z * z) + 1.0e-4f, rx = z / flat * size, rz = -x / flat * size;
		float ux = -x * y / (flat * away) * size, uy = flat / away * size, uz = -z * y / (flat * away) * size;
		corner(pose, vc, x - rx + ux, y + uy, z - rz + uz, 0, 0, colour);
		corner(pose, vc, x - rx - ux, y - uy, z - rz - uz, 0, 1, colour);
		corner(pose, vc, x + rx - ux, y - uy, z + rz - uz, 1, 1, colour);
		corner(pose, vc, x + rx + ux, y + uy, z + rz + uz, 1, 0, colour);
	}

	private static void corner(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, float u, float v, int argb) {
		vc.addVertex(pose, x, y, z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
	}
}
