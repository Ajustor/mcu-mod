package com.mcumod.client.render.loki;

import com.mcumod.client.OldWorld;
import com.mcumod.McuMod;
import com.mcumod.client.anim.OwnWeapons;
import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.client.fx.ChannelFx;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.client.render.RuneDisc;
import com.mcumod.phases.loki.LokiFx;
import com.mcumod.phases.loki.LokiPath;
import com.mcumod.phases.loki.LokiPathRules;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The light of his magic: green, with an edge of gold. Everybody around is told of the same thing at the same place. */
final class LokiLight {

	private static final int GREEN = LokiPath.EMERALD, GOLD = LokiPath.GOLD, PALE = 0xB9FFD9;
	private static final RenderType RING = RenderTypes.eyes(McuMod.id("textures/entity/shock_ring.png"));
	private static final RenderType HALO = RenderTypes.eyes(McuMod.id("textures/entity/glow.png"));
	private static final RenderType SIGN = RenderTypes.eyes(McuMod.id("textures/entity/loki_sign.png"));
	private static final RenderType BLADE = RenderTypes.eyes(McuMod.id("textures/entity/loki_blade.png"));
	private static final Vec3 UP = new Vec3(0, 1, 0);

	/** Something drawn for some ticks. */
	private record Light(long start, int life, Drawing drawing) {
	}

	private interface Drawing {
		/** @param age in ticks; @param left from 1 down to 0 */
		void draw(Pen pen, float age, float left);
	}

	private static final List<Light> LIGHTS = new ArrayList<>();

	private LokiLight() {
	}

	/** Another world: nothing of this one shines there. */
	private static void forget() {
		LIGHTS.clear();
	}

	private record Pen(SubmitNodeCollector out, PoseStack pose, Vec3 camera, float partial) {

		void ring(Vec3 at, Vec3 normal, double size, int rgb, float alpha) {
			RuneDisc.submit(out, pose, RING, at.subtract(camera), normal, size, 0, RuneDisc.argb(rgb, alpha));
		}

		/** Green, and gold where it ends. */
		void edged(Vec3 at, Vec3 normal, double size, float alpha) {
			ring(at, normal, size, GREEN, alpha);
			ring(at.add(normal.scale(0.015)), normal, size * 1.07, GOLD, alpha * 0.8f);
		}

		void glow(Vec3 at, double size, int rgb, float alpha) {
			Vec3 seen = at.subtract(camera);
			RuneDisc.submit(out, pose, HALO, seen, seen.scale(-1).normalize(), size, 0, RuneDisc.argb(rgb, alpha));
		}

		void beam(Vec3 from, Vec3 to, int rgb, float width, float alpha) {
			BeamRenderer.beam(pose, out, from.subtract(camera), to.subtract(camera), rgb, width, Math.clamp(alpha, 0f, 1f));
		}

		/** Point down, two sheets of light across each other. */
		void blade(Vec3 tip, double turn, float alpha) {
			int argb = RuneDisc.argb(0xFFFFFF, alpha);
			Vec3 foot = tip.subtract(camera), head = foot.add(0, 2.1, 0);
			out.submitCustomGeometry(pose, BLADE, (p, vc) -> {
				for (int i = 0; i < 2; i++) {
					Vec3 side = new Vec3(Math.cos(turn + i * Math.PI / 2), 0, Math.sin(turn + i * Math.PI / 2)).scale(0.26);
					sheet(p, vc, foot, head, side, argb);
					sheet(p, vc, foot, head, side.scale(-1), argb);
				}
			});
		}

		private static void sheet(PoseStack.Pose p, VertexConsumer vc, Vec3 foot, Vec3 head, Vec3 side, int argb) {
			vertex(p, vc, head.subtract(side), 0, 0, argb);
			vertex(p, vc, foot.subtract(side), 0, 1, argb);
			vertex(p, vc, foot.add(side), 1, 1, argb);
			vertex(p, vc, head.add(side), 1, 0, argb);
		}

		private static void vertex(PoseStack.Pose pose, VertexConsumer vc, Vec3 p, float u, float v, int argb) {
			vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(argb).setUv(u, v)
					.setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
		}
	}

	static void register() {
		OldWorld.forget(LokiLight::forget);
		ClientPlayNetworking.registerGlobalReceiver(LokiFx.TYPE, (payload, context) -> {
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

	private static void show(ClientLevel level, LokiFx fx) {
		Entity entity = fx.entity() < 0 ? null : level.getEntity(fx.entity());
		switch (fx.kind()) {
			case BOLT -> bolt(level, entity, fx.from(), fx.to());
			case COMES -> waver(level, fx.from(), fx.size(), true);
			case LEAVES -> waver(level, fx.from(), fx.size(), false);
			case EXCHANGE -> {
				put(entity, fx.to());
				put(level.getEntity(fx.count()), fx.from());
				waver(level, fx.from(), fx.size(), true);
				waver(level, fx.to(), fx.size(), true);
			}
			case BURST -> burst(level, fx.from(), fx.size());
			case SIGN -> sign(level, fx.from(), fx.size());
			case BLADES -> blades(level, fx.from(), fx.size(), fx.count());
			case RETURN -> back(level, fx.from(), entity, fx.to());
			case BENT -> crown(level, entity, fx.size());
		}
	}

	/** There at once: the game would have it slide all the way, which tells everybody who is who. */
	private static void put(Entity entity, Vec3 at) {
		if (entity == null || entity.isLocalInstanceAuthoritative()) return;
		entity.getInterpolation().cancel();
		entity.setPos(at);
		entity.setOldPosAndRot();
	}

	/** Out of the hand, a thread of gold turning around the green. */
	private static void bolt(ClientLevel level, Entity caster, Vec3 eye, Vec3 to) {
		Vec3 from = caster instanceof Player player ? OwnWeapons.hand(player, ChannelFx.hand(player, 0.8)) : eye;
		BeamRenderer.add(from, to, GREEN, 0.15f, 6);
		BeamRenderer.glow(from, GREEN, 0.35f, 5);
		Vec3 way = to.subtract(from);
		double length = way.length();
		if (length < 0.2) return;
		Vec3 ahead = way.scale(1 / length), side = ahead.cross(Math.abs(ahead.y) > 0.95 ? new Vec3(1, 0, 0) : UP).normalize(), up = side.cross(ahead);
		int steps = (int) Math.clamp(length * 2.2, 4, 48);
		Vec3 start = from;
		add(level, 8, (pen, age, left) -> {
			Vec3 last = null;
			for (int i = 1; i <= steps; i++) {
				double a = i * 0.95 + age * 0.5, r = (0.07 + 0.015 * age) * Math.min(1, i / 3.0);
				Vec3 p = start.add(way.scale(i / (double) steps)).add(side.scale(Math.cos(a) * r)).add(up.scale(Math.sin(a) * r));
				if (last != null) pen.beam(last, p, GOLD, 0.025f, left);
				last = p;
			}
			pen.edged(to.subtract(ahead.scale(0.05)), ahead.scale(-1), 0.2 + 0.09 * age, left);
		});
		sparks(level, to, 0.12, 10, 0.12);
		DynamicLights.flash(to, 11, 5);
	}

	/** Rings run over a body, as over water. Up when it comes, down when it goes. */
	private static void waver(ClientLevel level, Vec3 at, float tall, boolean comes) {
		float height = Math.max(0.6f, tall);
		add(level, 16, (pen, age, left) -> {
			float t = age / 16;
			for (int i = 0; i < 4; i++) {
				float own = t * 1.5f - i * 0.15f;
				if (own < 0 || own > 1) continue;
				double y = height * (comes ? own : 1 - own), size = 0.55 + 0.16 * Math.sin(own * Math.PI * 3) + 0.25 * own;
				pen.edged(at.add(0, y + 0.03, 0), UP, size, 0.9f * (1 - own));
			}
			for (int i = 0; i < 6; i++) {
				double a = i * Math.PI / 3 + age * 0.05, r = 0.42 + 0.04 * Math.sin(age + i);
				Vec3 foot = at.add(Math.cos(a) * r, 0, Math.sin(a) * r);
				pen.beam(foot, foot.add(0, height * (comes ? Math.min(1, t * 2.5) : left), 0), i % 2 == 0 ? GREEN : GOLD, 0.02f, 0.55f * left);
			}
			pen.glow(at.add(0, height / 2, 0), 0.9 * height / 2 + 0.3, GREEN, 0.35f * left);
		});
		sparks(level, at.add(0, height / 2, 0), 0.35, 14, 0.03);
		DynamicLights.flash(at.add(0, 1, 0), 9, 8);
	}

	private static void burst(ClientLevel level, Vec3 at, float reach) {
		add(level, 14, (pen, age, left) -> {
			double size = reach * (1 - left * left);
			pen.glow(at, reach * 0.75 * left + 0.2, PALE, left);
			pen.glow(at, reach * 0.6, GREEN, 0.7f * left);
			// What it lights on the ground, rather than a ball of light cut by it.
			RuneDisc.submit(pen.out, pen.pose, HALO, at.subtract(0, 0.84, 0).subtract(pen.camera), UP, reach * 1.2, 0, RuneDisc.argb(GREEN, 0.8f * left));
			pen.edged(at.subtract(0, 0.8, 0), UP, size, left);
			for (int i = 0; i < 3; i++) pen.edged(at, new Vec3(Math.cos(i * 1.05), 0.35, Math.sin(i * 1.05)).normalize(), size * 0.8, 0.7f * left);
			for (int i = 0; i < 12; i++) {
				double a = i * Math.PI / 6 + 0.2, lift = 0.25 * Math.sin(i * 2.4);
				Vec3 way = new Vec3(Math.cos(a), lift, Math.sin(a));
				pen.beam(at.add(way.scale(size * 0.5)), at.add(way.scale(size)), i % 3 == 0 ? GOLD : GREEN, 0.05f, left);
			}
		});
		sparks(level, at, 0.4, 40, 0.3);
		DynamicLights.flash(at, 12, 10);
	}

	/** Grows, then waits for the blades, brighter and brighter. */
	private static void sign(ClientLevel level, Vec3 at, float size) {
		int life = LokiPathRules.SIGN + LokiPathRules.FALL * (LokiPathRules.FALLS - 1) + 8;
		add(level, life, (pen, age, left) -> {
			float grown = Math.min(1, age / 6), warn = Math.min(1, age / LokiPathRules.SIGN), fade = Math.min(1, (life - age) / 8);
			double wide = size * (1 - (1 - grown) * (1 - grown));
			Vec3 on = at.add(0, 0.04, 0).subtract(pen.camera);
			RuneDisc.submit(pen.out, pen.pose, SIGN, on, UP, wide, age * 0.012, RuneDisc.argb(0xFFFFFF, (0.55f + 0.45f * warn) * fade));
			// What is left of the second before they fall.
			if (age < LokiPathRules.SIGN) pen.ring(at.add(0, 0.07, 0), UP, wide * (1.05 - 0.95 * warn), GOLD, 0.9f);
		});
		DynamicLights.flash(at.add(0, 1, 0), 9, life);
	}

	private static void blades(ClientLevel level, Vec3 at, float size, int count) {
		int coming = LokiPathRules.COMING, stay = 7;
		// The same places for everybody: they only depend on where it is.
		RandomSource random = RandomSource.create(Double.doubleToLongBits(at.x * 31 + at.z));
		for (int fall = 0; fall < LokiPathRules.FALLS; fall++) for (int i = 0; i < count; i++) {
			double a = random.nextDouble() * Math.PI * 2, r = size * 0.94 * Math.sqrt(random.nextDouble()), turn = random.nextDouble() * Math.PI;
			float lands = coming + fall * LokiPathRules.FALL + random.nextFloat() * 3;
			Vec3 foot = at.add(Math.cos(a) * r, 0, Math.sin(a) * r);
			add(level, (int) lands + stay, (pen, age, left) -> {
				float to = lands - age;
				if (to > coming) return;
				float in = Math.min(1, (coming - to) / 2), out = to >= 0 ? 1 : Math.max(0, 1 + to / stay);
				pen.blade(foot.add(0, Math.max(0, to) * 2.1 - (to < 0 ? 0.35 : 0), 0), turn, in * out);
				if (to < 0) pen.edged(foot.add(0, 0.09, 0), UP, 0.25 - to * 0.12, out);
			});
		}
		DynamicLights.flash(at.add(0, 1.5, 0), 10, coming + LokiPathRules.FALLS * LokiPathRules.FALL);
	}

	/** A dagger that is only light now, on its way to the hand. */
	private static void back(ClientLevel level, Vec3 from, Entity to, Vec3 otherwise) {
		int life = (int) Math.clamp(from.distanceTo(otherwise) * 0.5, 4, 12);
		add(level, life + 3, (pen, age, left) -> {
			Vec3 hand = to instanceof Player player ? OwnWeapons.hand(player, ChannelFx.hand(player, 0.6)) : otherwise;
			double t = Math.min(1, age / life), before = Math.max(0, t - 0.22);
			Vec3 now = from.lerp(hand, t * t), tail = from.lerp(hand, before * before);
			float alpha = age > life ? left * (life + 3) / 3 : 1;
			pen.beam(tail, now, GREEN, 0.07f, 0.9f * alpha);
			pen.glow(now, 0.3, GREEN, alpha);
			pen.glow(now, 0.14, GOLD, alpha);
		});
	}

	/** A ring of gold comes down on a head. */
	private static void crown(ClientLevel level, Entity entity, float tall) {
		if (entity == null) return;
		add(level, 26, (pen, age, left) -> {
			Vec3 at = entity.getPosition(pen.partial);
			float down = Math.min(1, age / 10);
			pen.ring(at.add(0, tall + 1.1 - 0.95 * down, 0), UP, 0.75 - 0.3 * down, GOLD, Math.min(1, left * 2));
			pen.ring(at.add(0, tall + 1.05 - 0.95 * down, 0), UP, 0.65 - 0.25 * down, GREEN, Math.min(1, left * 2));
			if (age > 9) pen.edged(at.add(0, 0.05, 0), UP, 0.4 + (age - 9) * 0.09, left);
		});
		waver(level, entity.position(), tall, false);
	}

	static void sparks(ClientLevel level, Vec3 at, double spread, int count, double speed) {
		RandomSource random = level.getRandom();
		for (int i = 0; i < count; i++) {
			level.addParticle(new DustParticleOptions(i % 4 == 0 ? GOLD : GREEN, 0.7f), at.x + random.nextGaussian() * spread, at.y + random.nextGaussian() * spread * 1.6, at.z + random.nextGaussian() * spread,
					random.nextGaussian() * speed, random.nextGaussian() * speed, random.nextGaussian() * speed);
		}
	}
}
