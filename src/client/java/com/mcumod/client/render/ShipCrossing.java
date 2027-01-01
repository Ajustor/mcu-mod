package com.mcumod.client.render;

import com.mcumod.client.OldWorld;
import com.mcumod.phases.phase3.entity.Phase3Entities;
import com.mcumod.phases.phase3.space.Benatar;
import com.mcumod.phases.phase3.space.Orbit;
import com.mcumod.phases.phase3.space.Planet;
import com.mcumod.phases.phase3.space.ShipCrossingPayload;
import com.mcumod.phases.phase3.space.ShipDeparture;
import com.mcumod.phases.phase3.space.ShipFlight;
import com.mcumod.phases.phase3.space.Space;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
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
	/** Between the announcement and the other world. */
	private static final ShipDeparture DEPARTURE = new ShipDeparture();
	/** Who is aboard, as the server said meanwhile: only of use if the ship does not leave. */
	private static ClientboundSetPassengersPacket unseated;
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
			unseated = null;
			DEPARTURE.announce(payload.ship(), left.speed());
			moored = trail(left);
			// As it was last drawn, and not where it is at the end of the tick.
			drawn = drawn(left);
		});
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (DEPARTURE.isPending() && mc.player == before && (mc.player == null || ship.isRemoved() || mc.player.getVehicle() != ship) || DEPARTURE.tick()) stay();
		});
		OldWorld.forget(ShipCrossing::forget);
		SpaceView.register();
		SpaceCrossing.register();
	}

	/**
	 * The server takes everyone out before the change of world, and a tick or a frame may fall in between: the ship would stop and its passenger be
	 * seen beside it. They stay where they are until the other world is there.
	 */
	public static boolean keepsSeats(ClientboundSetPassengersPacket packet) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (!DEPARTURE.isPending(packet.getVehicle()) || player == null || player != before || player.getVehicle() != ship) return false;
		unseated = packet;
		return true;
	}

	/** It did not leave after all: whoever was taken out gets out now. */
	private static void stay() {
		ClientboundSetPassengersPacket late = unseated;
		LocalPlayer player = Minecraft.getInstance().player;
		boolean here = player != null && player == before;
		forget();
		if (late != null && here) player.connection.handleSetEntityPassengersPacket(late);
	}

	private static void forget() {
		DEPARTURE.forget();
		crossing = null;
		before = null;
		ship = null;
		unseated = null;
	}

	private static Vec3 drawn(Benatar ship) {
		return ship.getPosition(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true));
	}

	static Vec3[] trail(Entity one) {
		return new Vec3[]{one.position(), new Vec3(one.xo, one.yo, one.zo), new Vec3(one.xOld, one.yOld, one.zOld)};
	}

	public static int waited() {
		return waited;
	}

	/** Whether the ship still flies on in the world that is being left, until the first image of the other one. */
	public static boolean goesOnIn(ClientLevel level) {
		return before != null && ship != null && ship.level() == level;
	}

	/** Changing worlds right now: what other mods put away can wait. */
	public static boolean isUnderWay() {
		return Minecraft.getInstance().level != null && (Util.getMillis() - left < 3000 || SpaceCrossing.isUnderWay());
	}

	/** Before each frame: whoever has just arrived is still in their seat. */
	public static void beforeCamera() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (crossing == null || player == null) return;
		if (player == before && player.level() == ship.level()) {
			drawn = drawn(ship);
			return;
		}
		ClientLevel level = (ClientLevel) player.level();
		boolean first = before != null;
		if (first && Space.isSpace(level) == Space.isSpace(ship.level())) { // through a portal, or back from the dead: not aboard
			forget();
			return;
		}
		Benatar now = player.getVehicle() instanceof Benatar own ? own : null;
		Vec3 speed = ship.speed();
		if (first) {
			shift = shift((ClientLevel) ship.level(), ship.position(), drawn, crossing.shift(), !Space.isSpace(level));
			Vec3 then = DEPARTURE.take(crossing.ship());
			if (then != null && !ship.isLocalInstanceAuthoritative()) speed = then;
			speed = speed((ClientLevel) ship.level(), ship.position(), speed, !Space.isSpace(level));
		}
		if (now == null) {
			// The real one may be there before those in it.
			boolean there = level.getEntity(crossing.ship()) instanceof Benatar;
			now = there ? (Benatar) level.getEntity(crossing.ship()) : new Benatar(Phase3Entities.BENATAR, level);
			now.setId(crossing.ship());
			now.goOnFrom(ship, first ? shift : Vec3.ZERO, speed);
			now.standIn(crossing.seat());
			if (!there) level.addEntity(now);
			player.startRiding(now, true, false);
		} else if (first) now.goOnFrom(ship, shift, speed); // the real one is already there, but where the server had it
		if (first) {
			look(player, before, shift);
			waited = 0;
			before = null;
			unseated = null;
			ship.ejectPassengers(); // the one left behind is empty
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
	 *
	 * @param at   where they are in the world they leave, and as last drawn
	 * @param told what the server said
	 */
	static Vec3 shift(ClientLevel from, Vec3 at, Vec3 drawn, Vec3 told, boolean landing) {
		Planet there = landing ? Space.near(at) : Space.planet(from);
		if (there != null && !there.hasAir()) {
			SpaceView.arrived(null, false, Orbit.EDGE);
			return told; // the same place on both sides
		}
		if (landing) {
			Orbit.Point here = Space.from(there, drawn);
			double far = here.length();
			double high = Orbit.altitude(far - Orbit.RADIUS);
			SpaceView.arrived(new Orbit.Point(here.x() / far, here.y() / far, here.z() / far), true, high);
			return new Vec3(told.x, high - drawn.y, told.z);
		}
		Vec3 shift = SpaceView.from(from, at).add(0, Orbit.MIDDLE_Y, 0).subtract(at);
		SpaceView.arrived(null, false, Orbit.EDGE);
		return shift;
	}

	/** What was a speed towards a planet is a speed down, over its ground. */
	static Vec3 speed(ClientLevel from, Vec3 at, Vec3 speed, boolean landing) {
		if (!landing || !Space.near(at).hasAir()) return speed;
		ShipFlight.Motion down = Orbit.down(Space.from(Space.near(at), at), new ShipFlight.Motion(speed.x, speed.y, speed.z));
		return new Vec3(down.x(), down.y(), down.z());
	}

	/** The game makes a new player, who would turn their head from the south for one tick. */
	private static void look(LocalPlayer now, LocalPlayer then, Vec3 shift) {
		Vec3[] sailed = trail(ship);
		for (int i = 0; i < places.length; i++) places[i] = places[i].add(sailed[i].subtract(moored[i]));
		goOnAs(now, then, places, shift);
	}

	/** @param places where they were, now, a tick ago and as drawn */
	static void goOnAs(LocalPlayer now, LocalPlayer then, Vec3[] places, Vec3 shift) {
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
