package com.mcumod.client.anim;

import com.mcumod.phases.phase1.ability.HoverFlight;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Sprinting in the air: one goes where one looks, up and down included, instead of sliding along level. Jump and
 * sneak still have the last word, and without sprinting the flight stays that of creative mode.
 */
public final class FastFlight {

	/** What air leaves of the speed each tick (vanilla). */
	private static final double DRAG = 0.91;
	/** Looking a little down at the ground is not asking to go there. */
	private static final double LEVEL = 0.1;
	/** Share of a turn made each tick. */
	private static final double CARVE = 0.3;
	private static double climb;

	private FastFlight() {
	}

	public static void register() {
		ClientTickEvents.START_CLIENT_TICK.register(minecraft -> {
			if (minecraft.player != null && !minecraft.isPaused()) steer(minecraft, minecraft.player);
		});
	}

	/** For anyone's body. */
	public static boolean isFast(Player player) {
		return player.isSprinting() && BodyAnim.flies(player) && !player.onGround() && !player.isPassenger();
	}

	private static void steer(Minecraft minecraft, LocalPlayer player) {
		if (!isFast(player) || !minecraft.options.keyUp.isDown() || minecraft.options.keyJump.isDown() || minecraft.options.keyShift.isDown()) {
			climb = player.getDeltaMovement().y;
			return;
		}
		// Thrown up or down by the hammer: what it gives fades like the rest, instead of being taken back at once.
		if (HoverFlight.isPulled(player) && Math.abs(player.getDeltaMovement().y) > Math.abs(climb)) climb = player.getDeltaMovement().y;
		double up = player.getLookAngle().y;
		up = Math.signum(up) * Math.max(0, Math.abs(up) - LEVEL) / (1 - LEVEL);
		double full = player.getAbilities().getFlyingSpeed() * 2 * 0.98 / (1 - DRAG);
		climb = Mth.lerp(0.18, climb, up * full);
		// The push stays level, so the drag alone brings the horizontal part down to its share.
		double share = Math.sqrt(1 - up * up);
		double keep = Mth.clamp((1 - (1 - DRAG) / Math.max(share, 0.01)) / DRAG, 0, 1);
		Vec3 speed = player.getDeltaMovement();
		// Carves its turns instead of sliding on towards where one was looking before.
		double pace = Math.sqrt(speed.x * speed.x + speed.z * speed.z);
		Vec3 way = new Vec3(speed.x, 0, speed.z).lerp(Vec3.directionFromRotation(0f, player.getYRot()).scale(pace), CARVE);
		if (way.length() > 1.0E-4) way = way.normalize().scale(pace * keep);
		player.setDeltaMovement(way.x, climb, way.z);
	}
}
