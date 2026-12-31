package com.mcumod.client.assistant.travel;

import com.mcumod.McuMod;
import com.mcumod.assistant.Line;
import com.mcumod.assistant.Suits;
import com.mcumod.assistant.travel.AirSearch;
import com.mcumod.assistant.travel.AirSearch.Cell;
import com.mcumod.assistant.travel.AirSearch.Goal;
import com.mcumod.assistant.travel.AirSearch.Grid;
import com.mcumod.assistant.travel.AirSearch.State;
import com.mcumod.assistant.travel.Cruise;
import com.mcumod.assistant.travel.Spot;
import com.mcumod.client.OldWorld;
import com.mcumod.client.assistant.Assistant;
import com.mcumod.client.assistant.AssistantClient;
import com.mcumod.client.gui.Sheet;
import com.mcumod.client.hud.StoryHud;
import com.mcumod.phases.story.StoryProgress;
import com.mcumod.phases.phase1.ability.FlightBoost;
import com.mcumod.phases.phase1.ability.HoverFlight;
import com.mcumod.phases.phase1.ability.SuitTraits;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.client.config.ClientSettings;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Flies the player to a place by their own flight: out into the open, over the land, then down to it. It only ever moves whom it is the game of, as their keys
 * would, with what it costs; the first of these keys they touch gives them back the hand. The way is looked for a little at each tick.
 */
public final class Autopilot {

	private enum Leg {
		/** Leaves the ground. */
		UP,
		/** Looks for a way, and hangs there meanwhile. */
		SEARCH,
		/** Flies the one it found. */
		FOLLOW, CRUISE,
		/** It is there, or has to stop: down to the ground, if there is one. */
		DOWN
	}

	/** Blocks from the end, seen from above, where it stops flying over the land; and how far a way may lead at once under a roof. */
	private static final double NEAR = 26, HOP = 40;
	/** So close to it is there. */
	private static final double THERE = 1.6, CLOSE_ENOUGH = 14;
	private static final int BLOCKS = 60_000;
	/** Of a tick, for looking for the way. */
	private static final long PATIENCE = 2_500_000;
	/** Ticks without getting any further before another way is looked for, and how many times. */
	private static final int STUCK = 40, TRIES = 5;
	/** Share of the energy it lands with. */
	private static final float RESERVE = 0.1f;
	/** Where space begins to show, and what the Mark II cannot stand. */
	private static final double ROOF = 330, ICY = HoverFlight.ICING_HEIGHT - 6;
	/** Ticks the head stays as the mouse has turned it. */
	private static final int LOOKS = 50;
	private static final float TURN = 6;

	private static Spot goal;
	private static Leg leg;
	private static AirSearch search;
	private static List<Cell> path;
	/** How the place is reached from the open, once that is known. */
	private static List<Cell> in;
	/** It is the way in that is looked for, from its end. */
	private static boolean backwards;
	private static int next, still, tries, ticks, looks;
	private static boolean arrives, ends;
	private static double best;
	private static Vec3 speed = Vec3.ZERO;
	private static float yaw;

	private Autopilot() {
	}

	public static void register() {
		ClientTickEvents.START_CLIENT_TICK.register(mc -> {
			if (goal != null && !mc.isPaused()) tick(mc.player);
		});
		OldWorld.forget(Autopilot::off);
		HudElementRegistry.addLast(McuMod.id("autopilot"), Autopilot::extract);
	}

	public static boolean isOn() {
		return goal != null;
	}

	/** Where it goes; null for nowhere. */
	public static Spot goal() {
		return goal;
	}

	/** What is to be said of it. */
	public static Line.Said go(LocalPlayer player, Spot spot) {
		if (!spot.world().equals(Spots.world(player))) return Line.PILOT_ELSEWHERE.with(spot.name());
		if (!canFly(player)) return HoverFlight.isReady(player) || Suits.energy(player) < 0 ? Line.CANNOT.with() : Line.NO_ENERGY.with();
		off();
		goal = spot;
		leg = player.getAbilities().flying ? Leg.CRUISE : Leg.UP;
		speed = player.getDeltaMovement();
		yaw = player.getYRot();
		best = Double.MAX_VALUE;
		if (leg == Leg.CRUISE) decide(player);
		return Line.PILOT_GO.with(spot.name(), distance(spot.from(player.getX(), player.getZ())));
	}

	/** @return whether there was anything to stop */
	public static boolean stop() {
		boolean on = isOn();
		off();
		return on;
	}

	private static void off() {
		goal = null;
		leg = null;
		search = null;
		path = in = null;
		backwards = false;
		speed = Vec3.ZERO;
		next = still = tries = ticks = looks = 0;
		arrives = ends = false;
	}

	private static boolean canFly(LocalPlayer player) {
		return player.getAbilities().mayfly && !player.isPassenger() && !player.isSpectator() && player.isAlive();
	}

	public static Component distance(double blocks) {
		return blocks < 1000 ? Component.translatable("assistant.mcu.metres", Math.round(blocks)) : Component.translatable("assistant.mcu.kilometres", String.format(java.util.Locale.ROOT, "%.1f", blocks / 1000));
	}

	// ------------------------------------------------------------------------------------------------ the keys

	/** What the keys say this tick; what they are to say instead, or null to leave them. */
	public static Input takes(Input keys) {
		if (goal == null) return null;
		if (keys.forward() || keys.backward() || keys.left() || keys.right() || keys.jump() || keys.shift()) {
			off();
			AssistantClient.tell(Line.PILOT_OFF.with());
			return null;
		}
		// Whoever flies fast has their nose down: the body and the thrusters go by these.
		boolean fast = leg == Leg.CRUISE || leg == Leg.FOLLOW;
		return new Input(fast, false, false, false, false, false, fast);
	}

	// ------------------------------------------------------------------------------------------------ the way

	private static void tick(LocalPlayer player) {
		if (player == null || !player.isAlive() || player.isPassenger() || player.isSpectator()) {
			off();
			return;
		}
		if (!player.getAbilities().mayfly) {
			off();
			AssistantClient.tell(Line.PILOT_LOST.with());
			return;
		}
		if (++ticks % 20 == 0 && leg != Leg.DOWN && !player.isCreative() && Suits.worn(player) != null) {
			float energy = Suits.energy(player);
			if (energy >= 0 && energy < RESERVE) {
				AssistantClient.tell(Line.PILOT_LOW.with(Math.round(100 * energy)));
				ends = false;
				leg = Leg.DOWN;
			}
		}
		if (leg != Leg.UP && !player.getAbilities().flying) {
			if (leg == Leg.DOWN) {
				landed();
				return;
			}
			leg = Leg.UP;
		}
		double full = HoverFlight.full(player.getAbilities().getFlyingSpeed()) * FlightBoost.factor(player);
		Vec3 wanted = switch (leg) {
			case UP -> up(player);
			case SEARCH -> searched(player);
			case FOLLOW -> followed(player, full);
			case CRUISE -> cruised(player, full);
			case DOWN -> down(player);
		};
		if (goal == null || leg == Leg.UP) return;
		// Bends its way rather than turning on the spot, less so between walls.
		speed = speed.lerp(wanted, leg == Leg.CRUISE ? 0.2 : 0.6);
		if (speed.length() > full) speed = speed.normalize().scale(full);
		player.setDeltaMovement(speed);
		turn(player);
		if (leg == Leg.FOLLOW || leg == Leg.CRUISE) watch(player);
	}

	private static Vec3 up(LocalPlayer player) {
		if (player.onGround()) player.setDeltaMovement(player.getDeltaMovement().x, 0.42, player.getDeltaMovement().z);
		else {
			player.getAbilities().flying = true;
			player.onUpdateAbilities();
			speed = player.getDeltaMovement();
			decide(player);
		}
		return Vec3.ZERO;
	}

	/** What to do from here. */
	private static void decide(LocalPlayer player) {
		Level level = player.level();
		boolean roofed = level.dimensionType().hasCeiling(), under = !roofed && level.getHeight(Heightmap.Types.MOTION_BLOCKING, player.getBlockX(), player.getBlockZ()) > player.getY() + 1;
		double left = goal.from(player.getX(), player.getZ());
		if (left < NEAR && isLoaded(level, goal.x(), goal.z())) {
			if (roofed || goal.y() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, goal.x(), goal.z()) || !goal.height() || !entrance(level)) look(player, true, end(level));
		}
		else if (roofed) look(player, false, hop(player, goal.height() ? goal.y() : player.getBlockY()));
		else if (under) look(player, false, open(level));
		else leg = Leg.CRUISE;
	}

	/** Something is above the place: whoever is in there finds the way out sooner than anybody outside finds the way in. @return whether it can be looked for */
	private static boolean entrance(Level level) {
		Grid grid = new LevelGrid(level);
		for (int up : new int[] {0, 1, -1, 2}) for (int[] aside : new int[][] {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
			Cell from = new Cell(goal.x() + aside[0], goal.y() + up, goal.z() + aside[1]);
			if (grid.at(from.x(), from.y(), from.z()) == Grid.SHUT) continue;
			arrives = true;
			backwards = true;
			search = new AirSearch(grid, from, open(level), BLOCKS);
			leg = Leg.SEARCH;
			return true;
		}
		return false;
	}

	private static void look(LocalPlayer player, boolean arrives, Goal to) {
		Grid grid = new LevelGrid(player.level());
		Cell from = new Cell(player.getBlockX(), Mth.floor(player.getY() + 0.05), player.getBlockZ());
		if (grid.at(from.x(), from.y(), from.z()) == Grid.SHUT && grid.at(from.x(), from.y() + 1, from.z()) != Grid.SHUT) from = new Cell(from.x(), from.y() + 1, from.z());
		Autopilot.arrives = arrives;
		backwards = false;
		search = new AirSearch(grid, from, to, BLOCKS);
		leg = Leg.SEARCH;
	}

	/** The place itself; on the ground where only the map is known. */
	private static Goal end(Level level) {
		int x = goal.x(), z = goal.z(), y = goal.height() ? goal.y() : level.dimensionType().hasCeiling() ? 64 : level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
		Cell end = new Cell(x, y, z);
		return goal((a, b, c) -> new Cell(a, b, c).from(end) <= THERE, (a, b, c) -> new Cell(a, b, c).from(end));
	}

	/** Under a roof: as far towards it as one sees. */
	private static Goal hop(LocalPlayer player, int y) {
		Vec3 at = player.position(), way = new Vec3(goal.x() + 0.5 - at.x, Math.clamp(y - at.y, -20, 20), goal.z() + 0.5 - at.z);
		Vec3 to = at.add(way.length() > HOP ? way.normalize().scale(HOP) : way);
		Cell end = new Cell(Mth.floor(to.x), Mth.floor(to.y), Mth.floor(to.z));
		return goal((a, b, c) -> new Cell(a, b, c).from(end) < 6, (a, b, c) -> new Cell(a, b, c).from(end));
	}

	/** Out into the open: above whatever stands around too, or the foot of a shaft would do. */
	private static Goal open(Level level) {
		Long2IntOpenHashMap tops = new Long2IntOpenHashMap();
		Top top = (x, z) -> tops.computeIfAbsent(BlockPos.asLong(x, 0, z), key -> {
			int most = level.getMinY();
			for (int dx = -3; dx <= 3; dx += 3) for (int dz = -3; dz <= 3; dz += 3) if (isLoaded(level, x + dx, z + dz)) most = Math.max(most, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x + dx, z + dz));
			return most;
		});
		return goal((x, y, z) -> isLoaded(level, x, z) && y > top.at(x, z) + 1, (x, y, z) -> isLoaded(level, x, z) ? Math.max(0, top.at(x, z) + 2 - y) * 0.7 : 200);
	}

	private interface Top {
		int at(int x, int z);
	}

	private interface Reached {
		boolean at(int x, int y, int z);
	}

	private interface Left {
		double at(int x, int y, int z);
	}

	private static Goal goal(Reached reached, Left left) {
		return new Goal() {
			@Override
			public boolean isReached(int x, int y, int z) {
				return reached.at(x, y, z);
			}

			@Override
			public double left(int x, int y, int z) {
				return left.at(x, y, z);
			}
		};
	}

	private static boolean isLoaded(Level level, int x, int z) {
		return level.getChunkSource().getChunkNow(x >> 4, z >> 4) != null;
	}

	private static Vec3 searched(LocalPlayer player) {
		long until = System.nanoTime() + PATIENCE;
		State state = search.state();
		while (state == State.SEARCHING && System.nanoTime() < until) state = search.step(40);
		if (state == State.SEARCHING) return Vec3.ZERO;
		if (backwards) {
			backwards = false;
			in = state == State.FOUND ? search.path().reversed() : null;
			McuMod.LOGGER.debug("[pilot] way in: {} {}", state, in);
			if (in == null) look(player, true, end(player.level())); // shut in: as near as can be
			else {
				Cell door = in.getFirst();
				look(player, false, goal((x, y, z) -> new Cell(x, y, z).from(door) <= 1, (x, y, z) -> new Cell(x, y, z).from(door)));
			}
			return Vec3.ZERO;
		}
		if (state == State.NONE) {
			if (in != null) {
				in = null;
				look(player, true, end(player.level()));
				return Vec3.ZERO;
			}
			// Already as near as can be, or shut in.
			if (arrives) close(player);
			else again(player);
			return Vec3.ZERO;
		}
		path = search.path();
		McuMod.LOGGER.debug("[pilot] {} at {} arrives {}: {}", state, player.position(), arrives, path);
		search = null;
		next = Math.min(1, path.size() - 1);
		leg = Leg.FOLLOW;
		still = 0;
		best = Double.MAX_VALUE;
		return Vec3.ZERO;
	}

	private static Vec3 at(Cell cell) {
		return new Vec3(cell.x() + 0.5, cell.y() + 0.1, cell.z() + 0.5);
	}

	private static Vec3 followed(LocalPlayer player, double full) {
		Vec3 here = player.position();
		while (next < path.size() && here.distanceTo(at(path.get(next))) < (next == path.size() - 1 ? 0.6 : 0.8)) {
			next++;
			best = Double.MAX_VALUE;
		}
		if (next >= path.size()) {
			tries = 0;
			if (in != null) {
				// At the door, or as near to it as one gets.
				boolean there = here.distanceTo(at(in.getFirst())) < 3;
				path = in;
				in = null;
				next = 0;
				arrives = true;
				if (!there) look(player, true, end(player.level()));
			} else if (arrives) close(player);
			else decide(player);
			return Vec3.ZERO;
		}
		Vec3 way = at(path.get(next)).subtract(here);
		// Slow enough at each bend not to miss it.
		double pace = Math.min(full, 0.18 + 0.22 * way.length());
		return way.normalize().scale(Math.min(pace, way.length()));
	}

	private static Vec3 cruised(LocalPlayer player, double full) {
		Level level = player.level();
		if (goal.from(player.getX(), player.getZ()) < NEAR) {
			// Slows down before it looks for the way down.
			if (speed.length() > 0.6) return speed.scale(0.5);
			decide(player);
			if (leg != Leg.CRUISE) return Vec3.ZERO;
		}
		double roof = SuitTraits.of(player, SuitPiece.BOOTS).ices() ? ICY : ROOF;
		double left = goal.from(player.getX(), player.getZ());
		Cruise.Move move = Cruise.next((x, z) -> isLoaded(level, Mth.floor(x), Mth.floor(z)) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z)) : Cruise.UNKNOWN,
				player.getX(), player.getY(), player.getZ(), goal.x() + 0.5, goal.z() + 0.5, Math.min(full, 0.3 + 0.12 * Math.max(0, left - NEAR / 2)), roof);
		return new Vec3(move.dx(), move.dy(), move.dz());
	}

	/** It got as near as it could. */
	private static void close(LocalPlayer player) {
		double left = goal.height() ? player.position().distanceTo(new Vec3(goal.x() + 0.5, goal.y(), goal.z() + 0.5)) : goal.from(player.getX(), player.getZ());
		if (left > CLOSE_ENOUGH + NEAR) {
			again(player);
			return;
		}
		AssistantClient.tell(left < THERE + 2 ? Line.PILOT_THERE.with(goal.name()) : Line.PILOT_NEAR.with(goal.name(), distance(left)));
		ends = true;
		leg = Leg.DOWN;
	}

	/** Slowly to whatever is below; it stays up there if there is nothing. */
	private static Vec3 down(LocalPlayer player) {
		Level level = player.level();
		BlockPos.MutableBlockPos at = player.blockPosition().mutable();
		int deep = 0;
		while (deep < 400 && at.getY() > level.getMinY() && level.getBlockState(at).getCollisionShape(level, at).isEmpty() && level.getFluidState(at).isEmpty()) {
			at.move(0, -1, 0);
			deep++;
		}
		boolean wet = !level.getFluidState(at).isEmpty();
		if (ends && deep > 6 || at.getY() <= level.getMinY() || wet && deep < 4) {
			landed();
			return Vec3.ZERO;
		}
		return new Vec3(0, -Math.clamp(0.12 * deep, 0.15, 0.7), 0);
	}

	private static void landed() {
		off();
	}

	/** Whether it still gets somewhere. */
	private static void watch(LocalPlayer player) {
		double left = leg == Leg.FOLLOW ? player.position().distanceTo(at(path.get(Math.min(next, path.size() - 1)))) : goal.from(player.getX(), player.getZ()) - Math.max(0, player.getY()) * 0.5;
		if (left < best - 0.5) {
			best = left;
			still = 0;
			return;
		}
		boolean waits = leg == Leg.CRUISE && !isLoaded(player.level(), Mth.floor(player.getX() + Math.signum(goal.x() - player.getX()) * 16), Mth.floor(player.getZ() + Math.signum(goal.z() - player.getZ()) * 16));
		if (++still > (waits ? 10 * STUCK : STUCK)) again(player);
	}

	private static void again(LocalPlayer player) {
		McuMod.LOGGER.debug("[pilot] again {} at {} in {} next {}", tries, player.position(), leg, next);
		still = 0;
		in = null;
		best = Double.MAX_VALUE;
		if (++tries > TRIES) {
			AssistantClient.tell(Line.PILOT_STUCK.with());
			ends = true;
			leg = Leg.DOWN;
			return;
		}
		// Something is over there that the land does not tell of.
		if (leg == Leg.CRUISE) look(player, false, hop(player, Mth.floor(player.getY()) + 10));
		else decide(player);
	}

	/** The head goes the way they fly, unless the mouse wants to look at something else. */
	private static void turn(LocalPlayer player) {
		if (Math.abs(Mth.wrapDegrees(player.getYRot() - yaw)) > 0.4f) looks = LOOKS;
		if (looks > 0) looks--;
		else if (speed.horizontalDistance() > 0.15) {
			float to = (float) Math.toDegrees(Math.atan2(-speed.x, speed.z));
			player.setYRot(player.getYRot() + Mth.clamp(Mth.wrapDegrees(to - player.getYRot()), -TURN, TURN));
		}
		yaw = player.getYRot();
	}

	// ------------------------------------------------------------------------------------------------ what is seen of it

	private static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (goal == null || mc.player == null) return;
		Assistant who = ClientSettings.get().assistant;
		Component text = Component.translatable("hud.mcu.autopilot", goal.name(), distance(goal.from(mc.player.getX(), mc.player.getZ())));
		int w = mc.font.width(text) + 24, x = (g.guiWidth() - w) / 2, y = g.guiHeight() / 2 - 48;
		Sheet.plate(g, x, y, w, 14, 0xB0111B26, 4, 0);
		StoryHud.arrow(g, x + 9, y + 7, StoryHud.bearing(mc.player, new StoryProgress.Place(goal.world(), goal.x(), goal.z())), who.color);
		g.text(mc.font, text, x + 18, y + 3, Sheet.WHITE, false);
	}
}
