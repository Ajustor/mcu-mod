package com.mcumod.client.input;

import com.mcumod.core.item.ThrowableWeapon;
import com.mcumod.core.network.ThrowWeaponPayload;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase3.space.Benatar;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** Sneak + left click with a {@link ThrowableWeapon}: the game never hears of that click, the server is asked for the throw. */
public final class ThrowClick {

	/** The button is still down since a throw: the empty hand does not go on to hit or dig, nor is the weapon thrown again on its return. */
	private static boolean held;

	private ThrowClick() {
	}

	public static void register() {
		// Every tick the button is down; clicks only counts the new presses.
		ClientPreAttackCallback.EVENT.register((client, player, clicks) -> {
			if (clicks > 0) {
				held = ThrowableWeapon.isThrown(player) && !isMeantForCrouching(client, player);
				if (held) ClientPlayNetworking.send(ThrowWeaponPayload.INSTANCE);
			}
			return held;
		});
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (!client.options.keyAttack.isDown()) held = false;
		});
	}

	/** What already answers to that very click keeps it: the Tesseract breaks for good, a ship is cleared away in creative. */
	private static boolean isMeantForCrouching(Minecraft client, LocalPlayer player) {
		if (client.hitResult instanceof EntityHitResult hit) return player.isCreative() && hit.getEntity() instanceof Benatar;
		return client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && client.level.getBlockState(hit.getBlockPos()).is(Phase1Blocks.TESSERACT);
	}
}
