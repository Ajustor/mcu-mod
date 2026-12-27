package com.mcumod.client.render.dormammu;

import com.mcumod.McuMod;
import com.mcumod.client.render.RuneDisc;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/** What all of it is drawn with: a few pictures made by tools/gen_dormammu.py, and flat shapes on the ground. */
final class Paint {

	static final RenderType PLAIN = glow("plain"), MARK = glow("mark"), KNOT = glow("knot"), DIAL = glow("dial"), EDGE = glow("rift_edge");
	static final RenderType INSIDE = RenderTypes.entityCutout(id("rift")), DARK = RenderTypes.entityTranslucent(id("plain")), STAIN = RenderTypes.entityTranslucent(id("stain")),
			VEINS = RenderTypes.entityTranslucent(id("veins"));
	static final int GREEN = 0x5BE07A, AMBER = 0xFFB347, RED = 0xFF5A3C, COLD = 0x4FD6C4;

	private Paint() {
	}

	private static net.minecraft.resources.Identifier id(String name) {
		return McuMod.id("textures/entity/dormammu/" + name + ".png");
	}

	private static RenderType glow(String name) {
		return RenderTypes.eyes(id(name));
	}

	static void corner(PoseStack.Pose pose, VertexConsumer vc, double x, double y, double z, float u, float v, int argb, int light) {
		vc.addVertex(pose, (float) x, (float) y, (float) z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
	}

	/** Part of a ring lying on the ground, seen from above. @param at its middle, from the camera; angles in radians */
	static void sector(OrderedSubmitNodeCollector out, PoseStack pose, RenderType type, Vec3 at, double inner, double outer, double from, double to, int argb) {
		int steps = Math.max(2, (int) Math.ceil((to - from) / 0.16));
		out.submitCustomGeometry(pose, type, (p, vc) -> {
			for (int i = 0; i < steps; i++) {
				double a = from + (to - from) * i / steps, b = from + (to - from) * (i + 1) / steps;
				double ax = Math.cos(a), az = Math.sin(a), bx = Math.cos(b), bz = Math.sin(b);
				corner(p, vc, at.x + ax * inner, at.y, at.z + az * inner, 0.5f, 0.5f, argb, LightCoordsUtil.FULL_BRIGHT);
				corner(p, vc, at.x + bx * inner, at.y, at.z + bz * inner, 0.5f, 0.5f, argb, LightCoordsUtil.FULL_BRIGHT);
				corner(p, vc, at.x + bx * outer, at.y, at.z + bz * outer, 0.5f, 0.5f, argb, LightCoordsUtil.FULL_BRIGHT);
				corner(p, vc, at.x + ax * outer, at.y, at.z + az * outer, 0.5f, 0.5f, argb, LightCoordsUtil.FULL_BRIGHT);
			}
		});
	}

	/** A wall that goes round, seen from both sides; it may fade upwards. */
	static void wall(OrderedSubmitNodeCollector out, PoseStack pose, RenderType type, Vec3 at, double radius, double from, double to, double high, int below, int above) {
		int steps = Math.max(2, (int) Math.ceil((to - from) / 0.16));
		out.submitCustomGeometry(pose, type, (p, vc) -> {
			for (int i = 0; i < steps; i++) {
				double a = from + (to - from) * i / steps, b = from + (to - from) * (i + 1) / steps;
				double ax = at.x + Math.cos(a) * radius, az = at.z + Math.sin(a) * radius, bx = at.x + Math.cos(b) * radius, bz = at.z + Math.sin(b) * radius;
				for (int side = 0; side < 2; side++) {
					double x0 = side == 0 ? ax : bx, z0 = side == 0 ? az : bz, x1 = side == 0 ? bx : ax, z1 = side == 0 ? bz : az;
					corner(p, vc, x0, at.y, z0, 0.5f, 0.5f, below, LightCoordsUtil.FULL_BRIGHT);
					corner(p, vc, x1, at.y, z1, 0.5f, 0.5f, below, LightCoordsUtil.FULL_BRIGHT);
					corner(p, vc, x1, at.y + high, z1, 0.5f, 0.5f, above, LightCoordsUtil.FULL_BRIGHT);
					corner(p, vc, x0, at.y + high, z0, 0.5f, 0.5f, above, LightCoordsUtil.FULL_BRIGHT);
				}
			}
		});
	}

	/** An upright picture, from both sides. @param aside unit vector along its width */
	static void upright(OrderedSubmitNodeCollector out, PoseStack pose, RenderType type, Vec3 foot, Vec3 aside, double wide, double high, int argb) {
		Vec3 a = aside.scale(wide / 2);
		out.submitCustomGeometry(pose, type, (p, vc) -> {
			for (int side = -1; side <= 1; side += 2) {
				float u0 = side < 0 ? 0 : 1, u1 = 1 - u0;
				Vec3 l = foot.add(a.scale(side)), r = foot.subtract(a.scale(side));
				corner(p, vc, l.x, l.y + high, l.z, u0, 0, argb, LightCoordsUtil.FULL_BRIGHT);
				corner(p, vc, l.x, l.y, l.z, u0, 1, argb, LightCoordsUtil.FULL_BRIGHT);
				corner(p, vc, r.x, r.y, r.z, u1, 1, argb, LightCoordsUtil.FULL_BRIGHT);
				corner(p, vc, r.x, r.y + high, r.z, u1, 0, argb, LightCoordsUtil.FULL_BRIGHT);
			}
		});
	}

	/** A tear in the world. @param open from 0 to 1 */
	static void rift(OrderedSubmitNodeCollector out, PoseStack pose, Vec3 foot, float yaw, float open, double time, int colour) {
		if (open <= 0.01f) return;
		Vec3 aside = Vec3.directionFromRotation(0, yaw + 90), front = Vec3.directionFromRotation(0, yaw);
		double wide = 2.1 * open * (1 + 0.05 * Math.sin(time * 0.13)), high = 3.3 * (0.6 + 0.4 * open);
		upright(out, pose, INSIDE, foot, aside, wide, high, 0xFF000000 | mix(colour, 0x101018, 0.55f));
		for (int side = -1; side <= 1; side += 2) upright(out, pose, EDGE, foot.add(front.scale(0.03 * side)), aside, wide * 1.04, high, RuneDisc.argb(colour, 0.95f));
	}

	static int mix(int a, int b, float t) {
		int out = 0;
		for (int shift = 0; shift <= 16; shift += 8) out |= Math.round((a >> shift & 255) * (1 - t) + (b >> shift & 255) * t) << shift;
		return out;
	}
}
