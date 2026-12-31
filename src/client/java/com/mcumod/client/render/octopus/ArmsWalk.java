package com.mcumod.client.render.octopus;

import com.mcumod.client.OldWorld;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.network.ArmsLiftPayload;
import com.mcumod.phases.octopus.ArmsLift;
import com.mcumod.phases.octopus.DoubleJump;
import com.mcumod.phases.octopus.LiftMotion;
import com.mcumod.phases.octopus.LiftRules.Support;
import com.mcumod.phases.octopus.Octopus;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * The player of this game carried by their own arms: like everybody they own their movement, so nothing of it waits for the server. Up and down
 * is up to {@link LiftMotion}; along the ground they go as through the air, which is as fast as walking.
 */
public final class ArmsWalk {

	/** What is left of their pace, each tick, once they want to go nowhere: claws hold, they do not slide. */
	private static final double HOLDS = 0.72;

	private static final LiftMotion MOTION = new LiftMotion();
	private static final DoubleJump TWICE = new DoubleJump();
	private static LocalPlayer body;

	private ArmsWalk() {
	}

	static void register() {
		OldWorld.forget(ArmsWalk::forget);
		ClientTickEvents.START_CLIENT_TICK.register(ArmsWalk::tick);
	}

	/** Nobody is carried any more. */
	private static void forget() {
		MOTION.forget();
		body = null;
	}

	/** Their jump and their crouch are for the arms. */
	public static boolean steers(LocalPlayer player) {
		return player != null && ArmsLift.isLifted(player) && !ArmsLift.isElsewhere(player);
	}

	/** Once a tick, what their key says before anything is taken off it. Swimming, one only goes up. */
	public static void jumps(LocalPlayer player, boolean jumps) {
		if (TWICE.tick(jumps) && player != null && !player.isSwimming() && Octopus.isLift(player)) ClientPlayNetworking.send(ArmsLiftPayload.INSTANCE);
	}

	private static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (!steers(player)) {
			if (body != null) forget();
			return;
		}
		if (mc.isPaused()) return;
		if (player != body) {
			forget();
			body = player;
		}
		if (player.getAttachedOrElse(McuAttachments.WEBBED, 0L) > player.level().getGameTime()) { // a web holds the claws as well
			player.setDeltaMovement(Vec3.ZERO);
			return;
		}
		ArmsLift.State state = player.getAttached(ArmsLift.STATE);
		Options keys = mc.options;
		Vec3 wish = wish(player);
		boolean goes = wish.lengthSqr() > 0;
		Support around = ArmsLift.around(player, state.highest(), wish.x, wish.z);
		boolean pushes = goes && player.horizontalCollision, bumped = player.verticalCollision && !player.verticalCollisionBelow;
		Vec3 pace = player.getDeltaMovement();
		double up = MOTION.step(player.getY(), pace.y, around, state.highest(), new LiftMotion.Wish(keys.keyJump.isDown(), keys.keyShift.isDown(), state.lands(), pushes, bumped));
		player.setDeltaMovement(goes ? pace.x : pace.x * HOLDS, up, goes ? pace.z : pace.z * HOLDS);
	}

	/** Which way they want to go, of length one, or nothing. */
	private static Vec3 wish(LocalPlayer player) {
		var keys = player.input.keyPresses;
		double ahead = (keys.forward() ? 1 : 0) - (keys.backward() ? 1 : 0), left = (keys.left() ? 1 : 0) - (keys.right() ? 1 : 0);
		if (ahead == 0 && left == 0) return Vec3.ZERO;
		Vec3 front = Vec3.directionFromRotation(0f, player.getYRot());
		return front.scale(ahead).add(new Vec3(front.z, 0, -front.x).scale(left)).normalize();
	}
}
