package com.mcumod.client.render.portal;

import com.mcumod.core.network.PortalStepPayload;
import com.mcumod.core.portal.PortalFrame;
import com.mcumod.phases.phase2.entity.SlingPortal;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.GlobalPos;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Walking through a portal without noticing it. Within a dimension: The player is moved here, in the frame their eye
 * goes through the opening: position, look, speed and what they were moving from all turn with the exit, so that the
 * image goes on as if nothing happened. The server is told right after.
 */
public final class PortalCrossing {

	/** More than this between two frames is not walking: a teleport must not count as going through. */
	private static final double MAX_STEP = 8;

	private static Vec3 lastEye;
	private static LocalPlayer lastPlayer;
	/** Going to another dimension takes a word from the server: until then the eye stays on the threshold. */
	private static Vec3 threshold;
	private static long waitUntil;

	private PortalCrossing() {
	}

	public record Passage(SlingPortal portal, PortalFrame here, PortalFrame there) {
	}

	/** The portal of this same dimension one goes through on the way from one point to another, or null. */
	public static Passage between(Level level, Vec3 from, Vec3 to) {
		return between(level, from, to, false);
	}

	/** Where to keep the camera while waiting to be on the other side, or null. */
	public static Vec3 threshold() {
		return threshold;
	}

	private static Passage between(Level level, Vec3 from, Vec3 to, boolean elsewhere) {
		if (!(level instanceof ClientLevel client) || from.distanceToSqr(to) > MAX_STEP * MAX_STEP) return null;
		for (Entity entity : client.entitiesForRendering()) {
			if (!(entity instanceof SlingPortal portal) || portal.isRemoved() || !PortalOpening.isPassable(portal)) continue;
			GlobalPos exit = portal.exit().orElse(null);
			if (exit == null || exit.dimension().equals(client.dimension()) == elsewhere) continue;
			PortalFrame here = portal.frame();
			if (here.crossed(from, to)) return new Passage(portal, here, portal.exitFrame().orElseThrow());
		}
		return null;
	}

	public static void beforeCamera(DeltaTracker delta) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player != null) ForeignWorlds.adjustEye(player);
		if (player == null || player.isPassenger() || player.isVehicle() || !player.isAlive()) {
			lastEye = null;
			threshold = null;
			return;
		}
		float partial = delta.getGameTimeDeltaPartialTick(!player.level().tickRateManager().isEntityFrozen(player));
		Vec3 eye = player.getEyePosition(partial);
		if (threshold != null) {
			if (lastPlayer == player && Util.getMillis() < waitUntil) return;
			threshold = null;
			lastEye = null;
		}
		if (lastEye != null && lastPlayer == player) {
			Passage away = between(player.level(), lastEye, eye, true);
			if (away != null) {
				leave(player, away, eye);
				return;
			}
			Passage passage = between(player.level(), lastEye, eye);
			if (passage != null) {
				stepThrough(player, passage);
				eye = player.getEyePosition(partial);
			}
		}
		lastEye = eye;
		lastPlayer = player;
	}

	private static void leave(LocalPlayer player, Passage passage, Vec3 eye) {
		PortalFrame here = passage.here(), there = passage.there();
		threshold = eye.add(here.normal().scale(0.06 - here.side(eye)));
		waitUntil = Util.getMillis() + 3000;
		Vec3 to = SlingPortal.arrival(player.position(), here, there);
		ClientPlayNetworking.send(new PortalStepPayload(passage.portal().getId(), to, player.getYRot() + here.turn(there), player.getXRot()));
	}

	private static void stepThrough(LocalPlayer player, Passage passage) {
		PortalFrame here = passage.here(), there = passage.there();
		Vec3 feet = player.position();
		Vec3 now = SlingPortal.arrival(feet, here, there);
		Vec3 old = SlingPortal.arrival(new Vec3(player.xo, player.yo, player.zo), here, there);
		Vec3 older = SlingPortal.arrival(new Vec3(player.xOld, player.yOld, player.zOld), here, there);
		float turn = here.turn(there);
		player.setPos(now);
		player.xo = old.x;
		player.yo = old.y;
		player.zo = old.z;
		player.xOld = older.x;
		player.yOld = older.y;
		player.zOld = older.z;
		player.setDeltaMovement(here.rotate(player.getDeltaMovement(), there));
		player.setYRot(player.getYRot() + turn);
		player.yRotO += turn;
		player.yHeadRot += turn;
		player.yHeadRotO += turn;
		player.yBodyRot += turn;
		player.yBodyRotO += turn;
		player.yBob += turn;
		player.yBobO += turn;

		SlingPortal out = null;
		for (Entity entity : ((ClientLevel) player.level()).entitiesForRendering()) {
			if (entity instanceof SlingPortal other && other != passage.portal() && other.frame().center().distanceToSqr(there.center()) < 0.01) {
				out = other;
				break;
			}
		}
		LivePortals.crossed(passage.portal(), out);
		ClientPlayNetworking.send(new PortalStepPayload(passage.portal().getId(), now, player.getYRot(), player.getXRot()));
	}
}
