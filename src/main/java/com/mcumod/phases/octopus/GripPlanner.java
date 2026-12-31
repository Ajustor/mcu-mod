package com.mcumod.phases.octopus;

import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * Where the claws hold on to when they hold the wall, or carry their wearer over the ground: real places, kept for as long as they are within
 * reach, then left one after the other for the next. It asks the world very little: a few lines when a claw has to go, and now and then
 * whether what it holds is still there. No Minecraft types, unit-tested.
 */
public final class GripPlanner {

	/** What there is on a line, from one end: the first surface, or null. */
	public interface Probe {
		Spot find(double x0, double y0, double z0, double x1, double y1, double z1);
	}

	/** A place on a surface, and which way that looks. */
	public record Spot(double x, double y, double z, float nx, float ny, float nz) {

		double from(double px, double py, double pz) {
			return Math.sqrt((x - px) * (x - px) + (y - py) * (y - py) + (z - pz) * (z - pz));
		}
	}

	/** Blocks around the body, across then along, where a claw would like to be; and the same when they carry. */
	private static final double ACROSS = 1.35, OVER = 1.05, UNDER = -1.0, BESIDE = 1.2, AHEAD = 0.95;
	/** A claw goes when it is that far from where it would like to be; and what an arm can hold at most, and at least. */
	private static final double STRIDE = 0.8, FURTHEST = ArmChain.LENGTH * BodyFrame.PIXEL * 0.93, NEAREST = 0.45, APART = 0.45;
	/** What each block over the ground, from the second one on, adds to how wide they stand, to how far a claw is left behind before it goes, and to how many ticks ahead of the body it is put down. */
	private static final double WIDER = 0.24, LONGER = 0.11, SOONER = 0.5;
	/** How much of an arm longer than at rest is used, and how far one may be left behind, waiting for its turn. */
	private static final double USED = 0.95, LATE = 4;
	/** Ticks: between two that leave, before an arm that found nothing looks again, between two looks at what they hold. */
	private static final int NEXT = 4, AGAIN = 6, LOOKS = 10;
	/** Blocks at once that nobody walks: they are somewhere else, or all of a second comes late over a bad line. */
	private static final double LEAP = 4;
	/** How far a wall is looked for, unless told otherwise: see {@link #farthest}. */
	static final double WALL = 2.6;
	/** Other places to try, as shares of the way: across, along. */
	private static final double[][] ELSE = {{1, 1}, {0.75, 0.7}, {1.15, 0.45}, {0.45, 1}, {0.4, 0.4}, {1.2, 1.15}, {0.7, 0}, {0.1, 1.2}};

	private final Spot[] spots = new Spot[ArmChain.ARMS];
	/** When each left for what it holds, gets there, and last found nothing. */
	private final long[] since = new long[ArmChain.ARMS], lands = new long[ArmChain.ARMS], tried = new long[ArmChain.ARMS];
	private final BodyFrame frame = new BodyFrame();
	private final Vector3f socket = new Vector3f(), right = new Vector3f(), ahead = new Vector3f();
	private final Vector3d root = new Vector3d(), wish = new Vector3d();
	/** Out of the surface they hold on to, along it across the body, along it upwards; and how far it is. */
	private final Vector3f normal = new Vector3f(), across = new Vector3f(), along = new Vector3f();
	private double away;
	/** How high the body is over what it stands on, when it is carried, less the first block: up to there the arms are as long as ever. */
	private double high;
	private boolean wall;
	/** How far a wall is looked for. The arms have to be long enough: see {@link #holding}. */
	public double farthest = WALL;
	private double x, y, z;
	private float vx, vy, vz;
	private long now = Long.MIN_VALUE / 2, left = Long.MIN_VALUE / 2, looked = Long.MIN_VALUE / 2;

	/** How long the arms have to be for feet that many blocks over the ground, in pixels: to stand wide, and to walk. No higher than about 16. */
	public static float length(double height) {
		if (height <= 1) return ArmChain.LENGTH; // folded legs
		double down = height + 1.3, more = height - 1, aside = BESIDE + WIDER * more, behind = AHEAD + WIDER * more + STRIDE + LONGER * more + LATE;
		return (float) Math.clamp(Math.sqrt(down * down + aside * aside + behind * behind) / USED / BodyFrame.PIXEL, ArmChain.LENGTH, ArmChain.LONGEST);
	}

	/** How long the arms have to be to hold a wall that far from the chest, in pixels. */
	public static float holding(double blocks) {
		return blocks <= WALL ? ArmChain.LENGTH : (float) (Math.sqrt(blocks * blocks + ACROSS * ACROSS + OVER * OVER) / USED / BodyFrame.PIXEL);
	}

	/** In blocks. */
	private static double reach(ArmBody body) {
		return (body.length <= ArmChain.LENGTH ? FURTHEST : body.length * BodyFrame.PIXEL * USED) * body.scale;
	}

	/** What that arm holds, or null. */
	public Spot spot(int arm) {
		return spots[arm];
	}

	/** When it left for it. */
	public long since(int arm) {
		return since[arm];
	}

	public void forget() {
		for (int i = 0; i < spots.length; i++) {
			spots[i] = null;
			tried[i] = Long.MIN_VALUE / 2;
		}
		wall = false;
		high = 0;
		now = left = looked = Long.MIN_VALUE / 2;
	}

	/**
	 * Once a tick.
	 *
	 * @param modes for each arm {@link ArmMode#HOLD} or {@link ArmMode#CARRY}; anything else is none of its business
	 * @return whether any of them goes somewhere else
	 */
	public boolean tick(ArmBody body, ArmMode[] modes, long time, Probe probe) {
		boolean unseen = time - now > 5, fresh = unseen || Math.abs(body.x - x) + Math.abs(body.y - y) + Math.abs(body.z - z) > LEAP;
		if (unseen) forget();
		vx = fresh ? 0 : vx + ((float) (body.x - x) - vx) * 0.35f;
		vy = fresh ? 0 : vy + ((float) (body.y - y) - vy) * 0.35f;
		vz = fresh ? 0 : vz + ((float) (body.z - z) - vz) * 0.35f;
		x = body.x;
		y = body.y;
		z = body.z;
		now = time;
		frame.set(x, y, z, body.yaw, body.scale, false);
		frame.turnToWorld(-1f, 0f, 0f, right);
		frame.turnToWorld(0f, 0f, -1f, ahead);
		boolean holds = false, changed = fresh && !unseen && leapt(body);
		double under = 0;
		int stand = 0;
		for (int i = 0; i < ArmChain.ARMS; i++) {
			holds |= modes[i] == ArmMode.HOLD;
			if (modes[i] == ArmMode.CARRY && spots[i] != null) {
				under += spots[i].y;
				stand++;
			}
			if (modes[i].isPlanted() || spots[i] == null) continue;
			spots[i] = null;
			changed = true;
		}
		if (stand > 0) high = Math.max(0, (y - under / stand) / body.scale - 1);
		if (holds && (!wall || time - looked >= LOOKS / 2)) wall(body, probe);
		if (time % LOOKS == 0) changed |= gone(probe);
		int flying = 0, worst = -1;
		double most = 0;
		for (int i = 0; i < ArmChain.ARMS; i++) if (spots[i] != null && time < lands[i]) flying++;
		for (int i = 0; i < ArmChain.ARMS; i++) {
			if (!modes[i].isPlanted() || spots[i] != null && time < lands[i] || time - tried[i] < AGAIN) continue;
			root(i, body);
			double reach = reach(body), off = 100;
			if (spots[i] != null) {
				wish(i, modes[i], body.scale, 0, 1, 1);
				double far = spots[i].from(root.x, root.y, root.z);
				off = far > reach ? 50 + far : spots[i].from(wish.x, wish.y, wish.z) / body.scale;
				if (off < STRIDE + (modes[i] == ArmMode.CARRY ? LONGER * high : 0)) continue;
			}
			if (off > most) {
				most = off;
				worst = i;
			}
		}
		if (worst < 0 || flying >= 2 || time - left < (most >= 50 ? 1 : NEXT)) return changed;
		root(worst, body);
		Spot next = look(worst, modes[worst], body, stand > 0, probe);
		if (next == null) {
			tried[worst] = time;
			if (most < 50 || spots[worst] == null) return changed;
			spots[worst] = null; // too far to be held any longer
			return true;
		}
		lands[worst] = time + (spots[worst] == null ? Math.max(ArmMotion.NEAR, ArmMotion.flight(next.from(root.x, root.y, root.z) + 1.5)) : ArmMotion.flight(next.from(spots[worst].x, spots[worst].y, spots[worst].z))); // from wherever it hangs
		spots[worst] = next;
		since[worst] = left = time;
		return true;
	}

	/** Only what is out of reach is let go: all four at once, and nothing would carry them. */
	private boolean leapt(ArmBody body) {
		double reach = reach(body);
		boolean any = false;
		for (int i = 0; i < spots.length; i++) {
			tried[i] = Long.MIN_VALUE / 2;
			root(i, body);
			if (spots[i] == null || spots[i].from(root.x, root.y, root.z) <= reach) continue;
			spots[i] = null;
			any = true;
		}
		wall = false;
		left = Long.MIN_VALUE / 2;
		return any;
	}

	/** Their socket, in the world. */
	private void root(int arm, ArmBody body) {
		frame.toWorld(ArmChain.socket(arm, body.depth, socket), root);
	}

	/** The nearest surface around, and which way is up on it. */
	private void wall(ArmBody body, Probe probe) {
		looked = now;
		double cy = y + 1.1 * body.scale, best = Double.MAX_VALUE;
		Spot found = null;
		for (int i = 0; i < 9; i++) {
			double angle = i * Math.PI / 4, far = farthest * body.scale, dx = i == 8 ? 0 : ahead.x * Math.cos(angle) + right.x * Math.sin(angle), dz = i == 8 ? 0 : ahead.z * Math.cos(angle) + right.z * Math.sin(angle);
			Spot spot = probe.find(x, cy, z, x + dx * far, i == 8 ? cy + far : cy, z + dz * far);
			if (spot == null) continue;
			double depth = Math.abs((spot.x - x) * spot.nx + (spot.y - cy) * spot.ny + (spot.z - z) * spot.nz) + (i == 8 ? 0.6 : 0);
			// The one it is on already, unless another is much closer.
			if (wall && spot.nx * normal.x + spot.ny * normal.y + spot.nz * normal.z > 0.9f) depth -= 0.4;
			if (depth < best) {
				best = depth;
				found = spot;
			}
		}
		if (found == null) {
			wall = false;
			return;
		}
		normal.set(found.nx, found.ny, found.nz);
		away = Math.abs((found.x - x) * found.nx + (found.y - cy) * found.ny + (found.z - z) * found.nz);
		if (Math.abs(normal.y) > 0.7f) along.set(ahead);
		else along.set(0f, 1f, 0f);
		along.sub(normal.x * along.dot(normal), normal.y * along.dot(normal), normal.z * along.dot(normal)).normalize();
		float side = across.dot(right);
		across.set(along).cross(normal);
		// The arms of the right on the right: which side that is does not matter much for somebody who stands sideways.
		if (across.dot(right) < (wall && Math.abs(across.dot(right)) < 0.25f ? (side < 0 ? 2f : -2f) : 0f)) across.negate();
		wall = true;
	}

	/** Where that arm would like its claw to be. */
	private void wish(int arm, ArmMode mode, float scale, double leads, double wide, double tall) {
		int side = -ArmChain.side(arm); // to the right, for the right ones
		boolean upper = ArmChain.isUpper(arm);
		double own = 0.14 * (arm - 1.5);
		if (mode == ArmMode.CARRY) {
			double wider = WIDER * high, a = side * (BESIDE + wider) * wide * scale, b = ((upper ? 1 : -1) * (AHEAD + wider) * tall + own) * scale;
			Spot held = spots[arm];
			if (leads > 0) leads += SOONER * high;
			wish.set(x + right.x * a + ahead.x * b + vx * leads, held == null ? y : held.y, z + right.z * a + ahead.z * b + vz * leads);
			return;
		}
		double a = (side * ACROSS + own) * wide * scale, b = ((upper ? OVER : UNDER) * tall + own * side) * scale, cy = y + 1.1 * scale, tangent = vx * normal.x + vy * normal.y + vz * normal.z;
		wish.set(x - normal.x * away + across.x * a + along.x * b + (vx - normal.x * tangent) * leads, cy - normal.y * away + across.y * a + along.y * b + (vy - normal.y * tangent) * leads,
				z - normal.z * away + across.z * a + along.z * b + (vz - normal.z * tangent) * leads);
	}

	/** @param stands whether others hold something: how high that is, is known */
	private Spot look(int arm, ArmMode mode, ArmBody body, boolean stands, Probe probe) {
		if (mode == ArmMode.HOLD && !wall) return null;
		float scale = body.scale;
		double cy = y + 1.1 * scale, reach = reach(body), down = Math.max(3.4 * scale, reach);
		if (mode == ArmMode.CARRY && !stands) {
			Spot ground = probe.find(x, y + 1.0 * scale, z, x, y - down, z);
			high = ground == null ? 0 : Math.max(0, (y - ground.y) / scale - 1);
		}
		for (double[] share : ELSE) {
			wish(arm, mode, scale, 6, share[0], share[1]);
			Spot spot;
			if (mode == ArmMode.CARRY) spot = probe.find(wish.x, y + 1.0 * scale, wish.z, wish.x, y - down, wish.z);
			else spot = probe.find(x, cy, z, x + (wish.x - x) * 1.3, cy + (wish.y - cy) * 1.3, z + (wish.z - z) * 1.3);
			if (spot != null && fits(arm, spot, reach, scale)) return spot;
		}
		return null;
	}

	private boolean fits(int arm, Spot spot, double reach, float scale) {
		double far = spot.from(root.x, root.y, root.z);
		if (far > reach || far < NEAREST * scale) return false;
		for (int i = 0; i < spots.length; i++) if (i != arm && spots[i] != null && spots[i].from(spot.x, spot.y, spot.z) < APART * scale) return false;
		return true;
	}

	/** Somebody broke what a claw was on. */
	private boolean gone(Probe probe) {
		boolean any = false;
		for (int i = 0; i < spots.length; i++) {
			Spot s = spots[i];
			if (s == null || probe.find(s.x + s.nx * 0.1, s.y + s.ny * 0.1, s.z + s.nz * 0.1, s.x - s.nx * 0.1, s.y - s.ny * 0.1, s.z - s.nz * 0.1) != null) continue;
			spots[i] = null;
			any = true;
		}
		return any;
	}
}
