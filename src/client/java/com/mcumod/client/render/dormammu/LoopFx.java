package com.mcumod.client.render.dormammu;

import com.mcumod.McuMod;
import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.client.render.GeometryUtil;
import com.mcumod.client.render.RuneDisc;
import com.mcumod.client.render.portal.LivePortals;
import com.mcumod.phases.dormammu.DormammuModule;
import com.mcumod.phases.dormammu.LoopRules;
import com.mcumod.phases.dormammu.LoopRules.Beat;
import com.mcumod.phases.dormammu.LoopRules.Phase;
import com.mcumod.phases.dormammu.LoopView;
import com.mcumod.phases.dormammu.ShortLoop;
import com.mcumod.phases.dormammu.dark.DarkDimension;
import com.mcumod.phases.dormammu.dark.DarkPlan;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The loop as one sees it: where each blow falls before it does, the knots, the circle, the way out. All of it follows from {@link LoopRules}. */
final class LoopFx {

	/** Who looks at the islet from the north. Whatever is set here is drawn first, at {@link DarkPlan#FACE_Z}; nothing by default. */
	interface Presence {
		/** @param blow the one that is coming or falls, null between two of them */
		void submit(LoopView view, double clock, Beat blow, Vec3 middle, PoseStack pose, SubmitNodeCollector out);
	}

	static Presence presence = (view, clock, blow, middle, pose, out) -> { };

	private static final RenderType EMBER = RenderTypes.entityCutout(McuMod.id("textures/block/dark_ember.png"));
	private static final Vec3 UP = new Vec3(0, 1, 0);
	private static long seed;
	private static List<Beat> script = List.of();
	private static double heard = -1;

	private LoopFx() {
	}

	static void register() {
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level == null || LivePortals.isDrawing()) return;
			double now = mc.level.getGameTime() + (double) mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
			Vec3 camera = context.levelState().cameraRenderState.pos;
			PoseStack pose = context.poseStack();
			SubmitNodeCollector out = context.submitNodeCollector();
			for (Player player : mc.level.players()) lent(player, now, camera, pose, out);
			if (!DarkDimension.isDark(mc.level)) return;
			Paint.rift(out, pose, new Vec3(0.5, DarkPlan.FLOOR, DarkPlan.EXIT_Z + 0.5).subtract(camera), 0, 1, now % 100000, Paint.AMBER);
			LoopView view = mc.level.getAttached(DormammuModule.LOOP_VIEW);
			if (view != null) loop(view, now, camera, pose, out);
		});
		ClientTickEvents.END_LEVEL_TICK.register(LoopFx::tick);
	}

	private static List<Beat> script(LoopView view) {
		if (seed != view.seed() || script.isEmpty()) {
			seed = view.seed();
			script = LoopRules.script(seed);
		}
		return script;
	}

	private static Beat blow(LoopView view, double clock) {
		return view.phase() != Phase.LOOP ? null : script(view).stream().filter(beat -> beat.isSeen(clock)).findFirst().orElse(null);
	}

	// ------------------------------------------------------------------------------------------------ on the islet

	private static void loop(LoopView view, double now, Vec3 camera, PoseStack pose, SubmitNodeCollector out) {
		double clock = view.clock(now);
		Vec3 middle = new Vec3(0.5, DarkPlan.FLOOR + 0.05, 0.5).subtract(camera);
		Beat blow = blow(view, clock);
		presence.submit(view, clock, blow, new Vec3(0.5, DarkPlan.FACE_Y, DarkPlan.FACE_Z).subtract(camera), pose, out);
		switch (view.phase()) {
			case LOOP -> {
				if (blow != null) blow(blow, clock, middle, pose, out);
				for (int i = 0; i < LoopRules.NODES; i++) if (LoopRules.isShown(i, clock) && !view.isTouched(i)) knot(view, i, clock, middle, pose, out);
				float closing = LoopRules.closing(clock);
				if (closing > 0) {
					double radius = Mth.lerp(closing * closing, 34, 1.5);
					Paint.wall(out, pose, Paint.DARK, middle.add(0, -8, 0), radius, 0, Math.PI * 2, 46, 0xFF06040C, 0xFF06040C);
					Paint.wall(out, pose, Paint.PLAIN, middle.add(0, -0.03, 0), radius - 0.05, 0, Math.PI * 2, 0.7, RuneDisc.argb(Paint.RED, 0.9f), RuneDisc.argb(Paint.RED, 0));
				}
			}
			case REWIND -> {
				// The hand of a clock, going the wrong way.
				float t = (float) Mth.clamp(clock / Phase.REWIND.lasts(), 0, 1), alpha = Mth.sin(t * Mth.PI);
				for (int i = 0; i < 3; i++) RuneDisc.submit(out, pose, Paint.DIAL, middle.add(0, 0.02 + i * 1.6 * t, 0), UP, 17 - i * 4.5, -clock * (0.05 + 0.04 * i), RuneDisc.argb(Paint.GREEN, alpha * (0.9f - 0.2f * i)));
				double hand = -clock * 0.28;
				Paint.sector(out, pose, Paint.PLAIN, middle, 0, 16, hand, hand + 0.5, RuneDisc.argb(Paint.GREEN, alpha * 0.4f));
			}
			case BARGAIN -> {
				RuneDisc.submit(out, pose, Paint.DIAL, middle, UP, LoopRules.CIRCLE + 0.2, clock * 0.01, RuneDisc.argb(Paint.GREEN, 0.95f));
				Paint.wall(out, pose, Paint.PLAIN, middle, LoopRules.CIRCLE, 0, Math.PI * 2, 5, RuneDisc.argb(Paint.GREEN, 0.38f), RuneDisc.argb(Paint.GREEN, 0));
			}
			default -> { }
		}
	}

	private static void knot(LoopView view, int number, double clock, Vec3 middle, PoseStack pose, SubmitNodeCollector out) {
		double[] at = LoopRules.node(view.seed(), number);
		float in = (float) Mth.clamp((clock - LoopRules.shows(number)) / 12, 0, 1);
		Vec3 foot = middle.add(at[0], 0, at[1]), heart = foot.add(0, LoopRules.NODE_HIGH, 0);
		RuneDisc.submit(out, pose, Paint.KNOT, heart, heart.scale(-1).normalize(), 0.95 * in, clock * 0.05, RuneDisc.argb(Paint.GREEN, 1f));
		RuneDisc.submit(out, pose, Paint.KNOT, foot, UP, LoopRules.TOUCH * in, -clock * 0.02, RuneDisc.argb(Paint.GREEN, 0.6f));
		Paint.upright(out, pose, Paint.PLAIN, foot, new Vec3(-foot.z, 0, foot.x).normalize(), 0.16, 14 * in, RuneDisc.argb(Paint.GREEN, 0.5f));
	}

	/** Amber while it is only a sign, red when it is about to fall, full when it does. */
	private static void blow(Beat blow, double clock, Vec3 middle, PoseStack pose, SubmitNodeCollector out) {
		float ripe = blow.ripe(clock), burn = blow.isBurning(clock) ? 1 - (float) ((clock - blow.burnsAt()) / blow.kind().burns) * 0.5f : 0;
		int sign = RuneDisc.argb(Paint.mix(Paint.AMBER, Paint.RED, ripe), burn > 0 ? 0.75f * burn : 0.18f + 0.3f * ripe + (ripe > 0.7f ? 0.12f * Mth.sin((float) clock * 1.3f) : 0));
		switch (blow.kind()) {
			case SPIKES -> {
				for (double[] c : blow.circles()) {
					Vec3 at = middle.add(c[0], 0, c[1]);
					RuneDisc.submit(out, pose, Paint.MARK, at, UP, LoopRules.SPIKE, c[0], sign | 0x50000000);
					if (burn <= 0) continue;
					double up = LoopRules.SPIKE_HIGH * Mth.clamp((clock - blow.burnsAt() + 1) / 2, 0, 1);
					out.submitCustomGeometry(pose, EMBER, (p, vc) -> {
						GeometryUtil.beam(p, vc, at.add(0, -0.3, 0), at.add(0, up, 0), 0.7, 0.04, -1, LightCoordsUtil.FULL_BRIGHT);
						for (int i = 0; i < 6; i++) {
							double a = i * Math.PI / 3 + c[1];
							GeometryUtil.beam(p, vc, at.add(Math.cos(a) * 1.3, -0.3, Math.sin(a) * 1.3), at.add(Math.cos(a) * 1.9, up * (0.5 + 0.12 * (i % 3)), Math.sin(a) * 1.9), 0.35, 0.03, -1, LightCoordsUtil.FULL_BRIGHT);
						}
					});
				}
			}
			case GAZE -> {
				Vec3 along = along(blow.turn()), aside = new Vec3(-along.z, 0, along.x);
				double line = burn > 0 ? blow.line(clock) : -LoopRules.RADIUS - 1, half = Math.sqrt(Math.max(9, 361 - line * line));
				Vec3 at = middle.add(along.scale(line)).add(0, 0.42, 0);
				float wide = burn > 0 ? 0.42f : 0.04f + 0.12f * ripe;
				out.submitCustomGeometry(pose, burn > 0 ? EMBER : Paint.PLAIN, (p, vc) -> GeometryUtil.beam(p, vc, at.subtract(aside.scale(half)), at.add(aside.scale(half)), wide, wide, burn > 0 ? -1 : 0xFF000000 | Paint.RED, LightCoordsUtil.FULL_BRIGHT));
				// Which way it will go: thin lines that run ahead of it.
				if (burn <= 0) for (int i = 0; i < 4; i++) {
					double ahead = -LoopRules.RADIUS + (i + (clock * 0.05) % 1) * 9, reach = Math.sqrt(Math.max(1, 324 - ahead * ahead));
					Vec3 mark = middle.add(along.scale(ahead)).add(0, 0.02, 0);
					out.submitCustomGeometry(pose, Paint.PLAIN, (p, vc) -> GeometryUtil.beam(p, vc, mark.subtract(aside.scale(reach)), mark.add(aside.scale(reach)), 0.05, 0.05, sign | 0xFF000000, LightCoordsUtil.FULL_BRIGHT));
				}
			}
			case BREATH -> {
				double to = switch (blow.turn() & 3) {
					case 0 -> Math.PI / 2;
					case 1 -> Math.PI;
					case 2 -> Math.PI * 1.5;
					default -> 0;
				};
				Paint.sector(out, pose, Paint.PLAIN, middle, 0, LoopRules.RADIUS + 1, to - Math.PI / 2, to + Math.PI / 2, sign);
				if (burn > 0) for (int i = 1; i < 6; i++) Paint.wall(out, pose, Paint.PLAIN, middle, i * 3.2 + (clock * 0.4) % 3.2 - 1, to - Math.PI / 2, to + Math.PI / 2, 2.6, RuneDisc.argb(Paint.RED, 0.5f * burn), RuneDisc.argb(Paint.AMBER, 0));
			}
			case GRIP -> {
				double inner = blow.isTight() ? LoopRules.INNER : 0, outer = blow.isTight() ? LoopRules.RADIUS + 1 : LoopRules.OUTER;
				Paint.sector(out, pose, Paint.PLAIN, middle, inner, outer, 0, Math.PI * 2, sign);
				Paint.wall(out, pose, Paint.PLAIN, middle, blow.isTight() ? inner : outer, 0, Math.PI * 2, burn > 0 ? 6 : 0.6, sign | 0x60000000, sign & 0xFFFFFF);
			}
		}
	}

	private static Vec3 along(int turn) {
		return switch (turn & 3) {
			case 0 -> new Vec3(0, 0, 1);
			case 1 -> new Vec3(-1, 0, 0);
			case 2 -> new Vec3(0, 0, -1);
			default -> new Vec3(1, 0, 0);
		};
	}

	// ------------------------------------------------------------------------------------------------ on somebody

	/** The spark lent to whoever needs one, and the dial of the short loop of the book. */
	private static void lent(Player player, double now, Vec3 camera, PoseStack pose, SubmitNodeCollector out) {
		if (player.hasAttached(DormammuModule.SHARD)) {
			double turn = now % 100000 * 0.06;
			Minecraft mc = Minecraft.getInstance();
			boolean own = player == mc.player && mc.options.getCameraType().isFirstPerson();
			double away = own ? 2.4 : 0.95, high = own ? 0.75 : 0.15, half = own ? 0.09 : 0.13;
			Vec3 at = player.getEyePosition((float) (now - Math.floor(now))).add(Math.cos(turn) * away, high + 0.12 * Math.sin(now % 100000 * 0.1), Math.sin(turn) * away).subtract(camera);
			out.submitCustomGeometry(pose, Paint.PLAIN, (p, vc) -> {
				GeometryUtil.beam(p, vc, at, at.add(0, half, 0), half * 0.4, 0.004, 0xFF000000 | Paint.GREEN, LightCoordsUtil.FULL_BRIGHT);
				GeometryUtil.beam(p, vc, at, at.add(0, -half, 0), half * 0.4, 0.004, 0xFF000000 | Paint.GREEN, LightCoordsUtil.FULL_BRIGHT);
			});
		}
		ShortLoop loop = player.getAttached(DormammuModule.SHORT_LOOP);
		if (loop != null) RuneDisc.submit(out, pose, Paint.DIAL, loop.at().add(0, 0.05, 0).subtract(camera), UP, 1.4, -(now - loop.since()) * 0.06, RuneDisc.argb(Paint.GREEN, 0.9f));
	}

	// ------------------------------------------------------------------------------------------------ what one hears

	private static void tick(ClientLevel level) {
		LoopView view = DarkDimension.isDark(level) ? level.getAttached(DormammuModule.LOOP_VIEW) : null;
		if (view == null || Minecraft.getInstance().isPaused()) return;
		double clock = view.clock(level.getGameTime());
		if (view.phase() != Phase.LOOP) {
			heard = -1;
			return;
		}
		for (Beat beat : script(view)) {
			if (beat.at() > heard && beat.at() <= clock) hear(level, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.6f, beat.kind().ordinal() * 0.2f + 0.6f);
			if (beat.burnsAt() > heard && beat.burnsAt() <= clock) hear(level, switch (beat.kind()) {
				case SPIKES -> SoundEvents.DEEPSLATE_BREAK;
				case GAZE -> SoundEvents.BLAZE_SHOOT;
				case BREATH -> SoundEvents.ENDER_DRAGON_GROWL;
				case GRIP -> SoundEvents.WARDEN_SONIC_BOOM;
			}, 2f, 0.6f);
			if (beat.kind() == LoopRules.Kind.BREATH && beat.isBurning(clock)) for (int i = 0; i < 12; i++) {
				double x = (level.getRandom().nextDouble() - 0.5) * 36, z = (level.getRandom().nextDouble() - 0.5) * 36;
				if (beat.strikes(x, z) && Math.hypot(x, z) < LoopRules.RADIUS) level.addParticle(ParticleTypes.FLAME, x + 0.5, DarkPlan.FLOOR + 0.2, z + 0.5, 0, 0.12, 0);
			}
		}
		for (int i = 0; i < LoopRules.NODES; i++) if (LoopRules.shows(i) > heard && LoopRules.shows(i) <= clock) {
			double[] at = LoopRules.node(view.seed(), i);
			level.playLocalSound(at[0], DarkPlan.FLOOR + 1, at[1], SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 3f, 1.2f, false);
			BeamRenderer.glow(new Vec3(at[0] + 0.5, DarkPlan.FLOOR + LoopRules.NODE_HIGH, at[1] + 0.5), Paint.GREEN, 2.2f, 10);
		}
		heard = clock;
	}

	private static void hear(ClientLevel level, Object sound, float volume, float pitch) {
		SoundEvent one = sound instanceof net.minecraft.core.Holder<?> holder ? (SoundEvent) holder.value() : (SoundEvent) sound;
		level.playLocalSound(0.5, DarkPlan.FLOOR + 6, -8, one, SoundSource.HOSTILE, volume * 2, pitch, false);
	}
}
