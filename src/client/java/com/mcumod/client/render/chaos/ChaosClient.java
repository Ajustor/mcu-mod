package com.mcumod.client.render.chaos;

import com.mcumod.McuMod;
import com.mcumod.client.OldWorld;
import com.mcumod.client.hud.HeroHud;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.phases.chaos.ChaosGlide;
import com.mcumod.phases.chaos.ChaosGlidePayload;
import com.mcumod.phases.chaos.ChaosPath;
import com.mcumod.phases.chaos.ChaosRules;
import com.mcumod.phases.chaos.Ward;
import com.mcumod.phases.octopus.DoubleJump;
import com.mcumod.phases.octopus.Octopus;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/** The path of Wanda in the game of each player: how one glides, and what one sees when afraid. */
public final class ChaosClient {

	private static final DoubleJump TWICE = new DoubleJump();
	/** Until when this player sees red, in ticks of the game. */
	private static long red;

	private ChaosClient() {
	}

	public static void register() {
		ChaosLight.register();
		OldWorld.forget(() -> red = 0);
		ClientTickEvents.START_CLIENT_TICK.register(ChaosClient::carry);
		HeroHud.gauge(new HeroHud.Gauge(ResourceType.MYSTIC_MANA, 0xFF000000 | ChaosPath.SCARLET_RED, 0xFFFF6A3D, 0.15f, (p, pool) -> isRed(p) && pool.ratio(ResourceType.MYSTIC_MANA) < 1f));
		HeroHud.gauge(new HeroHud.Gauge(ChaosPath.CHAOS, 0xFF000000 | ChaosPath.PALE, 0xFF000000 | ChaosPath.PALE, 0f, (p, pool) -> pool.ratio(ChaosPath.CHAOS) > 0f));
		HudElementRegistry.addFirst(McuMod.id("chaos_dread"), (g, delta) -> blur(g));
	}

	/** Her own magic, for whoever knows no other. */
	public static boolean isRed(Player player) {
		return com.mcumod.core.progression.HeroPowers.has(player, ChaosPath.PATH) && !com.mcumod.core.progression.HeroPowers.has(player, com.mcumod.phases.phase2.ability.MysticAbilities.PATH)
				&& !com.mcumod.core.progression.HeroPowers.has(player, com.mcumod.phases.loki.LokiPath.PATH);
	}

	public static boolean glides(Player player) {
		return ChaosGlide.glides(player) && player.isAlive();
	}

	static boolean shields(Player player) {
		return Ward.holds(player) && player.isAlive();
	}

	/** Once a tick, what the jump key says. Whoever has the arms of Octopus on their back is lifted by them. */
	public static void jumps(LocalPlayer player, boolean jumps) {
		if (TWICE.tick(jumps) && player != null && !Octopus.isLift(player) && (ChaosGlide.glides(player) || ChaosGlide.may(player))) ClientPlayNetworking.send(ChaosGlidePayload.INSTANCE);
	}

	private static void carry(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null || mc.isPaused() || !glides(player) || !ChaosGlide.may(player)) return;
		Vec2 keys = player.input.getMoveVector();
		Vec3 ahead = Vec3.directionFromRotation(0, player.getYRot()), left = Vec3.directionFromRotation(0, player.getYRot() - 90);
		Vec3 wanted = ahead.scale(keys.y).add(left.scale(keys.x));
		if (wanted.lengthSqr() > 1) wanted = wanted.normalize();
		Vec3 now = player.getDeltaMovement();
		double[] next = ChaosRules.glide(now.x, now.y, now.z, wanted.x, wanted.z, player.input.keyPresses.shift());
		player.setDeltaMovement(next[0], next[1], next[2]);
	}

	/** Somebody has just been shown what they fear. */
	static void seen(Entity victim) {
		if (victim == Minecraft.getInstance().player) red = victim.level().getGameTime() + ChaosRules.BLURRED;
	}

	/** How red the edges of the screen are, from 0 to 1. */
	public static float fear() {
		Minecraft mc = Minecraft.getInstance();
		return mc.level == null ? 0 : Math.clamp((red - mc.level.getGameTime()) / 30f, 0f, 1f);
	}

	/** Red comes in from the edges, and beats. The middle stays clear: they still have to see where they go. */
	private static void blur(GuiGraphicsExtractor g) {
		float much = fear();
		if (much <= 0) return;
		int w = g.guiWidth(), h = g.guiHeight(), high = h * 2 / 5, wide = w / 4, strips = 24;
		float beat = much * (0.62f + 0.16f * (float) Math.sin(Minecraft.getInstance().level.getGameTime() * 0.55));
		int full = (int) (255 * beat) << 24 | 0x8E0A22, none = 0x8E0A22;
		g.fillGradient(0, 0, w, high, full, none);
		g.fillGradient(0, h - high, w, h, none, full);
		for (int i = 0; i < strips; i++) {
			int c = (int) (255 * beat * 0.85f * Math.pow(1 - i / (float) strips, 1.6)) << 24 | none;
			g.fill(i * wide / strips, 0, (i + 1) * wide / strips, h, c);
			g.fill(w - (i + 1) * wide / strips, 0, w - i * wide / strips, h, c);
		}
	}
}
