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

/**
 * Sneak + left click with a {@link ThrowableWeapon}, or left click alone with the one that is spun: the game never hears of that
 * click, the server is asked for the throw.
 */
public final class ThrowClick {

	/** The button is still down since a throw: the empty hand does not go on to hit or dig, nor is the weapon thrown again on its return. */
	private static boolean held;
	/** The same for right click, held to spin the hammer that has left: it would pick up the one just dropped, or pull a lever. */
	private static boolean spent;
	/** The slot of the weapon that was ready to be thrown a tick ago, or -1. */
	private static int readied = -1;

	private ThrowClick() {
	}

	public static void register() {
		// Every tick the button is down; clicks only counts the new presses.
		ClientPreAttackCallback.EVENT.register((client, player, clicks) -> {
			if (clicks > 0) {
				boolean ready = ThrowableWeapon.isReadied(player);
				held = ThrowableWeapon.isThrown(player) && (ready || !isMeantForCrouching(client, player));
				if (held) ClientPlayNetworking.send(ThrowWeaponPayload.INSTANCE);
				if (held && ready) spent = true;
			}
			return held;
		});
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (!client.options.keyAttack.isDown()) held = false;
			LocalPlayer player = client.player;
			spent = client.options.keyUse.isDown() && player != null && (spent || hasLeft(player));
			readied = player != null && ThrowableWeapon.isReadied(player) ? player.getInventory().getSelectedSlot() : -1;
		});
	}

	private static boolean hasLeft(LocalPlayer player) {
		return readied == player.getInventory().getSelectedSlot() && ThrowableWeapon.hand(player) == null;
	}

	/** Whether right click has done its work and must be pressed again. */
	public static boolean isSpent(LocalPlayer player) {
		return spent || hasLeft(player);
	}

	/** What already answers to that very click keeps it: the Tesseract breaks for good, a ship is cleared away in creative. */
	private static boolean isMeantForCrouching(Minecraft client, LocalPlayer player) {
		if (client.hitResult instanceof EntityHitResult hit) return player.isCreative() && hit.getEntity() instanceof Benatar;
		return client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && client.level.getBlockState(hit.getBlockPos()).is(Phase1Blocks.TESSERACT);
	}
}
