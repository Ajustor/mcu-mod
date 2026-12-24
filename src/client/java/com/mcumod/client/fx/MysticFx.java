package com.mcumod.client.fx;

import com.mcumod.McuMod;
import com.mcumod.client.render.RuneDisc;
import com.mcumod.core.abilities.hooks.ProjectionZone;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.zone.FrozenZones;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Runes drawn in the world: shields in front of the hands, stopped-time zones, expanding waves. */
public final class MysticFx {

	public static final int AMBER = 0xFFB12E;
	public static final int TIME = 0x38E8B0;
	private static final RenderType MANDALA = RenderTypes.eyes(McuMod.id("textures/entity/mandala.png"));
	private static final RenderType SHOCK = RenderTypes.eyes(McuMod.id("textures/entity/shock_ring.png"));

	private record Wave(RenderType drawing, Vec3 center, Vec3 normal, int rgb, double from, double to, long start, int life) {
	}

	private static final List<Wave> WAVES = new ArrayList<>();

	private MysticFx() {
	}

	/** A mandala growing (or shrinking) between two half sizes while it fades. */
	public static void wave(Vec3 center, Vec3 normal, int rgb, double from, double to, int life) {
		add(MANDALA, center, normal, rgb, from, to, life);
	}

	/** The same with a plain ring: a blast, no magic. */
	public static void shock(Vec3 center, Vec3 normal, int rgb, double from, double to, int life) {
		add(SHOCK, center, normal, rgb, from, to, life);
	}

	private static void add(RenderType drawing, Vec3 center, Vec3 normal, int rgb, double from, double to, int life) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level != null) WAVES.add(new Wave(drawing, center, normal, rgb, from, to, level.getGameTime(), life));
	}

	public static void register() {
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level == null) return;
			float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
			float now = mc.level.getGameTime() + partial;
			Vec3 camera = context.levelState().cameraRenderState.pos;
			PoseStack pose = context.poseStack();
			SubmitNodeCollector out = context.submitNodeCollector();
			waves(out, pose, camera, now);
			zones(mc.level, out, pose, camera, now);
			for (Player player : mc.level.players()) {
				ChannelState channel = player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE);
				if (channel.ability().equals(MysticAbilities.MANDALA.toString())) {
					shield(out, pose, camera, player, now, partial, player == mc.player && mc.options.getCameraType().isFirstPerson());
				}
			}
		});
	}

	private static void shield(SubmitNodeCollector out, PoseStack pose, Vec3 camera, Player player, float now, float partial, boolean firstPerson) {
		Vec3 look = player.getViewVector(partial);
		Vec3 eye = player.getEyePosition(partial).subtract(camera);
		// First person: lower and further, so that one still sees where one is going.
		Vec3 at = eye.add(look.scale(firstPerson ? 1.6 : 1.0)).add(0, firstPerson ? -0.35 : -0.3, 0);
		float alpha = firstPerson ? 0.55f : 0.95f;
		RuneDisc.submit(out, pose, MANDALA, at, look, 1.05, now * 0.06, RuneDisc.argb(AMBER, alpha));
		RuneDisc.submit(out, pose, MANDALA, at.add(look.scale(0.12)), look, 0.6, -now * 0.11, RuneDisc.argb(0xFFD98A, alpha));
	}

	private static void waves(SubmitNodeCollector out, PoseStack pose, Vec3 camera, float now) {
		WAVES.removeIf(w -> now >= w.start + w.life || now < w.start - 2);
		for (Wave w : WAVES) {
			float age = Math.clamp((now - w.start) / w.life, 0f, 1f);
			double size = w.from + (w.to - w.from) * (1 - (1 - age) * (1 - age));
			RuneDisc.submit(out, pose, w.drawing, w.center.subtract(camera), w.normal, size, age * 2, RuneDisc.argb(w.rgb, 1f - age));
		}
	}

	private static void zones(ClientLevel level, SubmitNodeCollector out, PoseStack pose, Vec3 camera, float now) {
		String dimension = level.dimension().identifier().toString();
		for (ProjectionZone zone : FrozenZones.client()) {
			if (!zone.dimension().equals(dimension)) continue;
			Vec3 at = zone.center().subtract(camera);
			double r = zone.radius();
			RuneDisc.submit(out, pose, MANDALA, at.add(0, 0.06, 0), new Vec3(0, 1, 0), r, now * 0.01, RuneDisc.argb(TIME, 0.8f));
			for (int i = 0; i < 3; i++) {
				double a = now * 0.012 + i * Math.PI / 3;
				RuneDisc.submit(out, pose, MANDALA, at, new Vec3(Math.cos(a), 0, Math.sin(a)), r, -now * 0.02, RuneDisc.argb(TIME, 0.3f));
			}
		}
	}
}
