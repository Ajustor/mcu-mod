package com.mcumod.gametest;

import com.mcumod.McuMod;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.util.ReferenceCountUtil;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/**
 * A slow machine and a slow network, on purpose: {@code MCU_ROUGH=<number>}. Ticks and frames that come late, what the server sends that arrives
 * a few ticks after (always in its order), land that takes its time. Nothing here that a player cannot have at home. The number says all of it,
 * tick by tick, in each world of each scene: the same one brings the same trouble back, whatever was played before in the same game.
 */
public final class Rough {

	private static final String ASKED = System.getenv("MCU_ROUGH");
	public static final boolean ON = ASKED != null && !ASKED.isEmpty();
	private static final long SEED = ON ? Long.parseLong(ASKED) : 0;

	/** What a decision is about: two of them at the same tick have nothing to do with each other. */
	private static final int LATE = 1, VERY_LATE = 2, HOW_LATE = 3, STALLS = 4, STALL_AT = 5, STALL_FOR = 6, WAVERS = 7, ASLEEP = 8, ASLEEP_AT = 9, ASLEEP_FOR = 10, PACKETS = 11, LAND = 12;

	/** One of those that count ticks: the server, or the game of a player. */
	private static final class Side {

		private final String name;
		private volatile int world, tick;

		private Side(String name) {
			this.name = name;
		}

		private void enters() {
			world++;
			tick = 0;
		}
	}

	private static final Side SERVER = new Side("server"), GAME = new Side("game of " + System.getenv().getOrDefault("MCU_DUO_ROLE", "Tony"));
	private static final Set<Held> LINES = ConcurrentHashMap.newKeySet();
	private static volatile String scene = "";
	/** Ticks that everything of this scene is late by, and out of ten, how often its land is asleep. */
	private static volatile int far, sleepy;
	private static volatile boolean inWorld;

	/** Of a player where there is no land yet: how often it happened to them, until when it does not come, and whether it still has not. */
	private record Arrival(int world, int times, int until, boolean waits) {
	}

	private static final Map<UUID, Arrival> ARRIVALS = new ConcurrentHashMap<>();

	private Rough() {
	}

	/** By how many ticks the clock of what the server moves may leap in the game of a player: the line wavers, and not at all when it is a good one. */
	static int leap() {
		return ON ? 8 : 0;
	}

	static void begin(String one) {
		if (!ON) return;
		scene = one;
		SERVER.world = GAME.world = 0;
		// The ticks and the worlds are counted from the start again: what was so of the scene before would hold the land of this one.
		ARRIVALS.clear();
		far = below(3, PACKETS, "", 0, 0);
		sleepy = 2 + below(5, LAND, "", 0, 0);
		McuMod.LOGGER.info("[rough] {} with {}: what the server sends comes {} ticks late and more, its land is long to come {} times out of 10", one, SEED, far, sleepy);
	}

	static void server() {
		if (!ON) return;
		ServerLifecycleEvents.SERVER_STARTED.register(server -> SERVER.enters());
		ServerTickEvents.START_SERVER_TICK.register(server -> {
			SERVER.tick++;
			late(SERVER);
		});
	}

	/** At the start of each tick of the game of a player. */
	static void gameLate(boolean there) {
		if (there && !inWorld) GAME.enters();
		inWorld = there;
		if (there) late(GAME);
	}

	/** And at its end: what arrives now is for the next frame. */
	static void gameGoesOn() {
		if (inWorld) GAME.tick++;
		for (Held line : LINES) line.goesOn();
	}

	// ------------------------------------------------------------------------------------------------ what happens when

	/** The same for the same seed, scene, side, world and tick; 0 to n - 1. */
	private static int below(int n, int about, String side, int world, long tick) {
		long h = SEED * 0x9E3779B97F4A7C15L + scene.hashCode() * 0xC2B2AE3D27D4EB4FL + side.hashCode() * 0x165667B19E3779F9L + about * 0xD6E8FEB86659FD93L + world * 0xA0761D6478BD642FL + tick * 0xE7037ED1A0B428DBL;
		h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
		h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
		return (int) Math.floorMod(h ^ h >>> 31, (long) n);
	}

	private static int below(int n, int about, Side side) {
		return below(n, about, side.name, side.world, side.tick);
	}

	/** One tick out of eight is late by a little, one out of a hundred by several ticks. */
	private static void late(Side side) {
		if (below(100, VERY_LATE, side) == 0) LockSupport.parkNanos((150 + below(250, HOW_LATE, side)) * 1_000_000L);
		else if (below(8, LATE, side) == 0) LockSupport.parkNanos((5 + below(35, HOW_LATE, side)) * 1_000_000L);
	}

	/** Ticks until what arrives now is let through. Every two seconds or so there may be a moment when nothing is. */
	private static int away() {
		if (!inWorld) return 0;
		int part = GAME.tick / 40, in = GAME.tick % 40;
		if (below(4, STALLS, GAME.name, GAME.world, part) == 0) {
			int from = below(32, STALL_AT, GAME.name, GAME.world, part), until = from + 3 + below(4, STALL_FOR, GAME.name, GAME.world, part);
			if (in >= from && in < until) return until - in + far;
		}
		return far + (below(5, WAVERS, GAME) == 0 ? 1 : 0);
	}

	/**
	 * Whether the server sends no land to that player at this tick: the computer has not taken in what came before. Now and then for the land
	 * around, and more often when they have just been sent where nothing is there yet: that land has to be made or read first.
	 */
	public static boolean landSleeps(UUID player, boolean inTheVoid) {
		int part = SERVER.tick / 100, in = SERVER.tick % 100, who = player.hashCode() * 31;
		Arrival last = ARRIVALS.get(player);
		if (last == null || last.world != SERVER.world) ARRIVALS.put(player, last = new Arrival(SERVER.world, 0, 0, false));
		if (inTheVoid && !last.waits) {
			int ticks = below(10, ASLEEP, SERVER.name, SERVER.world, who + last.times) < sleepy + 2 ? 10 + below(50, ASLEEP_FOR, SERVER.name, SERVER.world, who + last.times) : 0;
			ARRIVALS.put(player, last = new Arrival(SERVER.world, last.times + 1, SERVER.tick + ticks, true));
		} else if (!inTheVoid && last.waits) ARRIVALS.put(player, last = new Arrival(SERVER.world, last.times, last.until, false));
		if (SERVER.tick < last.until) return true;
		if (below(20, ASLEEP, SERVER.name, SERVER.world, part) >= sleepy) return false;
		int from = below(60, ASLEEP_AT, SERVER.name, SERVER.world, part);
		return in >= from && in < from + 10 + below(30, ASLEEP_FOR, SERVER.name, SERVER.world, part);
	}

	static String told(UUID player) {
		return "the server is at " + SERVER.tick + " of world " + SERVER.world + ", " + ARRIVALS.get(player);
	}

	// ------------------------------------------------------------------------------------------------ the line to the server

	/**
	 * First on the line, before anything is read: all of it comes later, and in the same order. What comes after a change of protocol waits for
	 * it here too, as it does in the line when nobody reads.
	 */
	public static final class Held extends ChannelInboundHandlerAdapter {

		private record Late(Object message, int from) {
		}

		private final Deque<Late> waiting = new ArrayDeque<>();
		private volatile ChannelHandlerContext line;
		/** Ticks of the game since this line is there: those of a world start again. */
		private volatile int now;

		@Override
		public void handlerAdded(ChannelHandlerContext ctx) {
			line = ctx;
			LINES.add(this);
		}

		@Override
		public void handlerRemoved(ChannelHandlerContext ctx) {
			LINES.remove(this);
			for (Late one : waiting) ReferenceCountUtil.release(one.message);
			waiting.clear();
		}

		@Override
		public void channelRead(ChannelHandlerContext ctx, Object message) {
			int away = away();
			if (away == 0 && waiting.isEmpty()) {
				ctx.fireChannelRead(message);
				return;
			}
			int from = now + away;
			if (!waiting.isEmpty()) from = Math.max(from, waiting.getLast().from);
			waiting.add(new Late(message, from));
		}

		@Override
		public void channelInactive(ChannelHandlerContext ctx) {
			through(Integer.MAX_VALUE);
			LINES.remove(this);
			ctx.fireChannelInactive();
		}

		private void goesOn() {
			now++;
			ChannelHandlerContext ctx = line;
			// Waited for: whether it is there at the next frame does not depend on another thread.
			if (ctx != null && ctx.channel().isOpen()) ctx.executor().submit(() -> through(inWorld ? now : Integer.MAX_VALUE)).awaitUninterruptibly(1, TimeUnit.SECONDS);
		}

		private void through(int until) {
			boolean any = false;
			while (!waiting.isEmpty() && waiting.getFirst().from <= until && line.channel().config().isAutoRead()) {
				line.fireChannelRead(waiting.removeFirst().message);
				any = true;
			}
			if (any) line.fireChannelReadComplete();
		}
	}
}
