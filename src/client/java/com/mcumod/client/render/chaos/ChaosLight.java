package com.mcumod.client.render.chaos;

import com.mcumod.McuMod;
import com.mcumod.client.OldWorld;
import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.client.render.RuneDisc;
import com.mcumod.phases.chaos.ChaosFx;
import com.mcumod.phases.chaos.ChaosPath;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The light of her chaos: threads of red that never hold still. Everybody around is told of the same thing at the same place. */
public final class ChaosLight {

	private static final int RED = ChaosPath.SCARLET_RED, PALE = ChaosPath.PALE, DEEP = ChaosPath.DEEP;
	private static final RenderType RING = RenderTypes.eyes(McuMod.id("textures/entity/shock_ring.png"));
	private static final RenderType HALO = RenderTypes.eyes(McuMod.id("textures/entity/glow.png"));
	private static final Vec3 UP = new Vec3(0, 1, 0);

	/** Something drawn for some ticks. */
	private record Light(long start, int life, Drawing drawing) {
	}

	private interface Drawing {
		/** @param age in ticks; @param left from 1 down to 0 */
		void draw(Pen pen, float age, float left);
	}

	private static final List<Light> LIGHTS = new ArrayList<>();

	private ChaosLight() {
	}

	/** Another world: nothing of this one shines there. */
	private static void forget() {
		LIGHTS.clear();
	}

	/** What draws with light; that of a star too. */
	public record Pen(SubmitNodeCollector out, PoseStack pose, Vec3 camera, float partial, double now) {

		public void ring(Vec3 at, Vec3 normal, double size, int rgb, float alpha) {
			RuneDisc.submit(out, pose, RING, at.subtract(camera), normal, size, 0, RuneDisc.argb(rgb, alpha));
		}

		public void glow(Vec3 at, double size, int rgb, float alpha) {
			Vec3 seen = at.subtract(camera);
			if (seen.lengthSqr() > 0.01) RuneDisc.submit(out, pose, HALO, seen, seen.scale(-1).normalize(), size, 0, RuneDisc.argb(rgb, alpha));
		}

		public void floor(Vec3 at, double size, int rgb, float alpha) {
			RuneDisc.submit(out, pose, HALO, at.add(0, 0.05, 0).subtract(camera), UP, size, 0, RuneDisc.argb(rgb, alpha));
		}

		public void beam(Vec3 from, Vec3 to, int rgb, float width, float alpha) {
			BeamRenderer.beam(pose, out, from.subtract(camera), to.subtract(camera), rgb, width, Math.clamp(alpha, 0f, 1f));
		}

		/** A thread that wavers between two points. @param seed for it not to waver as its neighbour */
		void thread(Vec3 from, Vec3 to, double wave, double seed, int rgb, float width, float alpha) {
			Vec3 way = to.subtract(from);
			double length = way.length();
			if (length < 0.05) return;
			Vec3 ahead = way.scale(1 / length), side = ahead.cross(Math.abs(ahead.y) > 0.95 ? new Vec3(1, 0, 0) : UP).normalize(), up = side.cross(ahead);
			int steps = (int) Math.clamp(length * 2, 5, 24);
			Vec3 last = from;
			for (int i = 1; i <= steps; i++) {
				double t = i / (double) steps, r = wave * Math.sin(Math.PI * t);
				Vec3 p = from.add(way.scale(t)).add(side.scale(r * Math.sin(t * 7 + now * 0.45 + seed))).add(up.scale(r * Math.cos(t * 5 - now * 0.37 + seed * 1.7)));
				beam(last, p, rgb, width, alpha);
				last = p;
			}
		}

		/** Threads that turn around something, at every height. */
		void cocoon(Vec3 foot, double tall, double wide, int count, float alpha) {
			for (int i = 0; i < count; i++) {
				double turn = now * 0.16 * (i % 2 == 0 ? 1 : -1) + i * 2.1, tilt = 0.45 * Math.sin(i * 1.9 + now * 0.05);
				Vec3 middle = foot.add(0, tall * (i + 0.5) / count, 0), last = null;
				for (int k = 0; k <= 9; k++) {
					double a = turn + k * 0.5, r = wide * (0.85 + 0.15 * Math.sin(now * 0.3 + k + i));
					Vec3 p = middle.add(Math.cos(a) * r, Math.sin(a) * tilt * wide, Math.sin(a) * r);
					if (last != null) beam(last, p, i % 3 == 0 ? PALE : RED, 0.035f * (1 - k / 14f), alpha);
					last = p;
				}
			}
		}
	}

	static void register() {
		OldWorld.forget(ChaosLight::forget);
		ClientPlayNetworking.registerGlobalReceiver(ChaosFx.TYPE, (payload, context) -> {
			ClientLevel level = context.client().level;
			if (level != null) show(level, payload);
		});
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level == null) return;
			float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
			double now = mc.level.getGameTime() + partial;
			LIGHTS.removeIf(l -> now >= l.start + l.life || now < l.start - 2);
			Pen pen = new Pen(context.submitNodeCollector(), context.poseStack(), context.levelState().cameraRenderState.pos, partial, now);
			for (Light l : LIGHTS) {
				float age = (float) Math.max(0, now - l.start);
				l.drawing.draw(pen, age, 1 - age / l.life);
			}
			for (Player player : mc.level.players()) {
				boolean own = own(player);
				if (ChaosClient.glides(player)) glide(pen, player, own);
				if (ChaosClient.shields(player)) shield(pen, player, own);
			}
		});
	}

	private static void add(ClientLevel level, int life, Drawing drawing) {
		LIGHTS.add(new Light(level.getGameTime(), life, drawing));
	}

	private static void show(ClientLevel level, ChaosFx fx) {
		Entity entity = fx.entity() < 0 ? null : level.getEntity(fx.entity()), other = fx.other() < 0 ? null : level.getEntity(fx.other());
		switch (fx.kind()) {
			case BOLT -> bolt(level, entity, fx.from(), fx.to());
			case HOLD -> hold(level, entity, other);
			case IMPACT -> burst(level, fx.from(), fx.size(), 9);
			case WARD -> ward(level, fx.from(), fx.to(), fx.size());
			case DREAD -> dread(level, entity, other);
			case STORM -> storm(level, entity, fx.from(), fx.size());
			case AEGIS -> aegis(level, fx.from(), fx.size());
			case ESCAPE -> escape(level, fx.from(), fx.size());
			case POURS -> pours(level, entity, fx.size());
			case AWAKENS -> {
				escape(level, fx.from(), fx.size());
				aegis(level, fx.from(), fx.size() * 0.8f);
			}
		}
	}

	/** The one who looks, out of their own eyes. */
	public static boolean own(Entity one) {
		Minecraft mc = Minecraft.getInstance();
		return one == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON;
	}

	/** In front of one shoulder or the other, as the arms are when they cast. */
	public static Vec3 hand(Entity caster, float partial, boolean left) {
		Vec3 look = caster.getViewVector(partial), right = new Vec3(-look.z, 0, look.x);
		right = right.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : right.normalize();
		return caster.getEyePosition(partial).add(look.scale(0.75)).add(right.scale(left ? -0.38 : 0.38)).add(0, -0.34, 0);
	}

	private static void bolt(ClientLevel level, Entity caster, Vec3 eye, Vec3 to) {
		Vec3 from = caster == null ? eye : hand(caster, 1, false);
		add(level, 9, (pen, age, left) -> {
			double ahead = Math.min(1, age / 3), behind = Math.max(0, ahead - 0.45);
			Vec3 head = from.lerp(to, ahead), tail = from.lerp(to, behind);
			if (age < 5) {
				pen.glow(head, 0.55, RED, 1);
				pen.glow(head, 0.26, PALE, 1);
				for (int i = 0; i < 4; i++) pen.thread(tail, head, 0.3, i * 1.6, i == 0 ? PALE : RED, 0.05f, 0.9f);
			}
			pen.glow(from, (caster != null && own(caster) ? 0.15 : 0.5) * left, RED, left);
		});
		burst(level, to, 1, 9);
	}

	private static void burst(ClientLevel level, Vec3 at, float size, int life) {
		add(level, life, (pen, age, left) -> {
			double grown = size * (1 - left * left);
			pen.glow(at, size * 1.1 * left + 0.1, RED, left);
			pen.glow(at, size * 0.5 * left, PALE, left);
			for (int i = 0; i < 7; i++) {
				double a = i * 0.9, lift = Math.sin(i * 2.3);
				Vec3 way = new Vec3(Math.cos(a), lift, Math.sin(a)).normalize();
				pen.thread(at.add(way.scale(grown * 0.3)), at.add(way.scale(grown * 1.2)), 0.15 * size, i, i % 3 == 0 ? PALE : RED, 0.045f, left);
			}
		});
		sparks(level, at, 0.12 * size, 12, 0.12);
		DynamicLights.flash(at, 11, 5);
	}

	/** Said again every few ticks: each lasts until the next. */
	private static void hold(ClientLevel level, Entity caster, Entity held) {
		if (caster == null || held == null) return;
		add(level, ChaosFx.AGAIN + 1, (pen, age, left) -> {
			Vec3 foot = held.getPosition(pen.partial), middle = foot.add(0, held.getBbHeight() / 2, 0);
			double wide = held.getBbWidth() * 0.5 + 0.35;
			pen.cocoon(foot, Math.max(0.4, held.getBbHeight()), wide, held.getBbHeight() < 1 ? 3 : 6, 0.85f);
			pen.glow(middle, held.getBbHeight() * 0.7 + 0.3, DEEP, 0.55f);
			for (boolean side : new boolean[]{true, false}) {
				Vec3 hand = hand(caster, pen.partial, side);
				pen.glow(hand, own(caster) ? 0.1 : 0.3, RED, own(caster) ? 0.5f : 0.9f); // right before one's own eyes it would hide everything
				pen.thread(hand, middle, 0.35, side ? 0 : 3, RED, 0.03f, 0.55f);
				pen.thread(hand, middle, 0.22, side ? 1.5 : 4.5, PALE, 0.018f, 0.45f);
			}
		});
		sparks(level, held.getBoundingBox().getCenter(), 0.35, 2, 0.02);
	}

	/** A bubble around her. From inside one only sees the threads that run over it. */
	private static void shield(Pen pen, Player player, boolean own) {
		Vec3 foot = player.getPosition(pen.partial), middle = foot.add(0, player.getBbHeight() * 0.52, 0);
		double tall = player.getBbHeight() * 0.72, wide = tall * 0.92;
		float alpha = own ? 0.3f : 0.75f;
		for (int i = 0; i < 7; i++) {
			// Circles through the poles, which turn, each with a wave of its own.
			double turn = i * Math.PI / 7 + pen.now * 0.03;
			Vec3 last = null;
			for (int k = 0; k <= 20; k++) {
				double a = k * Math.PI / 10, r = 1 + 0.035 * Math.sin(a * 5 + pen.now * 0.4 + i);
				Vec3 p = middle.add(Math.cos(turn) * Math.cos(a) * wide * r, Math.sin(a) * tall * r, Math.sin(turn) * Math.cos(a) * wide * r);
				if (last != null) pen.beam(last, p, i % 3 == 0 ? PALE : RED, own ? 0.012f : 0.028f, alpha * (0.55f + 0.45f * Mth.sin((float) (a * 2 + pen.now * 0.3 + i * 2))));
				last = p;
			}
		}
		for (int i = -1; i <= 1; i++) pen.ring(middle.add(0, i * tall * 0.5, 0), UP, wide * Math.sqrt(1 - 0.25 * i * i) * 1.08, RED, alpha * 0.6f);
		pen.floor(foot, 1.7, RED, 0.5f);
		if (!own) pen.glow(middle, tall * 1.25, DEEP, 0.55f);
	}

	private static void ward(ClientLevel level, Vec3 middle, Vec3 at, float size) {
		Vec3 out = at.distanceToSqr(middle) < 0.01 ? UP : at.subtract(middle).normalize();
		add(level, 9, (pen, age, left) -> {
			for (int i = 0; i < 3; i++) pen.ring(at, out, size * (0.25 + 0.11 * age) * (1 - i * 0.28), i == 1 ? PALE : RED, left);
			pen.glow(at, 0.7 * size * left, RED, left);
		});
		sparks(level, at, 0.15, 6, 0.06);
		DynamicLights.flash(at, 9, 4);
	}

	/** Out of her hands, into the eyes. */
	private static void dread(ClientLevel level, Entity caster, Entity victim) {
		if (caster == null || victim == null) return;
		ChaosClient.seen(victim);
		add(level, 30, (pen, age, left) -> {
			Vec3 eyes = victim.getEyePosition(pen.partial);
			float in = Math.min(1, age / 7);
			if (age < 16) for (int i = 0; i < 4; i++) {
				Vec3 hand = hand(caster, pen.partial, i % 2 == 0);
				pen.thread(hand, hand.lerp(eyes, in), 0.5, i * 1.7, i == 3 ? PALE : RED, 0.04f, Math.min(1, (16 - age) / 8));
			}
			if (age < 6 || own(victim)) return;
			for (int i = 0; i < 3; i++) pen.ring(eyes.add(0, 0.05, 0), new Vec3(Math.cos(i * 1.05 + age * 0.1), 0.7, Math.sin(i * 1.05 + age * 0.1)).normalize(), victim.getBbWidth() * (0.75 + 0.1 * i), i == 0 ? PALE : RED, left);
			pen.glow(eyes, 0.8, RED, left);
		});
	}

	private static void storm(ClientLevel level, Entity caster, Vec3 at, float reach) {
		add(level, 24, (pen, age, left) -> {
			Vec3 foot = caster == null ? at : caster.getPosition(pen.partial);
			double size = reach * (1 - left * left);
			pen.floor(foot, reach * 1.2, RED, 0.8f * left);
			for (int i = 0; i < 3; i++) pen.ring(foot.add(0, 0.1 + i * 0.7, 0), UP, size * (1 - 0.16 * i), i == 1 ? PALE : RED, left);
			for (int i = 0; i < 14; i++) {
				double a = i * Math.PI / 7 + age * 0.09, b = a + 0.7;
				Vec3 low = foot.add(Math.cos(a) * size, 0.1, Math.sin(a) * size), high = foot.add(Math.cos(b) * size * 0.75, 2.6 + Math.sin(i * 2.1), Math.sin(b) * size * 0.75);
				pen.thread(low, high, 0.6, i, i % 4 == 0 ? PALE : RED, 0.07f, left);
			}
			pen.glow(foot.add(0, 1.2, 0), 2.4 * left, RED, left);
		});
		sparks(level, at.add(0, 1, 0), reach * 0.3, 70, 0.1);
		DynamicLights.flash(at.add(0, 1.5, 0), 14, 16);
	}

	private static void aegis(ClientLevel level, Vec3 at, float reach) {
		add(level, 26, (pen, age, left) -> {
			double size = reach * (1 - left * left);
			pen.floor(at, reach, PALE, 0.35f * left);
			pen.ring(at.add(0, 0.08, 0), UP, size, RED, left);
			pen.ring(at.add(0, 0.1, 0), UP, size * 0.93, PALE, left);
			// A dome that opens over them.
			for (int i = 0; i < 10; i++) {
				double a = i * Math.PI / 5 + 0.2;
				Vec3 last = null;
				for (int k = 0; k <= 7; k++) {
					double b = k * Math.PI / 14;
					Vec3 p = at.add(Math.cos(a) * Math.cos(b) * size, Math.sin(b) * size * 0.6, Math.sin(a) * Math.cos(b) * size);
					if (last != null) pen.beam(last, p, i % 2 == 0 ? RED : PALE, 0.05f, 0.8f * left);
					last = p;
				}
			}
		});
		DynamicLights.flash(at.add(0, 1.5, 0), 13, 14);
	}

	private static void escape(ClientLevel level, Vec3 at, float reach) {
		Vec3 middle = at.add(0, 1, 0);
		burst(level, middle, reach * 0.55f, 16);
		add(level, 18, (pen, age, left) -> {
			double size = reach * (1 - left * left);
			for (int i = 0; i < 5; i++) pen.ring(middle, new Vec3(Math.cos(i * 1.25), 0.5, Math.sin(i * 1.25)).normalize(), size, i % 2 == 0 ? RED : PALE, 0.9f * left);
			pen.ring(at.add(0, 0.08, 0), UP, size * 1.1, RED, left);
			pen.floor(at, reach * 1.2, RED, left);
		});
		sparks(level, middle, 0.5, 60, 0.35);
		DynamicLights.flash(middle, 15, 14);
	}

	/** The sceptre lets go of what it holds. @param much from 0 to 1 */
	private static void pours(ClientLevel level, Entity player, float much) {
		if (player == null) return;
		add(level, ChaosFx.AGAIN + 2, (pen, age, left) -> {
			Vec3 foot = player.getPosition(pen.partial), chest = foot.add(0, player.getBbHeight() * 0.65, 0), tip = hand(player, pen.partial, false).add(0, 0.45, 0);
			pen.glow(tip, 0.45 + 0.5 * much, 0x59B8FF, 0.9f);
			for (int i = 0; i < 2 + (int) (much * 5); i++) pen.thread(tip, chest, 0.35 + 0.5 * much, i * 1.3, i % 2 == 0 ? 0x59B8FF : RED, 0.03f, 0.8f);
			pen.cocoon(foot, player.getBbHeight(), 0.6 + 0.5 * much, 1 + (int) (much * 6), 0.35f + 0.5f * much);
			pen.floor(foot, 1 + 2.2 * much, RED, 0.3f + 0.5f * much);
		});
		sparks(level, player.getBoundingBox().getCenter(), 0.5, 2 + (int) (much * 6), 0.05);
		DynamicLights.flash(player.getEyePosition(), 6 + (int) (much * 8), ChaosFx.AGAIN + 1);
	}

	/** What carries her comes out of her hands, downwards. */
	private static void glide(Pen pen, Player player, boolean own) {
		Vec3 foot = player.getPosition(pen.partial);
		float yaw = own ? player.getViewYRot(pen.partial) : Mth.rotLerp(pen.partial, player.yBodyRotO, player.yBodyRot);
		Vec3 right = Vec3.directionFromRotation(0, yaw + 90), ahead = Vec3.directionFromRotation(0, yaw);
		for (int side = -1; side <= 1; side += 2) {
			Vec3 hand = foot.add(right.scale(0.62 * side)).add(ahead.scale(own ? 0.35 : 0.1)).add(0, player.getBbHeight() * 0.44, 0);
			pen.glow(hand, own ? 0.14 : 0.34, RED, 0.95f);
			pen.glow(hand, own ? 0.06 : 0.15, PALE, 0.95f);
			for (int i = 0; i < 3; i++) pen.thread(hand, hand.add(right.scale(0.35 * side)).add(ahead.scale(-0.5 - 0.2 * i)).add(0, -1.1 - 0.25 * i, 0), 0.25, i * 2 + side, i == 0 ? PALE : RED, 0.035f, 0.7f);
		}
		pen.glow(foot.add(0, 0.1, 0), 0.7, DEEP, 0.7f);
	}

	static void sparks(ClientLevel level, Vec3 at, double spread, int count, double speed) {
		RandomSource random = level.getRandom();
		for (int i = 0; i < count; i++) {
			level.addParticle(new DustParticleOptions(i % 4 == 0 ? PALE : RED, 0.7f), at.x + random.nextGaussian() * spread, at.y + random.nextGaussian() * spread, at.z + random.nextGaussian() * spread,
					random.nextGaussian() * speed, random.nextGaussian() * speed, random.nextGaussian() * speed);
		}
	}
}
