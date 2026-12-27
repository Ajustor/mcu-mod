package com.mcumod.client.render.ultron;

import com.mcumod.McuMod;
import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.client.render.GeometryUtil;
import com.mcumod.client.render.RuneDisc;
import com.mcumod.client.render.portal.LivePortals;
import com.mcumod.phases.ultron.Rising;
import com.mcumod.phases.ultron.UltronModule;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * A town that leaves the ground, of which not one block moves: its edge is lost in dust that streams down past it, pieces of street
 * hang in the air around, the ground shakes and the horizon tilts. All of it follows from a {@link Rising}.
 */
public final class RisingView {

	private static final RenderType RUBBLE = RenderTypes.entityCutout(McuMod.id("textures/entity/ultron/rubble.png")), VEIL = RenderTypes.entityTranslucent(McuMod.id("textures/entity/ultron/veil.png")),
			HALO = RenderTypes.eyes(McuMod.id("textures/entity/glow.png"));
	private static final int STONES = 58, SEGMENTS = 40;
	private static final int COLD = 0x8FE4FF;
	/** Beyond that nobody sees it. */
	private static final double FAR = 200;

	private RisingView() {
	}

	static void register() {
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
			Minecraft mc = Minecraft.getInstance();
			Rising rising = now(mc);
			if (rising == null) return;
			Vec3 camera = context.levelState().cameraRenderState.pos;
			if (camera.distanceTo(rising.heart()) > FAR) return;
			double time = time(mc);
			PoseStack pose = context.poseStack();
			SubmitNodeCollector out = context.submitNodeCollector();
			float lift = rising.lift(time);
			core(rising, camera, time, pose, out);
			if (lift <= 0.01f) return;
			for (int i = 0; i < STONES; i++) stone(mc.level, rising, i, lift, time, camera, pose, out);
			veil(mc.level, rising, lift, time, camera, pose, out);
		});
		ClientTickEvents.END_LEVEL_TICK.register(RisingView::dust);
	}

	private static Rising now(Minecraft mc) {
		return mc.level == null || LivePortals.isDrawing() ? null : mc.level.getAttached(UltronModule.RISING);
	}

	private static double time(Minecraft mc) {
		return mc.level.getGameTime() + (double) mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
	}

	// ------------------------------------------------------------------------------------------------ what the camera does

	/** Yaw, pitch and roll in degrees, null when it stays still. */
	public static float[] shake(Minecraft mc, Vec3 eye) {
		Rising rising = now(mc);
		if (rising == null) return null;
		double time = time(mc), away = eye.distanceTo(rising.heart());
		float near = (float) Mth.clamp((Rising.EDGE + 14 - away) / 14, 0, 1) * mc.options.screenEffectScale().get().floatValue();
		if (near <= 0) return null;
		float shake = rising.tremor(time) * near, lift = rising.lift(time) * near, t = (float) (time % 72000);
		// Two slow waves that never quite meet, and a tremor on top.
		float roll = lift * (1.5f * Mth.sin(t * 0.017f) + 0.8f * Mth.sin(t * 0.0113f + 1)) + shake * 0.7f * wave(t, 2.3f), pitch = lift * 0.7f * Mth.sin(t * 0.0131f + 2) + shake * 0.9f * wave(t, 2.9f);
		return new float[]{shake * 0.6f * wave(t, 2.6f), pitch, roll};
	}

	private static float wave(float t, float speed) {
		return 0.6f * Mth.sin(t * speed) + 0.4f * Mth.sin(t * speed * 1.73f + 1.1f);
	}

	// ------------------------------------------------------------------------------------------------ the engine

	private static void core(Rising rising, Vec3 camera, double time, PoseStack pose, SubmitNodeCollector out) {
		float t = (float) (time - rising.since());
		float power = switch (rising.phase()) {
			case WAKING -> Mth.clamp(t / 160f, 0f, 1f) * 0.7f;
			case SHAKING, ALOFT -> 1f;
			case SETTLING -> Mth.clamp(1 - t / 60f, 0f, 1f);
		};
		if (power <= 0.02f) return;
		Vec3 at = rising.heart().subtract(camera), towards = at.scale(-1).normalize();
		float beat = 1 + 0.12f * Mth.sin((float) (time % 72000) * 0.35f);
		RuneDisc.submit(out, pose, HALO, at, towards, 1.9 * power * beat, 0, RuneDisc.argb(COLD, 0.55f * power));
		RuneDisc.submit(out, pose, HALO, at.scale(0.99), towards, 0.8 * power * beat, 0, RuneDisc.argb(0xFFFFFF, 0.7f * power));
		if (!rising.block()) {
			// One without a block of its own: a spindle that turns in the air.
			pose.pushPose();
			pose.translate(at.x, at.y, at.z);
			pose.rotateDegrees(Axis.YP, (float) (time * 3 % 360));
			out.submitCustomGeometry(pose, RUBBLE, (p, vc) -> {
				for (int side = -1; side <= 1; side += 2) GeometryUtil.box(p, vc, -0.4f, side * 0.75f - 0.12f, -0.4f, 0.4f, side * 0.75f + 0.12f, 0.4f, 0xFF9AA3C0, LightCoordsUtil.FULL_BRIGHT);
				GeometryUtil.box(p, vc, -0.2f, -0.7f, -0.2f, 0.2f, 0.7f, 0.2f, 0xFFB8F0FF, LightCoordsUtil.FULL_BRIGHT);
			});
			pose.popPose();
		}
	}

	// ------------------------------------------------------------------------------------------------ what hangs in the air

	private static float some(int i, int what) {
		int mixed = (i * 73856093 ^ what * 19349663) * 0x45D9F3B;
		mixed = (mixed ^ mixed >>> 15) * 0x45D9F3B;
		return ((mixed ^ mixed >>> 13) & 0xFFFF) / 65535f;
	}

	private static void stone(ClientLevel level, Rising rising, int i, float lift, double time, Vec3 camera, PoseStack pose, SubmitNodeCollector out) {
		// The big ones outside, small ones over the streets, all above the heads.
		boolean outer = i % 3 != 0;
		float angle = some(i, 1) * Mth.TWO_PI + (float) (time % 72000) * 0.0006f * (outer ? 1 : -1), far = outer ? 28 + some(i, 2) * 20 : 9 + some(i, 2) * 20;
		float size = outer ? 0.5f + some(i, 3) * 1.5f : 0.14f + some(i, 3) * 0.3f;
		double x = rising.core().getX() + 0.5 + Math.cos(angle) * far, z = rising.core().getZ() + 0.5 + Math.sin(angle) * far;
		// They leave one after the other.
		float own = Mth.clamp(lift * 1.6f - some(i, 4) * 0.6f, 0f, 1f);
		if (own <= 0) return;
		float high = (outer ? 3 + some(i, 5) * 20 : 6 + some(i, 5) * 9) * own * own * (3 - 2 * own);
		int ground = outer ? rising.core().getY() - 2 : level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
		double y = ground - size + high + own * 0.5 * Math.sin(time * 0.03 + i);
		int light = LightCoordsUtil.getLightCoords(level, BlockPos.containing(x, y + 1, z));
		pose.pushPose();
		pose.translate(x - camera.x, y - camera.y, z - camera.z);
		pose.rotateDegrees(Axis.YP, some(i, 6) * 360 + (float) (time * (0.2 + some(i, 7) * 0.5) % 360));
		pose.rotateDegrees(Axis.XP, some(i, 8) * 360 * own + (float) (time * 0.25 % 360) * own);
		int tint = i % 4 == 0 ? 0xFFB58A74 : i % 4 == 1 ? 0xFFD8D2C4 : 0xFFFFFFFF;
		float flat = 0.35f + some(i, 9) * 0.5f, deep = 0.6f + some(i, 10) * 0.5f;
		out.submitCustomGeometry(pose, RUBBLE, (p, vc) -> {
			GeometryUtil.box(p, vc, -size, -size * flat, -size * deep, size, size * flat, size * deep, tint, light);
			// Not just a box: a second piece, still attached.
			GeometryUtil.box(p, vc, -size * 0.3f, -size * flat * 1.4f, -size * deep * 1.15f, size * 0.8f, size * flat * 0.5f, size * deep * 0.4f, tint, light);
		});
		pose.popPose();
	}

	/** Dust that streams down past the edge of the town, faster the more it has left the ground. */
	private static void veil(ClientLevel level, Rising rising, float lift, double time, Vec3 camera, PoseStack pose, SubmitNodeCollector out) {
		double inside = Math.hypot(camera.x - rising.heart().x, camera.z - rising.heart().z);
		// From far away it is a cloud over a town; right through it, it thins out.
		for (int layer = 0; layer < 2; layer++) {
			double radius = Rising.EDGE + layer * 9;
			float near = (float) Mth.clamp(Math.abs(inside - radius) / 7, 0, 1), alpha = lift * near * (layer == 0 ? 0.72f : 0.9f);
			if (alpha <= 0.02f) continue;
			Vec3 middle = rising.heart().subtract(camera);
			float drop = (float) (time * (0.012 + 0.006 * layer) * lift % 1), turn = (float) (time * 0.00006 * (layer * 2 - 1) % 1);
			float low = -22, foot = -2, top = layer == 0 ? 9 : 17;
			int light = LightCoordsUtil.getLightCoords(level, BlockPos.containing(rising.heart().add(0, 20, 0)));
			int full = RuneDisc.argb(0xFFFFFF, alpha), none = RuneDisc.argb(0xFFFFFF, 0);
			out.submitCustomGeometry(pose, VEIL, (p, vc) -> {
				for (int i = 0; i < SEGMENTS; i++) {
					float a = i / (float) SEGMENTS, b = (i + 1) / (float) SEGMENTS;
					strip(p, vc, middle, radius, a, b, low, foot, full, full, drop, turn, light);
					strip(p, vc, middle, radius, a, b, foot, top, full, none, drop, turn, light);
				}
			});
		}
	}

	private static void strip(PoseStack.Pose pose, VertexConsumer vc, Vec3 middle, double radius, float a, float b, float y0, float y1, int below, int above, float drop, float turn, int light) {
		float u0 = a * 6 + turn, u1 = b * 6 + turn, v0 = -y0 / 34f - drop, v1 = -y1 / 34f - drop;
		corner(pose, vc, middle, radius, a, y0, below, u0, v0, light);
		corner(pose, vc, middle, radius, b, y0, below, u1, v0, light);
		corner(pose, vc, middle, radius, b, y1, above, u1, v1, light);
		corner(pose, vc, middle, radius, a, y1, above, u0, v1, light);
	}

	private static void corner(PoseStack.Pose pose, VertexConsumer vc, Vec3 middle, double radius, float turn, float y, int argb, float u, float v, int light) {
		double angle = turn * Math.PI * 2;
		vc.addVertex(pose, (float) (middle.x + Math.cos(angle) * radius), (float) (middle.y + y), (float) (middle.z + Math.sin(angle) * radius)).setColor(argb).setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
	}

	/** What trickles from the houses, and what rises from between the stones of the street. */
	private static void dust(ClientLevel level) {
		Minecraft mc = Minecraft.getInstance();
		Rising rising = now(mc);
		if (rising == null || mc.player == null || mc.isPaused() || mc.player.position().distanceTo(rising.heart()) > Rising.EDGE + 20) return;
		double time = level.getGameTime();
		float tremor = rising.tremor(time), lift = rising.lift(time);
		if (rising.phase() != Rising.Phase.SETTLING && level.getGameTime() % 2 == 0) {
			BeamRenderer.glow(rising.heart(), COLD, 0.5f, 3);
			DynamicLights.flash(rising.heart(), 13, 3);
		}
		RandomSource random = level.getRandom();
		for (int i = 0; i < Math.round(tremor * 14) + (lift > 0 ? 2 : 0); i++) {
			double x = mc.player.getX() + (random.nextDouble() - 0.5) * 36, z = mc.player.getZ() + (random.nextDouble() - 0.5) * 36;
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
			BlockState under = level.getBlockState(BlockPos.containing(x, y - 1, z));
			if (under.isAir()) under = Blocks.COBBLESTONE.defaultBlockState();
			level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, under), x, y + 0.1, z, 0, 0.12 + tremor * 0.2, 0);
			if (lift > 0.3f && random.nextInt(5) == 0) level.addParticle(ParticleTypes.WHITE_ASH, x, y + 2 + random.nextDouble() * 6, z, 0, -0.3, 0);
		}
	}
}
