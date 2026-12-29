package com.mcumod.client.render;

import com.mcumod.phases.phase3.entity.Phase3Entities;
import com.mcumod.phases.phase3.space.Benatar;
import com.mcumod.phases.phase3.space.Orbit;
import com.mcumod.phases.phase3.space.Planet;
import com.mcumod.phases.phase3.space.ShipCrossingPayload;
import com.mcumod.phases.phase3.space.Space;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Changing world aboard a ship. The game would take everyone out, then show the ship again a few ticks later, stopped; here one
 * goes on in a ship that stands in for it, exactly as before, until the real one is there.
 */
public final class ShipCrossing {

	private static ShipCrossingPayload crossing;
	private static LocalPlayer before;
	/** Where they were, now, a tick ago and as drawn: the game puts them beside the ship before it takes them away. */
	private static Vec3[] places;
	private static Benatar ship;
	private static Vec3 shift = Vec3.ZERO, drawn = Vec3.ZERO;
	/** Where the ship was when told to leave: it may go on for a tick before the next frame, and whoever sits in it too. */
	private static Vec3[] moored;
	private static long left;
	/** Ticks spent in the stand-in the last time (test scenes). */
	private static int waited;

	private ShipCrossing() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(ShipCrossingPayload.TYPE, (payload, context) -> {
			if (!(context.player().getVehicle() instanceof Benatar left)) return;
			crossing = payload;
			ShipCrossing.left = Util.getMillis();
			before = context.player();
			places = trail(before);
			ship = left;
			com.mcumod.McuMod.LOGGER.info("[ship] told to leave, {} at tick {}", left.getDeltaMovement(), left.tickCount);
			moored = trail(left);
			// As it was last drawn, and not where it is at the end of the tick.
			drawn = left.getPosition(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true));
		});
		SpaceView.register();
	}

	private static Vec3[] trail(Entity one) {
		return new Vec3[]{one.position(), new Vec3(one.xo, one.yo, one.zo), new Vec3(one.xOld, one.yOld, one.zOld)};
	}

	public static int waited() {
		return waited;
	}

	/** Changing worlds right now: what other mods put away can wait. */
	public static boolean isUnderWay() {
		return Minecraft.getInstance().level != null && Util.getMillis() - left < 3000;
	}

	/** Before each frame: whoever has just arrived is still in their seat. */
	public static void beforeCamera() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (crossing == null || player == null || player == before && player.level() == ship.level()) return;
		ClientLevel level = (ClientLevel) player.level();
		boolean first = before != null;
		Benatar now = player.getVehicle() instanceof Benatar own ? own : null;
		if (first) com.mcumod.McuMod.LOGGER.info("[ship] over there, the old one: {} at tick {}, passengers {}, own {}, moved {}; the new one: {}", ship.getDeltaMovement(), ship.tickCount, ship.getPassengers().size(), ship.isLocalInstanceAuthoritative(), ship.getY() - ship.yo, now);
		if (first) land(!Space.isSpace(level));
		if (now == null) {
			// The real one may be there before those in it.
			boolean there = level.getEntity(crossing.ship()) instanceof Benatar;
			now = there ? (Benatar) level.getEntity(crossing.ship()) : new Benatar(Phase3Entities.BENATAR, level);
			now.setId(crossing.ship());
			now.goOnFrom(ship, first ? shift : Vec3.ZERO);
			now.standIn(crossing.seat());
			if (!there) level.addEntity(now);
			player.startRiding(now, true, false);
		} else if (first) now.goOnFrom(ship, shift); // the real one is already there, but where the server had it
		if (first) {
			look(player, before, shift);
			waited = 0;
			before = null;
		}
		ship = now;
		if (now.isStandIn()) waited = now.tickCount;
		else {
			crossing = null;
			ship = null;
		}
	}

	/**
	 * The server knows where the ship was some ticks ago. From where it is now, what is around must not move at all: the way
	 * there is worked out again here, only the place on the ground is the server's.
	 */
	private static void land(boolean landing) {
		Vec3 at = ship.position();
		Planet there = landing ? Space.near(at) : Space.planet(ship.level());
		if (there != null && !there.hasAir()) {
			shift = crossing.shift(); // the same place on both sides
			SpaceView.arrived(Vec3.ZERO, false);
		} else if (landing) {
			double height = Space.from(there, at).y() - Orbit.RADIUS;
			Orbit.Point here = Space.from(there, drawn);
			double left = Orbit.aside(here.y() - Orbit.RADIUS);
			shift = new Vec3(crossing.shift().x, Orbit.altitude(height) - at.y, crossing.shift().z);
			SpaceView.arrived(new Vec3(here.x() / left, 0, here.z() / left), true);
		} else {
			shift = SpaceView.from(ship.level(), at).add(0, Orbit.MIDDLE_Y, 0).subtract(at);
			SpaceView.arrived(Vec3.ZERO, false);
		}
	}

	/** The game makes a new player, who would turn their head from the south for one tick. */
	private static void look(LocalPlayer now, LocalPlayer then, Vec3 shift) {
		Vec3[] sailed = trail(ship);
		for (int i = 0; i < places.length; i++) places[i] = places[i].add(sailed[i].subtract(moored[i]));
		now.setPos(places[0].add(shift));
		now.xo = places[1].x + shift.x;
		now.yo = places[1].y + shift.y;
		now.zo = places[1].z + shift.z;
		now.xOld = places[2].x + shift.x;
		now.yOld = places[2].y + shift.y;
		now.zOld = places[2].z + shift.z;
		now.setYRot(then.getYRot());
		now.setXRot(then.getXRot());
		now.yRotO = then.yRotO;
		now.xRotO = then.xRotO;
		now.yHeadRot = then.yHeadRot;
		now.yHeadRotO = then.yHeadRotO;
		now.yBodyRot = then.yBodyRot;
		now.yBodyRotO = then.yBodyRotO;
		now.xBob = then.xBob;
		now.xBobO = then.xBobO;
		now.yBob = then.yBob;
		now.yBobO = then.yBobO;
	}
}
