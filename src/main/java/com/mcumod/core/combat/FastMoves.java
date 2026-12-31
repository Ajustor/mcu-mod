package com.mcumod.core.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;

/**
 * How far a player may be from where the last tick of the server left them. The game lets one go 10 blocks as soon as it hears of more than five
 * moves at once: a server a third of a second late took whoever swings from a web for a cheat, and pulled them back. Whoever goes faster than on
 * foot by a power of ours may go as far as it takes them in as many moves, and no further. Walls are looked at apart, as for anybody.
 */
public final class FastMoves {

	/** Blocks a tick at the most of what a power gives them now, 0 when it gives nothing. */
	@FunctionalInterface
	public interface Pace {
		double of(ServerPlayer player);
	}

	/** Moves that count, at most: a second. */
	public static final int LATEST = 20;
	/** What is said of a move and what it is are not quite the same. */
	static final double MARGIN = 1.15;
	/** Moves after which the game no longer counts them, but allows as much as for one. */
	private static final int COUNTED = 5;
	private static final List<Pace> PACES = new ArrayList<>();

	private record Thrown(double pace, int since) {
	}

	/** Those the server itself has sent flying, and how fast. A light blow in the middle of a leap does not make one forget the leap. */
	private static final Map<ServerPlayer, List<Thrown>> THROWN = new WeakHashMap<>();

	private FastMoves() {
	}

	public static void register(Pace pace) {
		PACES.add(pace);
	}

	/** By a leap, a dash or a blow: their game has just been told the speed they have now. The air takes it back within a second. */
	public static void thrown(ServerPlayer player) {
		Thrown now = new Thrown(player.getDeltaMovement().length(), player.tickCount);
		List<Thrown> all = THROWN.computeIfAbsent(player, p -> new ArrayList<>());
		all.removeIf(one -> one.pace <= now.pace || !lasts(one, player.tickCount));
		all.add(now);
	}

	/**
	 * @param heard how many moves of theirs this tick, this one included
	 * @param usual what the game would allow, for each move it counts: square blocks
	 */
	public static float limit(ServerPlayer player, int heard, float usual) {
		double pace = 0;
		for (Thrown one : THROWN.getOrDefault(player, List.of())) if (lasts(one, player.tickCount)) pace = Math.max(pace, one.pace);
		for (Pace one : PACES) pace = Math.max(pace, one.of(player));
		return limit(pace, heard, usual);
	}

	private static boolean lasts(Thrown one, int now) {
		return now >= one.since && now <= one.since + LATEST;
	}

	static float limit(double pace, int heard, float usual) {
		double far = pace * MARGIN * Math.min(heard, LATEST);
		return (float) Math.max(usual, far * far / (heard > COUNTED ? 1 : Math.max(1, heard)));
	}
}
