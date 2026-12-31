package com.mcumod.assistant.travel;

import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;

/** Finds a way through the air, block by block, a little at a time: the game never waits for it. No Minecraft here. */
public final class AirSearch {

	/** Whether somebody can be there, feet in the middle of the bottom of that block. */
	public interface Grid {
		int SHUT = 0, TIGHT = 1, ROOMY = 2;

		int at(int x, int y, int z);
	}

	/** Where to. */
	public interface Goal {
		boolean isReached(int x, int y, int z);

		/** Blocks there are left at the least. */
		double left(int x, int y, int z);
	}

	public record Cell(int x, int y, int z) {
		public double from(Cell other) {
			return Math.sqrt((double) (x - other.x) * (x - other.x) + (y - other.y) * (y - other.y) + (z - other.z) * (z - other.z));
		}
	}

	public enum State {
		SEARCHING, FOUND,
		/** Not all the way, but nearer than now. */
		PARTLY,
		NONE
	}

	private record Open(long cell, double cost, double sum) {
	}

	/** A little greedy: any good way will do, the very best takes much longer to find. */
	private static final double GREED = 1.3;
	/** Squeezing through costs more than going around. */
	private static final double SQUEEZE = 3;
	/** Of the way already there, for a part of it to be worth flying. */
	private static final double WORTH = 3;

	private final Grid grid;
	private final Goal goal;
	private final int most;
	private final long start;
	private final PriorityQueue<Open> open = new PriorityQueue<>((a, b) -> Double.compare(a.sum, b.sum));
	private final Long2DoubleOpenHashMap costs = new Long2DoubleOpenHashMap();
	private final Long2LongOpenHashMap from = new Long2LongOpenHashMap();
	private final LongOpenHashSet done = new LongOpenHashSet();
	private final double whole;
	private long best;
	private double nearest;
	private State state = State.SEARCHING;

	/** @param most blocks to look at before giving up */
	public AirSearch(Grid grid, Cell start, Goal goal, int most) {
		this.grid = grid;
		this.goal = goal;
		this.most = most;
		this.start = best = pack(start.x, start.y, start.z);
		costs.defaultReturnValue(Double.MAX_VALUE);
		costs.put(this.start, 0);
		whole = nearest = goal.left(start.x, start.y, start.z);
		open.add(new Open(this.start, 0, whole));
	}

	public State state() {
		return state;
	}

	/** Goes on for that many blocks at the most. */
	public State step(int blocks) {
		for (int i = 0; i < blocks && state == State.SEARCHING; i++) {
			Open now = open.poll();
			if (now == null || done.size() >= most) {
				state = whole - nearest > WORTH ? State.PARTLY : State.NONE;
				break;
			}
			if (!done.add(now.cell)) {
				i--;
				continue;
			}
			int x = x(now.cell), y = y(now.cell), z = z(now.cell);
			double left = goal.left(x, y, z);
			if (left < nearest) {
				nearest = left;
				best = now.cell;
			}
			if (goal.isReached(x, y, z)) {
				best = now.cell;
				state = State.FOUND;
				break;
			}
			for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
				if (dx == 0 && dy == 0 && dz == 0) continue;
				long next = pack(x + dx, y + dy, z + dz);
				if (done.contains(next)) continue;
				int room = room(x, y, z, dx, dy, dz);
				if (room == Grid.SHUT) continue;
				double cost = now.cost + Math.sqrt(dx * dx + dy * dy + dz * dz) * (room == Grid.TIGHT ? SQUEEZE : 1);
				if (cost >= costs.get(next)) continue;
				costs.put(next, cost);
				from.put(next, now.cell);
				open.add(new Open(next, cost, cost + GREED * goal.left(x + dx, y + dy, z + dz)));
			}
		}
		return state;
	}

	/** Of a step to a block next to it: every block on the way counts, no corner is cut. */
	private int room(int x, int y, int z, int dx, int dy, int dz) {
		int least = Grid.ROOMY;
		for (int i = 1; i < 8; i++) {
			if ((i & 1) != 0 && dx == 0 || (i & 2) != 0 && dy == 0 || (i & 4) != 0 && dz == 0) continue;
			least = Math.min(least, grid.at(x + ((i & 1) != 0 ? dx : 0), y + ((i & 2) != 0 ? dy : 0), z + ((i & 4) != 0 ? dz : 0)));
			if (least == Grid.SHUT) break;
		}
		return least;
	}

	/** From where it began to the end, or to the nearest it came; without the points that a straight line makes useless. */
	public List<Cell> path() {
		List<Cell> all = new ArrayList<>();
		for (long at = best; ; at = from.get(at)) {
			all.add(new Cell(x(at), y(at), z(at)));
			if (at == start) break;
		}
		Collections.reverse(all);
		return straight(grid, all);
	}

	/** Each point is as far along as can be seen from the one before. */
	static List<Cell> straight(Grid grid, List<Cell> path) {
		List<Cell> kept = new ArrayList<>();
		kept.add(path.getFirst());
		for (int at = 0; at < path.size() - 1; ) {
			int next = at + 1;
			// Not all the way at once: the far end of a long bend may be seen where its middle is not.
			for (int far = at + 2; far < path.size() && isClear(grid, path.get(at), path.get(far)); far++) next = far;
			kept.add(path.get(next));
			at = next;
		}
		return kept;
	}

	/** With room all along, or in one line through a narrow place. */
	static boolean isClear(Grid grid, Cell a, Cell b) {
		double length = a.from(b);
		boolean along = (a.x == b.x ? 1 : 0) + (a.y == b.y ? 1 : 0) + (a.z == b.z ? 1 : 0) == 2;
		int steps = Math.max(1, (int) Math.ceil(length * 2));
		for (int i = 0; i <= steps; i++) {
			double t = i / (double) steps;
			int room = grid.at((int) Math.round(a.x + t * (b.x - a.x)), (int) Math.round(a.y + t * (b.y - a.y)), (int) Math.round(a.z + t * (b.z - a.z)));
			if (room == Grid.SHUT || room == Grid.TIGHT && !along) return false;
		}
		return true;
	}

	// 26 bits each way and 12 up and down, as the game does.

	private static long pack(int x, int y, int z) {
		return (x & 0x3FFFFFFL) << 38 | (z & 0x3FFFFFFL) << 12 | y & 0xFFFL;
	}

	private static int x(long cell) {
		return (int) (cell >> 38);
	}

	private static int y(long cell) {
		return (int) (cell << 52 >> 52);
	}

	private static int z(long cell) {
		return (int) (cell << 26 >> 38);
	}
}
