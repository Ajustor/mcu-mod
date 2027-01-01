package com.mcumod.client.render.cosmic;

import com.mcumod.client.OldWorld;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.client.render.chaos.ChaosLight;
import com.mcumod.client.render.chaos.ChaosLight.Pen;
import com.mcumod.phases.cosmic.CosmicFx;
import com.mcumod.phases.cosmic.CosmicPath;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Starlight: it goes straight, in rays, where chaos wavers. */
final class CosmicLight {

	private static final int AMBER = CosmicPath.AMBER, PALE = CosmicPath.PALE, VIOLET = CosmicPath.VIOLET;
	private static final Vec3 UP = new Vec3(0, 1, 0);
	private static final double GOLDEN = Math.PI * (3 - Math.sqrt(5));

	private record Light(long start, int life, Drawing drawing) {
	}

	private interface Drawing {
		/** @param age in ticks; @param left from 1 down to 0 */
		void draw(Pen pen, float age, float left);
	}

	private static final List<Light> LIGHTS = new ArrayList<>();

	private CosmicLight() {
	}

	static void register() {
		OldWorld.forget(LIGHTS::clear);
		ClientPlayNetworking.registerGlobalReceiver(CosmicFx.TYPE, (payload, context) -> {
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
				if (!player.isAlive() || player.isSpectator()) continue;
				boolean own = ChaosLight.own(player);
				if (CosmicPath.burns(player)) burns(pen, player, own);
				if (CosmicPath.absorbs(player)) absorbs(pen, player, own);
			}
		});
	}

	private static void add(ClientLevel level, int life, Drawing drawing) {
		LIGHTS.add(new Light(level.getGameTime(), life, drawing));
	}

	private static void show(ClientLevel level, CosmicFx fx) {
		Entity entity = fx.entity() < 0 ? null : level.getEntity(fx.entity());
		switch (fx.kind()) {
			case BLAST -> blast(level, entity, fx.from(), fx.to(), fx.size());
			case DRAW -> draw(level, entity, fx.from(), fx.to());
			case TAKEN -> taken(level, fx.from(), fx.to(), fx.size());
			case NOVA -> burst(level, fx.from(), fx.size(), 18);
			case DAWN -> dawn(level, fx.from(), fx.size());
			case KINDLED -> kindled(level, entity, fx.from(), fx.size());
			case PULSE -> pulse(level, fx.from(), fx.size());
			case BURST -> {
				burst(level, fx.from(), fx.size(), 30);
				dawn(level, fx.from(), fx.size() * 0.8f);
			}
			case JUMP -> jump(level, fx.from(), fx.to(), fx.size());
		}
	}

	/** One of {@code count} ways out, spread evenly all around. */
	private static Vec3 way(int i, int count) {
		double y = 1 - 2 * (i + 0.5) / count, r = Math.sqrt(1 - y * y), a = i * GOLDEN;
		return new Vec3(Math.cos(a) * r, y, Math.sin(a) * r);
	}

	private static void blast(ClientLevel level, Entity caster, Vec3 eye, Vec3 to, float size) {
		Vec3 from = caster == null ? eye : ChaosLight.hand(caster, 1, false);
		boolean own = caster != null && ChaosLight.own(caster);
		add(level, 7, (pen, age, left) -> {
			pen.beam(from, to, VIOLET, 0.17f * size * left, 0.45f * left);
			pen.beam(from, to, AMBER, 0.1f * size * left, 0.9f * left);
			pen.beam(from, to, PALE, 0.045f * size, left);
			pen.glow(from, (own ? 0.16 : 0.6) * size * left, AMBER, left);
			pen.glow(to, 0.9 * size * left, AMBER, left);
			pen.glow(to, 0.4 * size * left, PALE, left);
			for (int i = 0; i < 9; i++) pen.beam(to, to.add(way(i, 9).scale(0.9 * size * (1 - left * left))), i % 2 == 0 ? PALE : AMBER, 0.03f, left);
		});
		sparks(level, to, 0.12, 8, 0.1);
		DynamicLights.flash(to, 11, 4);
	}

	private static void draw(ClientLevel level, Entity into, Vec3 from, Vec3 to) {
		add(level, 11, (pen, age, left) -> {
			Vec3 end = into == null ? to : ChaosLight.hand(into, pen.partial(), false);
			for (int i = 0; i < 6; i++) {
				double t = Math.clamp(age / 8 - i * 0.07, 0, 1), behind = Math.max(0, t - 0.16);
				Vec3 off = way(i, 6).scale(0.5 * Math.sin(Math.PI * t)), before = way(i, 6).scale(0.5 * Math.sin(Math.PI * behind));
				if (t < 1) pen.beam(from.lerp(end, behind).add(before), from.lerp(end, t).add(off), i % 3 == 0 ? VIOLET : AMBER, 0.04f, 0.9f);
			}
			pen.glow(from, 0.7 * left, AMBER, 0.6f * left);
		});
		sparks(level, from, 0.3, 4, 0.02);
	}

	private static void taken(ClientLevel level, Vec3 middle, Vec3 at, float size) {
		Vec3 out = at.distanceToSqr(middle) < 0.01 ? UP : at.subtract(middle).normalize();
		add(level, 9, (pen, age, left) -> {
			for (int i = 0; i < 3; i++) pen.ring(at, out, size * (0.2 + 0.28 * i) * left, i == 1 ? PALE : i == 0 ? AMBER : VIOLET, left);
			for (int i = 0; i < 8; i++) pen.beam(at.lerp(at.add(way(i, 8).scale(size)), left), at, AMBER, 0.03f, left);
		});
		DynamicLights.flash(at, 10, 4);
	}

	private static void burst(ClientLevel level, Vec3 at, float reach, int life) {
		add(level, life, (pen, age, left) -> {
			double size = reach * (1 - left * left);
			pen.glow(at, reach * 0.9 * left, VIOLET, left);
			pen.glow(at, reach * 0.55 * left, AMBER, left);
			pen.glow(at, reach * 0.3 * left, PALE, left);
			for (int i = 0; i < 40; i++) {
				Vec3 way = way(i, 40);
				pen.beam(at.add(way.scale(size * 0.45)), at.add(way.scale(size)), i % 4 == 0 ? VIOLET : i % 3 == 0 ? PALE : AMBER, 0.09f * left, left);
			}
			pen.ring(at, UP, size, AMBER, left);
			pen.ring(at, UP, size * 0.9, PALE, left);
		});
		sparks(level, at, reach * 0.2, 60, 0.3);
		DynamicLights.flash(at, 15, life);
	}

	/** Light that rises from the ground around, as in the morning. */
	private static void dawn(ClientLevel level, Vec3 at, float reach) {
		add(level, 28, (pen, age, left) -> {
			double size = reach * (1 - left * left);
			pen.floor(at.add(0, -0.9, 0), reach, AMBER, 0.45f * left);
			pen.ring(at.add(0, -0.82, 0), UP, size, AMBER, left);
			pen.ring(at.add(0, -0.8, 0), UP, size * 0.94, PALE, left);
			for (int i = 0; i < 18; i++) {
				double a = i * Math.PI / 9;
				Vec3 foot = at.add(Math.cos(a) * size, -0.85, Math.sin(a) * size);
				pen.beam(foot, foot.add(0, (i % 2 == 0 ? 3.2 : 1.9) * left, 0), i % 3 == 0 ? PALE : AMBER, 0.07f, 0.8f * left);
			}
		});
		DynamicLights.flash(at.add(0, 0.6, 0), 14, 16);
	}

	private static void kindled(ClientLevel level, Entity who, Vec3 at, float reach) {
		burst(level, at, who != null && ChaosLight.own(who) ? reach * 0.6f : reach, 14);
	}

	/** @param much from 0 to 1 */
	private static void pulse(ClientLevel level, Vec3 at, float much) {
		add(level, 21, (pen, age, left) -> {
			double size = (1.2 + 3.3 * much) * (1 - left);
			for (int i = 0; i < 3; i++) pen.ring(at, way(i * 5 + 1, 16), size, i == 1 ? PALE : AMBER, left * (0.4f + 0.6f * much));
			pen.glow(at, 0.9 + 2.2 * much * (0.7 + 0.3 * Math.sin(age * (0.6 + much))), AMBER, 0.5f + 0.5f * much);
			pen.glow(at, 0.5 + much, PALE, 0.9f);
			for (int i = 0; i < (int) (4 + 14 * much); i++) {
				Vec3 way = way(i, 18);
				pen.beam(at, at.add(way.scale((0.8 + 2 * much) * (0.6 + 0.4 * Math.sin(age * 0.9 + i * 2)))), i % 3 == 0 ? VIOLET : AMBER, 0.035f, 0.8f * left);
			}
		});
		sparks(level, at, 0.4, (int) (4 + 20 * much), 0.08);
		DynamicLights.flash(at, 8 + (int) (7 * much), 20);
	}

	private static void jump(ClientLevel level, Vec3 from, Vec3 to, float size) {
		Vec3 way = to.subtract(from);
		if (way.lengthSqr() < 0.01) return;
		Vec3 ahead = way.normalize();
		add(level, 14, (pen, age, left) -> {
			double head = Math.min(1, age / 5);
			for (int i = 0; i < 9; i++) {
				Vec3 off = way(i, 9).scale(0.5 * size);
				pen.beam(from.add(off).add(way.scale(head * 0.25 * (1 - left))), from.add(off.scale(0.4)).add(way.scale(head)), i % 3 == 0 ? VIOLET : i % 3 == 1 ? PALE : AMBER, 0.06f * size, left);
			}
			for (int i = 1; i <= 3; i++) pen.ring(from.add(way.scale(0.22 * i * head)), ahead, size * (0.6 + age * 0.12 * i), i == 2 ? PALE : AMBER, left);
		});
		DynamicLights.flash(from, 13, 8);
	}

	/** The star is out: a crown of rays around the head and shoulders, and light on the ground. */
	private static void burns(Pen pen, Player player, boolean own) {
		Vec3 foot = player.getPosition(pen.partial()), chest = foot.add(0, player.getBbHeight() * 0.66, 0);
		pen.floor(foot, 2.6, AMBER, 0.55f);
		if (own) return;
		float beat = 0.85f + 0.15f * (float) Math.sin(pen.now() * 0.3);
		pen.glow(chest, 1.9 * beat, VIOLET, 0.5f);
		pen.glow(chest, 1.25 * beat, AMBER, 0.7f);
		for (int i = 0; i < 22; i++) {
			Vec3 way = way(i, 22);
			double longer = 0.75 + 0.35 * Math.sin(pen.now() * 0.24 + i * 2.4);
			pen.beam(chest.add(way.scale(0.55)), chest.add(way.scale(0.55 + longer)), i % 4 == 0 ? PALE : AMBER, 0.035f, 0.75f);
		}
	}

	/** Light comes in from all sides, to the hands. */
	private static void absorbs(Pen pen, Player player, boolean own) {
		for (boolean side : new boolean[]{true, false}) {
			Vec3 hand = ChaosLight.hand(player, pen.partial(), side);
			pen.glow(hand, own ? 0.12 : 0.42, AMBER, own ? 0.5f : 0.9f);
			for (int i = 0; i < 10; i++) {
				double t = (pen.now() * 0.07 + i * 0.37) % 1, far = (own ? 0.9 : 1.5) * (1 - t);
				Vec3 way = way(i, 10);
				pen.beam(hand.add(way.scale(far + 0.16)), hand.add(way.scale(far)), i % 3 == 0 ? VIOLET : AMBER, own ? 0.012f : 0.028f, (float) (0.9 * t));
			}
		}
	}

	private static void sparks(ClientLevel level, Vec3 at, double spread, int count, double speed) {
		RandomSource random = level.getRandom();
		for (int i = 0; i < count; i++) {
			level.addParticle(new DustParticleOptions(i % 4 == 0 ? PALE : AMBER, 0.7f), at.x + random.nextGaussian() * spread, at.y + random.nextGaussian() * spread, at.z + random.nextGaussian() * spread,
					random.nextGaussian() * speed, random.nextGaussian() * speed, random.nextGaussian() * speed);
		}
	}
}
