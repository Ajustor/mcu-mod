package com.mcumod.core.world;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;

/**
 * Where a {@link Place} stands around the spot the world drew for it: there if the land allows it, else on the best land a few dozen
 * blocks around. A height is slow to ask for, so the land is first looked at from afar ({@link Land#about}), then measured in a few
 * points where it looks best. All of it depends on the seed alone.
 */
public final class Site {

	/** How far from the drawn spot it may stand, in blocks. With what is drawn around it, well within the chunks a structure may reach. */
	public static final int FAR = 48;
	/** Between two spots tried or two points measured, between two points looked at from afar, and how many spots are measured before one gives up. */
	private static final int STEP = 8, KNOT = 16, TRIES = 4;
	private static final int SEEN = FAR + Ground.REACH, WIDE = SEEN * 2 / KNOT + 1, KNOTS = Ground.REACH * 2 / STEP + 1;
	/** Measured everywhere that near the middle, one point out of two further. */
	private static final double NEAR = 18;
	/** What the first look may be wrong by, for water. */
	private static final double DOUBT = 1.5;

	/** What is known of the land before it is there. Heights are where feet are. */
	public interface Land {

		/** On top of everything but what grows, water included. */
		int top(int x, int z);

		/** The bottom, where there is water. */
		int floor(int x, int z);

		/** Nearly that, much faster. */
		double about(int x, int z);

		/** Whether that kind of place belongs there. */
		boolean belongs(int x, int y, int z);

		int sea();
	}

	/** @param base where feet are in its middle */
	public record Spot(int x, int z, int base) {
	}

	/** Where its middle may be, so that it never touches the next one of its kind, whatever way both of them move. */
	public record Room(int x0, int z0, int x1, int z1) {

		public static final Room ALL = new Room(Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);

		/** The game draws one in each square of that many chunks, and leaves so many of them free before the next: each side has half of what is left. */
		public static Room of(ChunkPos drawn, int spacing, int separation) {
			if (spacing <= separation) return ALL;
			int spare = Math.max(0, ((separation + 1) * 16 - Ground.REACH * 2 - 1) / 2), wide = (spacing - separation - 1) * 16;
			int x = Math.floorDiv(drawn.x(), spacing) * spacing * 16 + 8, z = Math.floorDiv(drawn.z(), spacing) * spacing * 16 + 8;
			return new Room(x - spare, z - spare, x + wide + spare, z + wide + spare);
		}

		public boolean holds(int x, int z) {
			return x >= x0 && x <= x1 && z >= z0 && z <= z1;
		}
	}

	private record Choice(int dx, int dz, double cost) {
	}

	private final Place place;
	private final Land land;
	private final Room room;
	private final int x, z;
	private final double[] about = new double[WIDE * WIDE];
	private final Map<Long, Integer> heights = new HashMap<>();

	private Site(Place place, Land land, Room room, int x, int z) {
		this.place = place;
		this.room = room;
		this.land = land;
		this.x = x;
		this.z = z;
	}

	/** @return null if nothing around holds it */
	public static Spot find(Place place, Land land, long seed, int x, int z) {
		return find(place, land, Room.ALL, seed, x, z);
	}

	/** @return null if nothing around holds it */
	public static Spot find(Place place, Land land, Room room, long seed, int x, int z) {
		return new Site(place, land, room, x, z).best(new Grain(seed).of(x * 31 + z));
	}

	private Spot best(Grain grain) {
		for (int i = 0; i < about.length; i++) about[i] = land.about(x + i % WIDE * KNOT - SEEN, z + i / WIDE * KNOT - SEEN);
		List<Choice> choices = new ArrayList<>();
		for (int dx = -FAR; dx <= FAR; dx += STEP) for (int dz = -FAR; dz <= FAR; dz += STEP) {
			double away = Math.hypot(dx, dz);
			if (away > FAR || !room.holds(x + dx, z + dz) || !place.wet() && drowned(dx, dz)) continue;
			Ground seen = looks(dx, dz, null);
			// The spot drawn if it seems to do. Else as flat as can be, and not further than it takes.
			choices.add(new Choice(dx, dz, away == 0 && place.suits(seen) ? -1 : cost(seen) + away / 16 + grain.at(dx, dz) * 0.5));
		}
		choices.sort(Comparator.comparingDouble(Choice::cost));
		int tries = 0;
		List<Choice> refused = new ArrayList<>();
		for (Choice one : choices) {
			if (tries == TRIES) break;
			int px = x + one.dx, pz = z + one.dz;
			// What was wrong with a spot is wrong next to it.
			if (refused.stream().anyMatch(other -> Math.hypot(other.dx - one.dx, other.dz - one.dz) <= KNOT)) continue;
			if (!land.belongs(px, (int) Math.round(about(one.dx, one.dz)), pz)) continue;
			tries++;
			Ground ground = place.wet() || isDry(one.dx, one.dz) ? measured(one.dx, one.dz) : null;
			if (ground == null) {
				refused.add(one);
				continue;
			}
			int level = place.wet() ? Math.max(ground.level(12), land.sea()) : ground.level(12);
			if (land.belongs(px, level, pz)) return new Spot(px, pz, level);
		}
		return null;
	}

	/** What makes a land a bad one: what the middle climbs counts more than what is around it. */
	private static double cost(Ground ground) {
		return ground.spread(16) * 1.5 + ground.spread(28) * 0.5;
	}

	private double about(double dx, double dz) {
		double u = Mth.clamp((dx + SEEN) / KNOT, 0, WIDE - 1), v = Mth.clamp((dz + SEEN) / KNOT, 0, WIDE - 1);
		int i = Math.min((int) u, WIDE - 2), j = Math.min((int) v, WIDE - 2);
		return Mth.lerp2(u - i, v - j, about[j * WIDE + i], about[j * WIDE + i + 1], about[(j + 1) * WIDE + i], about[(j + 1) * WIDE + i + 1]);
	}

	/** @param off what the first look was wrong by in the points measured, null for the first look itself */
	private Ground looks(int dx, int dz, double[] off) {
		return Ground.measure((gx, gz) -> (int) Math.round(about(dx + gx, dz + gz) + (off == null ? 0 : between(off, gx, gz))), Ground.Cover.GRASS);
	}

	private static double between(double[] off, int gx, int gz) {
		double u = (gx + Ground.REACH) / (double) STEP, v = (gz + Ground.REACH) / (double) STEP;
		int i = Math.min((int) u, KNOTS - 2), j = Math.min((int) v, KNOTS - 2);
		return Mth.lerp2(u - i, v - j, off[j * KNOTS + i], off[j * KNOTS + i + 1], off[(j + 1) * KNOTS + i], off[(j + 1) * KNOTS + i + 1]);
	}

	/** First in a few points, then in all it takes. @return null if the place would not hold */
	private Ground measured(int dx, int dz) {
		Ground few = looks(dx, dz, off(dx, dz, (gx, gz) -> Math.abs(gx) + Math.abs(gz) == KNOT || gx == 0 && gz == 0));
		if (!place.suits(few)) return null;
		Ground all = looks(dx, dz, off(dx, dz, (gx, gz) -> Math.hypot(gx, gz) <= NEAR || gx % KNOT == 0 && gz % KNOT == 0 && Math.hypot(gx, gz) <= Ground.REACH));
		return place.suits(all) ? all : null;
	}

	private interface Asked {
		boolean at(int gx, int gz);
	}

	/** Measured where it is asked; what is between or further takes after what is around it. */
	private double[] off(int dx, int dz, Asked asked) {
		double[] off = new double[KNOTS * KNOTS];
		Arrays.fill(off, Double.NaN);
		for (int i = 0; i < off.length; i++) {
			int gx = i % KNOTS * STEP - Ground.REACH, gz = i / KNOTS * STEP - Ground.REACH;
			if (asked.at(gx, gz)) off[i] = height(dx + gx, dz + gz) - about(dx + gx, dz + gz);
		}
		for (boolean missing = true; missing; ) {
			missing = false;
			double[] known = off.clone();
			for (int i = 0; i < off.length; i++) {
				if (!Double.isNaN(known[i])) continue;
				double sum = 0;
				int around = 0;
				for (int j = -1; j <= 1; j++) for (int k = -1; k <= 1; k++) {
					int a = i % KNOTS + j, b = i / KNOTS + k;
					if (a < 0 || b < 0 || a >= KNOTS || b >= KNOTS || Double.isNaN(known[b * KNOTS + a])) continue;
					sum += known[b * KNOTS + a];
					around++;
				}
				if (around > 0) off[i] = sum / around;
				else missing = true;
			}
		}
		return off;
	}

	private int height(int dx, int dz) {
		return heights.computeIfAbsent((long) dx << 32 | dz & 0xFFFFFFFFL, k -> place.wet() ? land.floor(x + dx, z + dz) : land.top(x + dx, z + dz));
	}

	/** From afar: where it must be dry, something is clearly under the sea. */
	private boolean drowned(int dx, int dz) {
		int dry = place.dry();
		for (int gx = -dry / STEP * STEP; gx <= dry; gx += STEP) for (int gz = -dry / STEP * STEP; gz <= dry; gz += STEP) if (Math.hypot(gx, gz) <= dry && about(dx + gx, dz + gz) < land.sea() - 1 - DOUBT) return true;
		return false;
	}

	/** Asked for only where the land is no higher than the sea. */
	private boolean isDry(int dx, int dz) {
		int dry = place.dry();
		if (land.floor(x + dx, z + dz) != height(dx, dz)) return false;
		for (int gx = -dry / STEP * STEP; gx <= dry; gx += STEP) for (int gz = -dry / STEP * STEP; gz <= dry; gz += STEP) {
			if (Math.hypot(gx, gz) > dry || land.about(x + dx + gx, z + dz + gz) > land.sea() + DOUBT) continue;
			if (height(dx + gx, dz + gz) <= land.sea() && land.floor(x + dx + gx, z + dz + gz) != height(dx + gx, dz + gz)) return false;
		}
		return true;
	}
}
