package com.mcumod.core.energy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Carries the ground inwards from the edge of a hole, as a sheet pulled tight over it: level where the edge is level, sloping where it slopes,
 * with no relief of its own. Water comes in from the parts of the edge that are water. Only numbers here: the same hole and the same edge
 * always give the same sheet.
 */
public final class GroundSheet {

	/**
	 * One column of ground.
	 *
	 * @param height of its highest solid block: of the land, or of the bed under water
	 * @param level  of the highest block of water, {@link #DRY} on land
	 * @param look   what it is made of: a small number that means something to whoever asks
	 */
	public record Column(int height, int level, int look) {

		public static final int DRY = Integer.MIN_VALUE;

		public boolean wet() {
			return level != DRY;
		}

		/** Of what one sees from above. */
		public int surface() {
			return wet() ? level : height;
		}
	}

	private static final int[] X = {1, -1, 0, 0}, Z = {0, 0, 1, -1};
	/** Up to where the land feels the water: 0 at its edge, 1 where the edge of the hole is dry. */
	private static final double SHORE = 0.7;

	private final int size;
	private final boolean[] hole;
	private final Column[] edge, out;

	private GroundSheet(int size, boolean[] hole, Column[] edge) {
		this.size = size;
		this.hole = hole;
		this.edge = edge;
		out = new Column[size * size];
	}

	/**
	 * @param size of the square the columns are in, given row after row
	 * @param hole which of them are to be covered; none of those on the border of the square
	 * @param edge what stands in the others; only those next to a hole are looked at, null says nothing
	 * @return the sheet: null out of the holes, and in those with nothing around them
	 */
	public static Column[] spread(int size, boolean[] hole, Column[] edge) {
		GroundSheet sheet = new GroundSheet(size, hole, edge);
		boolean[] seen = new boolean[size * size];
		for (int i = 0; i < seen.length; i++) if (hole[i] && !seen[i]) sheet.cover(i, seen);
		return sheet.out;
	}

	private int beside(int at, int side) {
		int x = at % size + X[side], z = at / size + Z[side];
		return x < 0 || z < 0 || x >= size || z >= size ? -1 : z * size + x;
	}

	private void cover(int from, boolean[] seen) {
		List<Integer> cells = new ArrayList<>(List.of(from)), rim = new ArrayList<>();
		boolean[] rimmed = new boolean[size * size];
		seen[from] = true;
		for (int i = 0; i < cells.size(); i++) for (int side = 0; side < 4; side++) {
			int next = beside(cells.get(i), side);
			if (next < 0) continue;
			if (hole[next]) {
				if (!seen[next]) {
					seen[next] = true;
					cells.add(next);
				}
			} else if (edge[next] != null && !rimmed[next]) {
				rimmed[next] = true;
				rim.add(next);
			}
		}
		if (rim.isEmpty()) return;
		int level = level(rim);
		// Other waters, higher or lower, stop at the edge.
		boolean[] wet = new boolean[size * size];
		boolean any = false;
		for (int at : rim) any |= wet[at] = level != Column.DRY && edge[at].level() == level;
		double[] surface = stretch(cells, rim, at -> edge[at].surface());
		double[] shore = any ? stretch(cells, rim, at -> wet[at] ? 1 : -1) : null;
		double[] bed = any ? stretch(cells, rim, at -> wet[at] ? edge[at].height() : level - 1) : null;
		if (any) for (int at : cells) wet[at] = shore[at] > 0;
		// Water does not stand above what is beside it.
		if (any) for (int at : cells) for (int side = 0; side < 4 && wet[at]; side++) {
			int next = beside(at, side);
			if (next >= 0 && !hole[next] && edge[next] != null && edge[next].surface() < level) wet[at] = false;
		}
		for (int at : cells) {
			// Land runs down to the water, it does not end above it; and on under it, to the bed.
			double near = any ? Math.min(1, Math.abs(shore[at]) / SHORE) : 1, ground = surface[at];
			if (wet[at]) ground = level - 1 - Math.max(0, level - 1 - bed[at]) * near;
			else if (any && shore[at] < 0 && ground > level) ground = level + (ground - level) * near;
			int height = (int) Math.round(ground);
			if (any && !wet[at]) for (int side = 0; side < 4; side++) {
				int next = beside(at, side);
				if (next >= 0 && wet[next]) height = Math.max(height, level);
			}
			out[at] = new Column(height, wet[at] ? level : Column.DRY, look(at, height, wet, rim));
		}
	}

	/** Of the water that is met most often, {@link Column#DRY} if there is none. */
	private int level(List<Integer> rim) {
		int best = Column.DRY, most = 0;
		for (int at : rim) {
			if (!edge[at].wet()) continue;
			int level = edge[at].level(), count = 0;
			for (int other : rim) if (edge[other].level() == level) count++;
			if (count > most || count == most && level > best) {
				best = level;
				most = count;
			}
		}
		return best;
	}

	private interface Given {
		double at(int column);
	}

	/** Each column takes the mean of those around it, until nothing moves. */
	private double[] stretch(List<Integer> cells, List<Integer> rim, Given given) {
		double[] sheet = new double[size * size];
		boolean[] tells = new boolean[size * size];
		double mean = 0;
		for (int at : rim) {
			mean += sheet[at] = given.at(at);
			tells[at] = true;
		}
		mean /= rim.size();
		for (int at : cells) {
			sheet[at] = mean;
			tells[at] = true;
		}
		int[][] beside = new int[cells.size()][];
		for (int i = 0; i < beside.length; i++) {
			int[] found = new int[4];
			int count = 0;
			for (int side = 0; side < 4; side++) {
				int next = beside(cells.get(i), side);
				if (next >= 0 && tells[next]) found[count++] = next;
			}
			beside[i] = Arrays.copyOf(found, count);
		}
		double hurry = 2 / (1 + Math.PI / Math.max(3, Math.sqrt(cells.size())));
		for (int turn = 0; turn < 1500; turn++) {
			double moved = 0;
			for (int i = 0; i < beside.length; i++) {
				if (beside[i].length == 0) continue;
				double sum = 0;
				for (int next : beside[i]) sum += sheet[next];
				int at = cells.get(i);
				double by = hurry * (sum / beside[i].length - sheet[at]);
				sheet[at] += by;
				moved = Math.max(moved, Math.abs(by));
			}
			if (moved < 1.0e-3) break;
		}
		return sheet;
	}

	/** The nearest parts of the edge decide, those at the same height before the others: a beach stays low, snow stays high. */
	private int look(int at, int height, boolean[] wet, List<Integer> rim) {
		int x = at % size, z = at / size, best = -1;
		double most = -1;
		java.util.Map<Integer, Double> votes = new java.util.TreeMap<>();
		for (int pass = 0; pass < 2 && votes.isEmpty(); pass++) for (int other : rim) {
			// If there is no land, or no water, to take after, anything will do.
			if (pass == 0 && wet[other] != wet[at] || pass == 0 && edge[other].wet() != wet[at]) continue;
			double dx = other % size - x, dz = other / size - z, dy = 2 * (edge[other].height() - height), d = dx * dx + dz * dz + (wet[at] ? 0 : dy * dy);
			votes.merge(edge[other].look(), 1 / (d * Math.sqrt(d) + 0.01), Double::sum);
		}
		for (var vote : votes.entrySet()) if (vote.getValue() > most) {
			most = vote.getValue();
			best = vote.getKey();
		}
		return best;
	}
}
