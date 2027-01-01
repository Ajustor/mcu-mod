package com.mcumod.client.render;

import com.mcumod.client.OldWorld;
import com.mcumod.phases.phase3.space.SpaceCrossingPayload;
import com.mcumod.phases.phase3.space.Space;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;

/**
 * Flying to space, or back, without a ship. The game makes a new player and puts it where the server last knew of the old one, standing still: here
 * they go on from where they are by now, as fast as before.
 */
public final class SpaceCrossing {

	/** Ms after which nobody is going to leave any more. */
	private static final long PATIENCE = 3000;

	private static LocalPlayer before;
	private static Vec3 told, drawn, shift;
	private static long left;

	private SpaceCrossing() {
	}

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(SpaceCrossingPayload.TYPE, (payload, context) -> {
			before = context.player();
			told = payload.shift();
			shift = null;
			drawn = drawn(before);
			left = Util.getMillis();
		});
		OldWorld.forget(SpaceCrossing::forget);
	}

	private static void forget() {
		before = null;
		shift = null;
	}

	private static Vec3 drawn(LocalPlayer player) {
		return player.getPosition(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true));
	}

	/** Changing worlds right now: what other mods put away can wait. */
	static boolean isUnderWay() {
		return Util.getMillis() - left < PATIENCE;
	}

	/** Before each frame. */
	public static void beforeCamera() {
		if (before == null) return;
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == before) {
			drawn = drawn(player);
			if (!isUnderWay()) forget();
		} else if (player == null || !isUnderWay()) forget();
		else goOn(player);
	}

	/** The server has just said where they are: some ticks ago, that is. */
	public static void placed() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (before == null || player == null || player == before) return;
		goOn(player);
		forget();
	}

	private static void goOn(LocalPlayer player) {
		boolean landing = !Space.isSpace(player.level());
		if (landing != Space.isSpace(before.level())) { // back from the dead, or through a portal
			forget();
			return;
		}
		if (shift == null) shift = ShipCrossing.shift((ClientLevel) before.level(), before.position(), drawn, told, landing);
		ShipCrossing.goOnAs(player, before, ShipCrossing.trail(before), shift);
		player.setDeltaMovement(ShipCrossing.speed((ClientLevel) before.level(), before.position(), before.getDeltaMovement(), landing));
		player.setSprinting(before.isSprinting());
		player.getAbilities().apply(before.getAbilities().pack());
	}
}
