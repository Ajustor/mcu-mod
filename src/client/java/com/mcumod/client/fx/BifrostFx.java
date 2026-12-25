package com.mcumod.client.fx;

import com.mcumod.McuMod;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.client.render.BifrostRenderer;
import com.mcumod.client.gui.DestinationScreen;
import com.mcumod.core.network.BifrostTravelPayload;
import com.mcumod.phases.phase3.bifrost.Bifrost;
import com.mcumod.phases.phase3.bifrost.BifrostColumn;
import com.mcumod.phases.phase3.bifrost.BifrostSequence;
import com.mcumod.phases.phase3.entity.Phase3Entities;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The sky opening above the weapon, and the colours a traveller sees rushing past until the other world is there. */
public final class BifrostFx {

	/** Should the journey be broken off, sight comes back after this many ticks. */
	private static final int LOST = 100;
	/** Width of a thread of colour, in GUI pixels. */
	private static final int THREAD = 2;

	private static int age = -1;
	private static int arrived = -1;
	private static ClientLevel left;
	private static Vec3 from = Vec3.ZERO;

	private BifrostFx() {
	}

	public static void register() {
		EntityRendererRegistry.register(Phase3Entities.BIFROST, BifrostRenderer::new);
		DynamicLights.provider(e -> e instanceof BifrostColumn column ? Math.round(15 * Math.max(BifrostSequence.column(column.age(0)), 0.7f * BifrostSequence.embers(column.age(0)))) : 0);
		ChannelFx.add(Bifrost.ID, BifrostFx::opening);
		ChannelFx.add(Bifrost.CALL, BifrostFx::opening);
		ClientPlayNetworking.registerGlobalReceiver(BifrostTravelPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof DestinationScreen screen) screen.onClose(); // Heimdall sends them off at once
			age = 0;
			arrived = -1;
			left = context.client().level;
			from = context.player().position();
		});
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> stop());
		ClientTickEvents.END_CLIENT_TICK.register(BifrostFx::tick);
		HudElementRegistry.addLast(McuMod.id("bifrost"), BifrostFx::hud);
	}

	private static void stop() {
		age = -1;
		arrived = -1;
		left = null;
	}

	private static void tick(Minecraft mc) {
		if (age < 0) return;
		age++;
		if (arrived >= 0) {
			if (BifrostSequence.tunnel(age, ++arrived) <= 0f) stop();
			return;
		}
		if (mc.level == null || mc.player == null || mc.gui.screen() instanceof LevelLoadingScreen) return;
		Vec3 now = mc.player.position();
		boolean elsewhere = mc.level != left || Mth.lengthSquared(now.x - from.x, now.z - from.z) > 9;
		if (age > BifrostSequence.CROSS && elsewhere || age > LOST) arrived = 0;
		if (!elsewhere) from = new Vec3(now.x, now.y, now.z);
	}

	/** Between two worlds: the loading screen shows the bridge instead of dirt. */
	public static boolean travelling() {
		return age >= 0 && arrived < 0;
	}

	public static float tunnel(float partial) {
		return age < 0 ? 0f : BifrostSequence.tunnel(age + partial, arrived < 0 ? -1 : arrived + partial);
	}

	private static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
		float strength = tunnel(delta.getGameTimeDeltaPartialTick(true));
		if (strength > 0f) draw(g, strength, delta.getGameTimeDeltaPartialTick(true));
	}

	/** Threads of the seven colours streaming from the middle, washed in white. */
	public static void draw(GuiGraphicsExtractor g, float strength, float partial) {
		int w = g.guiWidth(), h = g.guiHeight(), alpha = (int) (255 * strength) << 24;
		float time = age + partial;
		for (int x = 0; x < w; x += THREAD) {
			float side = Math.abs((x + THREAD / 2f) / w - 0.5f) * 2;
			// Seen in perspective: slow and wide at the edges, crowded in the distance.
			float depth = (float) Math.log(side + 0.06f);
			float flow = 0.5f + 0.25f * (float) Math.sin(depth * 9 - time * 0.55) + 0.25f * (float) Math.sin(depth * 23 - time * 0.9 + x * 0.05);
			float hue = side * 1.1f - time * 0.03f;
			int top = Mth.hsvToRgb(Mth.positiveModulo(hue, 1f), 0.8f - 0.45f * flow, 1f) & 0xFFFFFF;
			int low = Mth.hsvToRgb(Mth.positiveModulo(hue + 0.1f, 1f), 0.8f - 0.3f * flow, 1f) & 0xFFFFFF;
			g.fillGradient(x, 0, x + THREAD, h, alpha | top, alpha | low);
			float heart = Math.max(0f, 1 - side * 1.5f);
			int white = (int) (255 * strength * Math.min(1f, heart * heart + 0.35f * flow * flow * flow)) << 24 | 0xFFFFFF;
			g.fill(x, 0, x + THREAD, h, white);
		}
	}

	private static int rainbow(float at) {
		return Mth.hsvToRgb(Mth.positiveModulo(at, 1f), 0.7f, 1f) & 0xFFFFFF;
	}

	/** Weapon up: a thread of light climbs, colours gather at the feet. */
	private static void opening(ClientLevel level, Player player, int tick) {
		float open = Math.clamp((tick + BifrostSequence.CHARGE) / (float) BifrostSequence.CHARGE, 0f, 1f);
		for (int i = 0; i < 3 + 7 * open; i++) {
			float at = level.getRandom().nextFloat();
			double angle = at * 2 * Math.PI + tick * 0.12, radius = 0.8 + 2.4 * open;
			level.addParticle(new DustParticleOptions(rainbow(at), 1.1f), player.getX() + Math.cos(angle) * radius, player.getY() + 0.1 + level.getRandom().nextDouble() * 0.6 * open,
					player.getZ() + Math.sin(angle) * radius, 0, 0.1, 0);
		}
		Vec3 blade = ChannelFx.hand(player, 0.15).add(0, 1.4 * player.getScale(), 0);
		if (tick % 2 == 0) {
			Vec3 sky = player.position().add(level.getRandom().nextGaussian() * 3 * (1 - open), 20 + 60 * open, level.getRandom().nextGaussian() * 3 * (1 - open));
			BeamRenderer.add(blade, sky, rainbow(tick * 0.05f), 0.05f + 0.22f * open, 4);
			BeamRenderer.glow(blade, rainbow(tick * 0.05f + 0.3f), 0.4f + 0.8f * open, 4);
		}
		if (tick % 10 == 0) {
			CastFxHandler.sound(level, player, SoundEvents.BEACON_AMBIENT, 1.2f, 0.7f + 0.8f * open);
			DynamicLights.flash(blade, (int) (8 + 7 * open), 12);
		}
	}
}
