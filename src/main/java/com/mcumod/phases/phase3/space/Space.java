package com.mcumod.phases.phase3.space;

import com.mcumod.McuMod;
import com.mcumod.core.portal.PortalSight;
import com.mcumod.core.portal.PortalWorlds;
import com.mcumod.phases.multiverse.Universes;
import java.util.ArrayList;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/** Going to space and back aboard a ship, without anything to show that it is another world. */
public final class Space {

	public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, McuMod.id("space"));
	/** The other world is made ready this long before one gets there. */
	private static final double AHEAD = 440, APPROACH = 300;

	/** Within ten degrees. */
	private static final double AIM = 0.985;
	public static final double NEAREST_JUMP = 1100, COMES_OUT = 560;

	private Space() {
	}

	public static void register() {
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, McuMod.id("space"), SpaceGenerator.CODEC);
		Vacuum.register();
		SpaceFarer.register();
		PortalWorlds.alsoShow((player, places) -> {
			if (player.getVehicle() instanceof Benatar ship && ship.bound() != null) places.computeIfAbsent(ship.bound(), level -> new ArrayList<>()).add(ship.arrival());
		});
	}

	public static boolean isSpace(Level level) {
		return Universes.is(level, KEY);
	}

	public static ResourceKey<Level> world(Planet planet) {
		return ResourceKey.create(Registries.DIMENSION, Identifier.parse(planet.world));
	}

	/** What an altimeter says there: in space it goes on from where the sky ended. */
	public static double altitude(Level level, double y) {
		return isSpace(level) ? Orbit.EDGE + y - Orbit.MIDDLE_Y - Orbit.RADIUS - Orbit.HEIGHT : y;
	}

	/** Whose ground that world is, or null. */
	public static Planet planet(Level level) {
		return Planet.of(Universes.base(level).identifier().toString());
	}

	/** One comes down to it through the air, and it is hidden by its own picture from high up. */
	public static boolean hasAir(Level level) {
		Planet planet = planet(level);
		return planet != null && planet.hasAir();
	}

	/** The planet that is nearest, for somebody in space. */
	public static Planet near(Vec3 at) {
		return Planet.nearest(at.x, at.y, at.z);
	}

	/** In space, from the middle of that planet. */
	public static Orbit.Point from(Planet planet, Vec3 at) {
		return planet.from(at.x, at.y, at.z);
	}

	/** Where a place of a world without air is in space. */
	private static Vec3 shift(Planet open) {
		return new Vec3(open.x, -Planet.OPEN_DOWN, open.z);
	}

	/** Nobody flies into a planet, nor out of the top or the bottom of the world. @param onward whether the pilot flies on, and not up */
	static ShipFlight.Motion steer(Level level, Vec3 at, ShipFlight.Motion now, boolean onward) {
		if (isSpace(level)) {
			Planet near = near(at);
			Orbit.Point here = from(near, at);
			now = brake(at, now);
			return near.hasAir() ? Orbit.steer(here, now) : Orbit.wait(here, now);
		}
		if (hasAir(level)) return onward ? Orbit.sink(at.y, now) : now;
		if (planet(level) == null) return now;
		double y = at.y < 20 ? Math.max(now.y(), (20 - at.y) * 0.05) : at.y > 300 ? Math.min(now.y(), (300 - at.y) * 0.05) : now.y();
		return new ShipFlight.Motion(now.x(), y, now.z());
	}

	/** The same for whoever is out there by themselves. @param lands whether they may go down to a planet */
	public static Vec3 around(Level level, Vec3 at, Vec3 now, boolean lands) {
		Planet near = near(at);
		if (!isSpace(level)) return now;
		ShipFlight.Motion next = new ShipFlight.Motion(now.x, now.y, now.z);
		next = !near.hasAir() ? Orbit.wait(from(near, at), next) : lands ? Orbit.steer(from(near, at), next) : Orbit.aloft(from(near, at), next);
		return new Vec3(next.x(), next.y(), next.z());
	}

	/** The planet somebody looks at, or null. */
	public static Planet aimed(Vec3 at, Vec3 look) {
		Planet best = null;
		double most = AIM;
		for (Planet one : Planet.values()) {
			Orbit.Point way = from(one, at);
			double along = -(way.x() * look.x + way.y() * look.y + way.z() * look.z) / way.length();
			if (along < most) continue;
			most = along;
			best = one;
		}
		return best;
	}

	/** The one a jump leads to: too near, there is no point. */
	public static Planet ahead(Vec3 at, Vec3 look) {
		Planet goal = aimed(at, look);
		return goal != null && from(goal, at).length() > NEAREST_JUMP && from(near(at), at).length() > 340 ? goal : null;
	}

	/** Before that planet, on the side one comes from. */
	public static Vec3 comesOut(Planet goal, Vec3 from) {
		Vec3 way = new Vec3(from.x - goal.x, 0, from.z - goal.z).normalize().scale(COMES_OUT);
		return new Vec3(goal.x + way.x, Math.clamp(from.y, 60, 160), goal.z + way.z);
	}

	/** The ship slows down by itself before an asteroid, so that one can always come alongside. */
	private static ShipFlight.Motion brake(Vec3 at, ShipFlight.Motion now) {
		double speed = now.length();
		if (speed < 0.45) return now;
		double most = Math.max(0.4, AsteroidPlan.clear(at.x, at.y + 1.4, at.z, now, 7, 130) * 0.03);
		if (speed <= most) return now;
		double k = Math.max(most, speed * 0.9) / speed;
		return new ShipFlight.Motion(now.x() * k, now.y() * k, now.z() * k);
	}

	/** Where the ship is about to go, or null. */
	static ServerLevel bound(Benatar ship, ServerLevel level, ServerLevel before) {
		return bound(ship.position(), level, before);
	}

	/** Where whoever flies there is about to go, or null. @param before the same, a tick ago */
	static ServerLevel bound(Vec3 at, ServerLevel level, ServerLevel before) {
		if (isSpace(level)) {
			Planet near = near(at);
			double reach = near.hasAir() ? Orbit.RADIUS + Orbit.HEIGHT : Planet.ENTERED;
			return from(near, at).length() < reach + APPROACH ? Universes.get(level, world(near)) : null;
		}
		Planet here = planet(level);
		if (here == null) return null;
		boolean soon = here.hasAir() ? at.y > (before == null ? AHEAD : AHEAD - 30) : fromMiddle(at) > (before == null ? 200 : 180);
		return soon ? Universes.get(level, KEY) : null;
	}

	/** In a world without air: all of them have their middle as high. */
	private static double fromMiddle(Vec3 at) {
		return new Vec3(at.x, at.y - Planet.OPEN_DOWN - Planet.NIDAVELLIR.y, at.z).length();
	}

	/** Where it comes out over there. */
	static Vec3 arrival(Benatar ship) {
		return arrival(ship.position(), ship.level(), ship.home());
	}

	/** @param home where on Earth they come down again */
	static Vec3 arrival(Vec3 at, Level level, Vec3 home) {
		if (!isSpace(level)) {
			Planet here = planet(level);
			return here.hasAir() ? new Vec3(here.x, Orbit.MIDDLE_Y + Orbit.RADIUS + Orbit.height(at.y), here.z) : at.add(shift(here));
		}
		Planet near = near(at);
		if (!near.hasAir()) return at.subtract(shift(near));
		Vec3 land = near == Planet.EARTH ? home : new Vec3(near.landX + 0.5, 0, near.landZ + 0.5);
		double height = Math.clamp(from(near, at).length() - Orbit.RADIUS, 10, Orbit.HEIGHT);
		return new Vec3(land.x, Orbit.altitude(height), land.z);
	}

	static void keepReady(ServerLevel there, Vec3 at) {
		there.getChunkSource().addTicketWithRadius(TicketType.PORTAL, new ChunkPos((int) Math.floor(at.x) >> 4, (int) Math.floor(at.z) >> 4), PortalSight.RADIUS + 2);
	}

	/** @param moved since the last tick */
	static boolean crossesNow(Benatar ship, Vec3 moved) {
		return crossesNow(ship.position(), ship.level(), moved);
	}

	static boolean crossesNow(Vec3 at, Level level, Vec3 moved) {
		if (!isSpace(level)) return planet(level).hasAir() ? moved.y > 0 && at.y >= Orbit.EDGE : fromMiddle(at) > Planet.LEFT;
		Planet near = near(at);
		Orbit.Point here = from(near, at);
		return near.hasAir() ? Orbit.enters(here, new ShipFlight.Motion(moved.x, moved.y, moved.z)) : here.length() < Planet.ENTERED;
	}

	/** Everyone aboard already has the land over there: only then can one go without waiting. */
	static boolean ready(Benatar ship, ServerLevel there) {
		for (Entity one : ship.getPassengers()) if (one instanceof ServerPlayer player && !PortalWorlds.isReady(player, there)) return false;
		return true;
	}

	static void cross(Benatar ship, ServerLevel there) {
		Vec3 from = ship.position(), to = arrival(ship);
		if (planet(ship.level()) == Planet.EARTH) ship.setHome(from);
		for (Entity one : ship.getPassengers()) {
			if (!(one instanceof ServerPlayer player)) continue;
			if (planet(ship.level()) == Planet.EARTH) SpaceFarer.leaves(player, from); // they may come back without it
			ServerPlayNetworking.send(player, new ShipCrossingPayload(ship.getId(), ship.seat(player), to.subtract(from)));
		}
		ship.teleport(new TeleportTransition(there, to, Vec3.ZERO, 0f, 0f, Relative.union(Relative.DELTA, Relative.ROTATION), TeleportTransition.DO_NOTHING));
	}

}
