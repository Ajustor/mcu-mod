package com.mcumod.client.render.skull;

import com.mcumod.McuMod;
import com.mcumod.client.OldWorld;
import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.client.render.RuneDisc;
import com.mcumod.phases.skull.SkullFx;
import com.mcumod.phases.skull.SkullPathRules;
import com.mcumod.phases.story.entity.EnergyBolt;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** The light of the Tesseract out of its cell: blue, and red where somebody gives orders. */
final class SkullLight {

	static final int BLUE = EnergyBolt.TESSERACT, PALE = 0xD6F0FF, RED = 0xD0303A;
	private static final RenderType RING = RenderTypes.eyes(McuMod.id("textures/entity/shock_ring.png"));
	private static final RenderType HALO = RenderTypes.eyes(McuMod.id("textures/entity/glow.png"));
	private static final RenderType MARK = RenderTypes.eyes(McuMod.id("textures/entity/skull_mark.png"));
	private static final Vec3 UP = new Vec3(0, 1, 0);

	/** Something drawn for some ticks. */
	private record Light(long start, int life, Drawing drawing) {
	}

	private interface Drawing {
		/** @param age in ticks; @param left from 1 down to 0 */
		void draw(Pen pen, float age, float left);
	}

	private static final List<Light> LIGHTS = new ArrayList<>();

	private SkullLight() {
	}

	private record Pen(SubmitNodeCollector out, PoseStack pose, Vec3 camera, float partial) {

		void disc(RenderType what, Vec3 at, Vec3 normal, double size, double turn, int rgb, float alpha) {
			RuneDisc.submit(out, pose, what, at.subtract(camera), normal, size, turn, RuneDisc.argb(rgb, Math.clamp(alpha, 0f, 1f)));
		}

		void ring(Vec3 at, Vec3 normal, double size, int rgb, float alpha) {
			disc(RING, at, normal, size, 0, rgb, alpha);
		}

		void glow(Vec3 at, double size, int rgb, float alpha) {
			disc(HALO, at, camera.subtract(at).normalize(), size, 0, rgb, alpha);
		}

		void beam(Vec3 from, Vec3 to, int rgb, float width, float alpha) {
			BeamRenderer.beam(pose, out, from.subtract(camera), to.subtract(camera), rgb, width, Math.clamp(alpha, 0f, 1f));
		}
	}

	static void register() {
		OldWorld.forget(LIGHTS::clear);
		ClientPlayNetworking.registerGlobalReceiver(SkullFx.TYPE, (payload, context) -> {
			ClientLevel level = context.client().level;
			if (level != null) show(level, payload);
		});
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level == null || LIGHTS.isEmpty()) return;
			float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
			double now = mc.level.getGameTime() + partial;
			LIGHTS.removeIf(l -> now >= l.start + l.life || now < l.start - 2);
			Pen pen = new Pen(context.submitNodeCollector(), context.poseStack(), context.levelState().cameraRenderState.pos, partial);
			for (Light l : LIGHTS) {
				float age = (float) Math.max(0, now - l.start);
				l.drawing.draw(pen, age, 1 - age / l.life);
			}
		});
	}

	private static void add(ClientLevel level, int life, Drawing drawing) {
		LIGHTS.add(new Light(level.getGameTime(), life, drawing));
	}

	private static void show(ClientLevel level, SkullFx fx) {
		Entity entity = fx.entity() < 0 ? null : level.getEntity(fx.entity());
		switch (fx.kind()) {
			case MARK -> mark(level, fx.at(), fx.size());
			case BURST -> burst(level, fx.at(), fx.size());
			case OVERFLOW -> overflow(level, fx.at(), fx.size());
			case ORDER -> order(level, fx.at(), fx.size());
			case TARGET -> target(level, entity, fx.at(), fx.size());
			case SURGE -> surge(level, fx.at());
		}
	}

	/** Brighter and brighter, with a ring that closes on its middle: what is left of the time to leave. */
	private static void mark(ClientLevel level, Vec3 at, float size) {
		int life = SkullPathRules.SIGN + 2;
		add(level, life, (pen, age, left) -> {
			float grown = 1 - Math.max(0, 1 - age / 5), warn = Math.min(1, age / SkullPathRules.SIGN);
			double wide = size * (1 - (1 - grown) * (1 - grown));
			pen.disc(MARK, at.add(0, 0.05, 0), UP, wide, age * 0.03, 0xFFFFFF, 0.55f + 0.45f * warn);
			pen.ring(at.add(0, 0.08, 0), UP, wide * (1 - 0.92 * warn), PALE, 0.9f);
			for (int i = 0; i < 8; i++) {
				double a = i * Math.PI / 4 + age * 0.06;
				Vec3 foot = at.add(Math.cos(a) * wide * 0.96, 0.05, Math.sin(a) * wide * 0.96);
				pen.beam(foot, foot.add(0, 0.15 + 0.75 * warn, 0), BLUE, 0.03f, 0.4f + 0.5f * warn);
			}
		});
		DynamicLights.flash(at.add(0, 1, 0), 8, life);
	}

	private static void burst(ClientLevel level, Vec3 at, float size) {
		add(level, 11, (pen, age, left) -> {
			double out = 1 - left * left;
			pen.glow(at.add(0, 0.7, 0), size * (0.5 + 0.5 * out), BLUE, left);
			pen.glow(at.add(0, 0.6, 0), size * 0.5 * left + 0.1, PALE, left);
			pen.ring(at.add(0, 0.1, 0), UP, size * (0.5 + 0.7 * out), BLUE, left);
			pen.ring(at.add(0, 0.1 + 1.6 * out, 0), UP, size * 0.75 * (0.6 + 0.4 * out), PALE, 0.8f * left);
			for (int i = 0; i < 10; i++) {
				double a = i * Math.PI / 5 + 0.3, r = size * (0.2 + 0.55 * ((i * 7) % 10) / 10.0);
				Vec3 foot = at.add(Math.cos(a) * r, 0, Math.sin(a) * r);
				pen.beam(foot, foot.add(Math.cos(a) * 0.4 * out, (1 + (i * 3) % 5 * 0.35) * Math.min(1, age / 2.5), Math.sin(a) * 0.4 * out), BLUE, 0.09f, left);
			}
		});
		level.addParticle(ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 0, 0, 0);
		sparks(level, at.add(0, 0.6, 0), 0.7, 26, 0.12);
		DynamicLights.flash(at.add(0, 1, 0), 13, 8);
	}

	private static void overflow(ClientLevel level, Vec3 at, float size) {
		Vec3 heart = at.add(0, 1, 0);
		add(level, 16, (pen, age, left) -> {
			double out = 1 - left * left * left;
			pen.glow(heart, size * 0.7 * left + 0.3, PALE, left);
			pen.glow(heart, size * (0.4 + 0.5 * out), BLUE, 0.7f * left);
			pen.ring(at.add(0, 0.1, 0), UP, size * out, BLUE, left);
			pen.ring(at.add(0, 0.12, 0), UP, size * out * 0.8, PALE, 0.7f * left);
			for (int i = 0; i < 3; i++) pen.ring(heart, new Vec3(Math.cos(i * 1.05 + age * 0.08), 0.45, Math.sin(i * 1.05 + age * 0.08)).normalize(), size * 0.75 * out, BLUE, 0.7f * left);
			// Forks of it all around, broken as lightning is.
			for (int i = 0; i < 14; i++) {
				double a = i * Math.PI / 7 + 0.15 * Math.sin(i * 5), lift = 0.5 * Math.sin(i * 2.4);
				Vec3 way = new Vec3(Math.cos(a), lift, Math.sin(a)), across = new Vec3(-Math.sin(a), 0.3, Math.cos(a));
				Vec3 last = heart.add(way.scale(0.35));
				for (int k = 1; k <= 4; k++) {
					Vec3 next = heart.add(way.scale(size * out * k / 4)).add(across.scale(0.28 * Math.sin(i * 3.7 + k * 2.9 + Math.floor(age / 2) * 1.7)));
					pen.beam(last, next, i % 4 == 0 ? PALE : BLUE, 0.06f, left);
					last = next;
				}
			}
		});
		sparks(level, heart, 0.5, 50, 0.35);
		DynamicLights.flash(heart, 15, 12);
	}

	/** As far as he is heard. */
	private static void order(ClientLevel level, Vec3 at, float size) {
		add(level, 18, (pen, age, left) -> {
			double out = 1 - left * left;
			pen.ring(at.add(0, 0.1, 0), UP, 0.5 + size * out, RED, left);
			pen.ring(at.add(0, 0.12, 0), UP, 0.4 + size * out * 0.93, BLUE, 0.8f * left);
			pen.ring(at.add(0, 1.2, 0), UP, 0.4 + 1.6 * out, RED, 0.7f * left);
		});
		DynamicLights.flash(at.add(0, 1, 0), 10, 10);
	}

	/** Comes down on whoever it is about, and closes at their feet. */
	private static void target(ClientLevel level, Entity entity, Vec3 there, float tall) {
		add(level, 28, (pen, age, left) -> {
			Vec3 at = entity == null || entity.isRemoved() ? there : entity.getPosition(pen.partial);
			float down = Math.min(1, age / 9), wide = entity == null ? 0.6f : entity.getBbWidth();
			pen.ring(at.add(0, (tall + 0.9) * (1 - down) + 0.08, 0), UP, wide + 1.4 * (1 - down) + 0.35, RED, Math.min(1, left * 2));
			if (age > 8) pen.ring(at.add(0, 0.07, 0), UP, wide + 0.3 + (age - 8) * 0.05, BLUE, left);
			for (int i = 0; i < 4; i++) {
				double a = i * Math.PI / 2 + 0.78, r = wide + 0.35 + 1.2 * (1 - down);
				Vec3 over = at.add(Math.cos(a) * r, tall + 0.35, Math.sin(a) * r);
				pen.beam(over, over.add(-Math.cos(a) * 0.3, -0.3, -Math.sin(a) * 0.3), RED, 0.05f, Math.min(1, left * 2));
			}
		});
	}

	private static void surge(ClientLevel level, Vec3 at) {
		BeamRenderer.glow(at, BLUE, 1.1f, 6);
		add(level, 8, (pen, age, left) -> pen.ring(at, pen.camera().subtract(at).normalize(), 0.3 + 0.16 * age, PALE, left));
		sparks(level, at, 0.25, 16, 0.25);
		DynamicLights.flash(at, 11, 5);
	}

	static void sparks(ClientLevel level, Vec3 at, double spread, int count, double speed) {
		RandomSource random = level.getRandom();
		for (int i = 0; i < count; i++) {
			level.addParticle(i % 3 == 0 ? ParticleTypes.ELECTRIC_SPARK : new DustParticleOptions(i % 4 == 0 ? PALE : BLUE, 0.8f), at.x + random.nextGaussian() * spread, at.y + random.nextGaussian() * spread, at.z + random.nextGaussian() * spread,
					random.nextGaussian() * speed, random.nextGaussian() * speed, random.nextGaussian() * speed);
		}
	}
}
