package com.mcumod.phases.phase3.morag;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * How one goes from one place of the temple to another, and out to the ships: further than any creature finds its way by itself. No game
 * class here. Those who take it walk under water as well, only slower: a wet way is worth it when it is much shorter.
 */
public final class TempleWays {

	private static final int LOW = Tide.LOW, DRY = Tide.HIGH + 1, SHORE = MoragLand.SHORE;
	private static final double WET = 2.5;

	/** Where one's feet are. Outside: under the sky, where nobody of the temple is. */
	public enum Place {
		ORB(0, DRY, -69), INNER(0, DRY, -64), FIELD(0, DRY, -57), HALL(0, DRY, -50), HALL_SOUTH(0, DRY, -44), STAIR_FOOT(0, LOW, -27), CORRIDOR(0, LOW, -18), GATE(0, LOW, -5),
		CAUSEWAY(0, LOW, 9, true), MIDDLE(0, LOW, 28, true), STEPS_FOOT(0, LOW, 49, true), STEPS(0, SHORE, 68, true), LANDING(0, SHORE, 86, true),
		CAMP(-14, DRY, -49), GALLERY(-15, DRY, -42), CISTERN_TOP(-15, DRY, -27), CISTERN(-11, LOW, -18), CRYPT(8, LOW, -18), STONE_ROOM(13, DRY, -52),
		WAY_OUT(11, DRY, -45), INSIDE(20, DRY, -45), TUNNEL(26, DRY, -45), DOOR(40, SHORE, -44, true), CORNER(43, SHORE, -39, true), SHORE_NORTH(44, SHORE, -27, true), SHORE_1(39, SHORE, -12, true),
		SHORE_2(36, SHORE, 2, true), SHORE_3(36, SHORE, 16, true), SHORE_4(36, SHORE, 30, true), SHORE_5(33, SHORE, 48, true), SHORE_6(24, SHORE, 63, true), SHORE_SOUTH(13, SHORE, 74, true);

		public final int x, y, z;
		public final boolean outside;
		private final List<Place> next = new ArrayList<>();

		Place(int x, int y, int z) {
			this(x, y, z, false);
		}

		Place(int x, int y, int z, boolean outside) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.outside = outside;
		}

		public double away(double px, double py, double pz) {
			return Math.sqrt((x + 0.5 - px) * (x + 0.5 - px) + 16 * (y - py) * (y - py) + (z + 0.5 - pz) * (z + 0.5 - pz));
		}

		public List<Place> next() {
			return List.copyOf(next);
		}

		/** Under the sea when its surface is that high. */
		public boolean isWet(int surface) {
			return y < surface;
		}
	}

	static {
		way(Place.ORB, Place.INNER, Place.FIELD, Place.HALL, Place.HALL_SOUTH, Place.STAIR_FOOT, Place.CORRIDOR, Place.GATE, Place.CAUSEWAY, Place.MIDDLE, Place.STEPS_FOOT, Place.STEPS, Place.LANDING);
		way(Place.HALL, Place.CAMP, Place.GALLERY, Place.CISTERN_TOP, Place.CISTERN, Place.CORRIDOR, Place.CRYPT);
		way(Place.HALL, Place.STONE_ROOM);
		way(Place.HALL_SOUTH, Place.WAY_OUT, Place.INSIDE, Place.TUNNEL, Place.DOOR, Place.CORNER, Place.SHORE_NORTH, Place.SHORE_1, Place.SHORE_2, Place.SHORE_3, Place.SHORE_4, Place.SHORE_5, Place.SHORE_6, Place.SHORE_SOUTH,
				Place.LANDING);
		way(Place.HALL, Place.WAY_OUT);
	}

	private TempleWays() {
	}

	private static void way(Place... all) {
		for (int i = 0; i + 1 < all.length; i++) {
			all[i].next.add(all[i + 1]);
			all[i + 1].next.add(all[i]);
		}
	}

	/** Whether a field of light may shut the way between these two. */
	public static boolean isShut(Place one, Place other) {
		return one == Place.INNER && other == Place.FIELD || one == Place.FIELD && other == Place.INNER || one == Place.INSIDE && other == Place.TUNNEL || one == Place.TUNNEL && other == Place.INSIDE;
	}

	/** The nearest of them; neither the two storeys, nor both sides of a wall are taken for one another. */
	public static Place near(double x, double y, double z) {
		int room = room(x, y, z);
		return Arrays.stream(Place.values()).filter(p -> room(p.x + 0.5, p.y, p.z + 0.5) == room).min(Comparator.comparingDouble(p -> p.away(x, y, z))).orElseThrow();
	}

	/** Outside, in the camp and its gallery to the west, or in the rest of the temple. */
	private static int room(double x, double y, double z) {
		if (z > -3.5 || x > 33) return 0;
		return x < -9 && y > Tide.HIGH - 4 ? 1 : 2;
	}

	private static double length(Place one, Place other, int surface) {
		double flat = Math.hypot(one.x - other.x, one.z - other.z);
		return (flat + Math.abs(one.y - other.y)) * (one.isWet(surface) || other.isWet(surface) ? WET : 1);
	}

	/** From one to the other, both of them in it. @param surface first height above the water */
	public static List<Place> way(Place from, Place to, int surface) {
		double[] far = far(to, surface);
		List<Place> way = new ArrayList<>(List.of(from));
		while (way.getLast() != to) {
			Place at = way.getLast();
			way.add(at.next.stream().min(Comparator.comparingDouble(p -> far[p.ordinal()] + length(at, p, surface))).orElseThrow());
		}
		return way;
	}

	/** How far each of them is from that one. */
	public static double[] far(Place to, int surface) {
		double[] far = new double[Place.values().length];
		Arrays.fill(far, Double.MAX_VALUE);
		far[to.ordinal()] = 0;
		ArrayDeque<Place> next = new ArrayDeque<>(List.of(to));
		while (!next.isEmpty()) {
			Place at = next.poll();
			for (Place one : at.next) {
				double way = far[at.ordinal()] + length(at, one, surface);
				if (way >= far[one.ordinal()]) continue;
				far[one.ordinal()] = way;
				next.add(one);
			}
		}
		return far;
	}

	/** Where to go now, on the way there from here; null once there is nothing between the two. */
	public static Place onTheWay(double x, double y, double z, Place to, int surface) {
		Place here = near(x, y, z);
		if (here == to) return null;
		Place then = way(here, to, surface).get(1);
		// Already past it, or right on it.
		boolean past = then.away(x, y, z) < then.away(here.x + 0.5, here.y, here.z + 0.5) - 1;
		return here.away(x, y, z) < 3 || past ? then : here;
	}
}
