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
	/** Standing on a ring that lies on the ground: the eye goes down to it before one falls through, this long, in ms. */
	private static final long SINKING = 260, RISING = 200;
	/** The eye stops this far from a flat ring: any nearer, it would see past its edge or through the ground. */
	private static final double BRINK = 0.25;
	private static long sinkingSince;
	/** Coming out of the ground: where the eye was, compared to where it should be now. */
	private static Vec3 rising = Vec3.ZERO;
	private static long risingSince;
	private static Vec3 moved;
	/** Came out of the ground there: one has to step off that ring before it takes one back. */
	private static Vec3 resting;
	/** They are not there yet: the other world may come first, and where they stand in it only later. */
	private static boolean expected;

	private PortalCrossing() {
	}

	public record Passage(SlingPortal portal, PortalFrame here, PortalFrame there) {
	}

	/** The portal of this same dimension one goes through on the way from one point to another, or null. */
	public static Passage between(Level level, Vec3 from, Vec3 to) {
		return between(level, from, to, false);
	}

	/** Where to keep the camera while going through or waiting to be on the other side, or null. */
	public static Vec3 threshold() {
		return threshold != null ? threshold : moved;
	}

	/** The ring under the player's feet that is about to take them, or null. */
	private static Passage below(LocalPlayer player, Vec3 feet) {
		if (resting != null) {
			if (new Vec3(resting.x, feet.y, resting.z).distanceTo(feet) < SlingPortal.RADIUS && Math.abs(resting.y - feet.y) < 4) {
				expected = false;
				return null;
			}
			if (!expected) resting = null;
		}
		if (player.isSpectator()) return null;
		for (Entity entity : ((ClientLevel) player.level()).entitiesForRendering()) {
			if (!(entity instanceof SlingPortal portal) || portal.isRemoved() || !PortalOpening.isPassable(portal)) continue;
			PortalFrame here = portal.frame();
			if (here.touches(feet) && portal.exitFrame().isPresent()) return new Passage(portal, here, portal.exitFrame().get());
		}
		return null;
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
		moved = null;
		if (player != null) ForeignWorlds.adjustEye(player);
		if (player == null || player.isPassenger() || player.isVehicle() || !player.isAlive()) {
			lastEye = null;
			threshold = null;
			sinkingSince = 0;
			return;
		}
		float partial = delta.getGameTimeDeltaPartialTick(!player.level().tickRateManager().isEntityFrozen(player));
		Vec3 eye = player.getEyePosition(partial);
		if (threshold != null) {
			if (lastPlayer == player && Util.getMillis() < waitUntil) return;
			if (lastPlayer == player) resting = null; // they were not let through
			threshold = null;
			lastEye = null;
		}
		long now = Util.getMillis();
		Passage below = below(player, player.getPosition(partial));
		if (below == null) sinkingSince = 0;
		else {
			if (sinkingSince == 0) sinkingSince = now;
			double part = Math.min(1, (now - sinkingSince) / (double) SINKING);
			lastEye = eye;
			lastPlayer = player;
			if (part < 1) {
				double brink = Math.min(eye.y, below.here().center().y + BRINK);
				moved = new Vec3(eye.x, eye.y + (brink - eye.y) * part * part, eye.z);
				return;
			}
			sinkingSince = 0;
			if (below.portal().exit().orElseThrow().dimension().equals(player.level().dimension())) {
				stepThrough(player, below);
				lastEye = player.getEyePosition(partial);
			} else leave(player, below, eye);
			return;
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
				Vec3 arrived = player.getEyePosition(partial);
				if (passage.there().facesUp()) {
					Vec3 seen = passage.here().map(eye, passage.there());
					rising = new Vec3(seen.x, Math.max(seen.y, passage.there().center().y + BRINK), seen.z).subtract(arrived);
					risingSince = now;
				}
				eye = arrived;
			}
		}
		if (now - risingSince < RISING) moved = eye.add(rising.scale(1 - (now - risingSince) / (double) RISING));
		lastEye = eye;
		lastPlayer = player;
	}

	private static void leave(LocalPlayer player, Passage passage, Vec3 eye) {
		PortalFrame here = passage.here(), there = passage.there();
		threshold = eye.add(here.normal().scale((here.isUpright() ? 0.06 : BRINK) - here.side(eye)));
		waitUntil = Util.getMillis() + 3000;
		resting = there.facesUp() ? there.center() : null;
		expected = true;
		Vec3 to = SlingPortal.arrival(player.position(), player.getEyeHeight(), here, there);
		ClientPlayNetworking.send(new PortalStepPayload(passage.portal().getId(), to, player.getYRot() + here.turn(there), player.getXRot()));
	}

	/** Where one was a tick ago, as if it had been on this side. */
	private static Vec3 before(Vec3 then, Vec3 feet, Vec3 now, PortalFrame here, PortalFrame there) {
		return there.isUpright() ? SlingPortal.arrival(then, 0, here, there) : now.add(here.rotate(then.subtract(feet), there));
	}

	private static void stepThrough(LocalPlayer player, Passage passage) {
		PortalFrame here = passage.here(), there = passage.there();
		Vec3 feet = player.position();
		Vec3 now = SlingPortal.arrival(feet, player.getEyeHeight(), here, there);
		Vec3 old = before(new Vec3(player.xo, player.yo, player.zo), feet, now, here, there);
		Vec3 older = before(new Vec3(player.xOld, player.yOld, player.zOld), feet, now, here, there);
		resting = there.facesUp() ? there.center() : null;
		expected = false;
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
