package com.mcumod.client.render.falcon;

import com.mcumod.client.hud.HeroHud;
import com.mcumod.phases.falcon.Falcon;
import com.mcumod.phases.falcon.FalconFlight;
import com.mcumod.phases.falcon.GlideRules;
import com.mcumod.phases.falcon.RedwingPowers;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;

/** What the game of whoever wears the wings does with their keys, and all one sees of them. */
public final class FalconClient {

	private static boolean glided, jumped;

	private FalconClient() {
	}

	public static void register() {
		WingsLayer.register();
		WingsView.register();
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof AvatarRenderer<?> avatar) helper.register(new WingsLayer(avatar, context));
		});
		EntityRendererRegistry.register(RedwingPowers.TYPE, RedwingRenderer::new);
		HeroHud.gauge(new HeroHud.Gauge(Falcon.RESERVE, 0xFFE0565C, 0xFFFF6A3D, 0.15f, (player, pool) -> FalconFlight.wears(player) && pool.isEnabled(Falcon.RESERVE)));
		ClientTickEvents.START_CLIENT_TICK.register(minecraft -> {
			LocalPlayer player = minecraft.player;
			boolean glides = player != null && FalconFlight.glides(player);
			FalconFlight.ownPush = glides && minecraft.options.keySprint.isDown();
			FalconFlight.ownBrake = glides && minecraft.options.keyShift.isDown();
		});
		ClientTickEvents.END_CLIENT_TICK.register(FalconClient::tick);
	}

	/** Jumping twice opens them, which is the game's own; once more folds them. The server hears it as the game says it: asked to open what is open, it shuts it. */
	private static void tick(Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		boolean jumps = player != null && player.input.keyPresses.jump(), glides = player != null && FalconFlight.glides(player);
		if (glides && !glided && jumps && !jumped && FalconFlight.reserve(player) >= GlideRules.LEAP) {
			player.setDeltaMovement(GlideRules.leap(player.getDeltaMovement(), player.getLookAngle()));
			FalconFlight.ownRise = GlideRules.RISES;
		} else if (!glides) {
			FalconFlight.ownRise = 0;
		} else if (FalconFlight.ownRise > 0) {
			FalconFlight.ownRise--;
		} else if (glides && glided && jumps && !jumped) {
			player.stopFallFlying();
			player.connection.send(new ServerboundPlayerCommandPacket(player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
			glides = false;
		}
		glided = glides;
		jumped = jumps;
	}
}
