package com.mcumod.core.suit;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * How an empty suit, or one part of it, goes through the air: where it is and how it holds itself at any instant, between two ticks too. Both
 * sides follow the same path, so that nothing but the {@link Plan} has to be sent. No world here, unit-tested.
 */
public final class SuitMotion {

	/** Ticks a suit takes from the sky to the ground, then until it stands as if it had always been there: the end is only waiting. */
	public static final int APPROACH = 42, SETTLE = 16, STILL = 4, DESCENT = APPROACH + SETTLE + STILL;
	/** Ticks the holders of a station take to let go; that the knees bend; until it is out of sight. */
	public static final int HOLDERS = 8, CROUCH = 6, GONE = 70;
	/** Ticks of a part in front of its place, about to lock. */
	public static final int LOCK = 5;
	/** How far in front. */
	private static final double GAP = 0.4;
	/** Ticks to join a new path from where it was. */
	private static final int JOIN = 16;

	/**
	 * @param at     the feet of a suit, the middle of a part
	 * @param lean   degrees forward, around the waist or around that middle
	 * @param air    0 as it stands, or in its place; 1 in the air
	 * @param crouch how far the knees are bent, 0 to 1
	 * @param kick   legs forward, in radians
	 * @param open   arms away from the body, in radians
	 * @param thrust of the repulsors, 0 to 1
	 */
	public record Frame(Vec3 at, float yaw, float lean, float roll, float air, float crouch, float kick, float open, float thrust) {

		public static Frame still(Vec3 at, float yaw) {
			return new Frame(at, yaw, 0, 0, 0, 0, 0, 0, 0);
		}
	}

	public enum Kind {
		/** Takes off, and is soon gone. */
		RISE,
		/** Comes in from the sky and lands. */
		DESCEND,
		/** A part that goes from one place to another, and locks in there. */
		GLIDE
	}

	/**
	 * @param whole  a suit, not a part of it
	 * @param to     where it goes; for one that rises, only which way
	 * @param yaw    how it is turned when it leaves
	 * @param turned how it is once there
	 * @param push   what a part does first, and how far
	 * @param out    the side of its place a part comes from
	 * @param rest   ticks before it moves; less than none for a suit that is in the air already
	 * @param ticks  of a part, until it is in place
	 */
	public record Plan(Kind kind, boolean whole, Vec3 from, Vec3 to, float yaw, float turned, Vec3 push, Vec3 out, int rest, int ticks) {

		/** Nothing yet. */
		public static final Plan NONE = new Plan(Kind.GLIDE, true, Vec3.ZERO, Vec3.ZERO, 0, 0, Vec3.ZERO, Vec3.ZERO, 0, 1);

		public static Plan rise(boolean whole, Vec3 from, Vec3 towards, float yaw, Vec3 push, int wait) {
			return new Plan(Kind.RISE, whole, from, towards, yaw, yaw, push, Vec3.ZERO, wait, GONE);
		}

		public static Plan descend(Vec3 from, Vec3 to, float yaw, float turned) {
			return new Plan(Kind.DESCEND, true, from, to, yaw, turned, Vec3.ZERO, Vec3.ZERO, 0, DESCENT);
		}

		public static Plan glide(Vec3 from, Vec3 to, float yaw, float turned, Vec3 push, Vec3 out, int rest, int ticks) {
			return new Plan(Kind.GLIDE, false, from, to, yaw, turned, push, out, rest, ticks);
		}

		/** @param t ticks since it began */
		public Frame at(float t) {
			return switch (kind) {
				case RISE -> whole ? SuitMotion.rise(this, t - rest) : soar(this, t - rest);
				case DESCEND -> land(this, t);
				case GLIDE -> cross(this, from, to, turned, out, t - rest);
			};
		}

		/** The same, from and to something that moves. @param facing how that is turned, counted on from {@link #turned} and past a full turn if it goes round */
		public Frame at(float t, Vec3 start, Vec3 goal, float facing, Vec3 side) {
			return cross(this, start, goal, facing, side, t - rest);
		}

		/** When it is where it goes, or gone. */
		public int end() {
			return Math.max(0, rest) + ticks;
		}

		/** Blocks a tick, all along the path. */
		public Vec3 speed(float t) {
			float before = Math.max(0, t - 0.05f), after = t + 0.05f;
			return at(after).at.subtract(at(before).at).scale(1 / (after - before));
		}
	}

	private SuitMotion() {
	}

	/** Ticks of a part that goes that far. */
	public static int crossing(double blocks) {
		return (int) Math.clamp(20 + blocks * 0.8, 20, 60);
	}

	/** From 0 at a to 1 at b, slowly at both ends. */
	public static float ease(float t, float a, float b) {
		float x = Mth.clamp((t - a) / (b - a), 0f, 1f);
		return x * x * (3 - 2 * x);
	}

	private static float heading(Vec3 way) {
		return (float) Math.toDegrees(Math.atan2(-way.x, way.z));
	}

	private static Vec3 level(Vec3 v) {
		return new Vec3(v.x, 0, v.z);
	}

	/** Knees, thrust, then up and over to where it goes, ever faster. */
	private static Frame rise(Plan plan, float t) {
		if (t <= 0) return Frame.still(plan.from, plan.yaw);
		float up = Math.max(0, t - CROUCH);
		Vec3 way = level(plan.to.subtract(plan.from));
		float ahead = way.length() < 1 ? 0 : ease(up, 0, 24);
		Vec3 at = plan.from.add(way.normalize().scale(ahead == 0 ? 0 : far(up))).add(0, high(up), 0);
		float yaw = ahead == 0 ? plan.yaw : Mth.rotLerp(ease(up, 1, 22), plan.yaw, heading(way));
		float palms = ease(t, 3, 9) * (1 - 0.8f * ease(up, 8, 24));
		return new Frame(at, yaw, 52 * ahead, 0, ease(up, 0, 7), ease(t, 0, 5) * (1 - ease(t, CROUCH - 1, CROUCH + 5)), 0, 0.5f * palms, ease(t, 3, 8));
	}

	/** The speed grows for as long, then stays. */
	private static double high(float t) {
		float until = Math.min(t, 26);
		return 0.035 * until * until + 0.07 * until * (t - until);
	}

	private static double far(float t) {
		float until = Math.min(t, 26);
		return 0.0011 * until * until * until + 0.0033 * until * until * (t - until);
	}

	/** Leaning the way it comes from, then back with the legs forward to brake; then the knees take what is left. */
	private static Frame land(Plan plan, float t) {
		Vec3 way = plan.to.subtract(plan.from), flat = level(way);
		float left = 1 - Mth.clamp(t / APPROACH, 0f, 1f), done = 1 - left, over = t - APPROACH;
		double drop = -way.y, touch = Math.min(1, 2.2 / Math.max(0.1, Math.abs(drop)));
		Vec3 at = plan.to.subtract(flat.scale(left * left * left)).add(0, drop * ((1 - touch) * left * left + touch * left), 0);
		float along = (float) Math.min(1, flat.length() / 10);
		float brake = ease(done, 0.3f, 0.66f) * (1 - ease(done, 0.8f, 1));
		float lean = 62 * along * ease(done, -0.3f, 0.1f) * (1 - ease(done, 0.2f, 0.6f)) - (8 + 18 * along) * brake;
		float heading = flat.length() < 1 ? plan.turned : Mth.rotLerp(ease(done, -0.2f, 0.25f), plan.yaw, heading(flat));
		float yaw = Mth.rotLerp(ease(done, 0.5f, 0.92f), heading, plan.turned);
		float open = (0.1f + 0.75f * ease(done, 0.3f, 0.65f)) * (1 - ease(over, 1, 13));
		float thrust = (0.45f + 0.55f * ease(done, 0.3f, 0.7f)) * (1 - ease(over, -2, 2));
		float crouch = ease(over, -1, 4) * (1 - ease(over, 6, SETTLE));
		return new Frame(at, yaw, lean, 0, 1 - ease(over, -4, 3), crouch, 0.5f * brake, open, thrust);
	}

	/** A part that goes up into the sky after a small push to its own side. */
	private static Frame soar(Plan plan, float t) {
		if (t <= 0) return Frame.still(plan.from, plan.yaw);
		Vec3 way = level(plan.to.subtract(plan.from));
		Vec3 ahead = way.length() < 1 ? Vec3.ZERO : way.normalize();
		Vec3 at = plan.from.add(plan.push.scale(ease(t, 0, 14))).add(ahead.scale(far(t))).add(0, high(t), 0);
		float loose = ease(t, 0, 10);
		float yaw = ahead == Vec3.ZERO ? plan.yaw : Mth.rotLerp(ease(t, 2, 18), plan.yaw, heading(way));
		return new Frame(at, yaw, 38 * ease(t, 4, 24) + sway(t, 0.41f, 7, loose), sway(t, 0.55f, 12, loose), loose, 0, 0, 0, ease(t, 0, 4));
	}

	private static float sway(float t, float pace, float degrees, float loose) {
		return degrees * Mth.sin(t * pace) * loose;
	}

	/** Out on its own side, round to the front of its place, turned the way it goes; there it slows down, lines up, and locks. */
	private static Frame cross(Plan plan, Vec3 start, Vec3 goal, float facing, Vec3 side, float t) {
		if (t <= 0) return Frame.still(start, plan.yaw);
		float until = plan.ticks - LOCK, done = ease(t, 0, until), shut = Mth.clamp((t - until) / LOCK, 0f, 1f);
		Vec3 front = goal.add(side.scale(GAP)), over = level(plan.to.subtract(plan.from));
		double span = Math.max(1, start.distanceTo(front) * 0.3);
		Vec3 a = start, b = a.add(plan.push.scale(1 + span * 0.3)), c = front.add(side.scale(span)), d = front;
		float left = 1 - done;
		Vec3 at = a.scale(left * left * left).add(b.scale(3 * left * left * done)).add(c.scale(3 * left * done * done)).add(d.scale(done * done * done));
		Vec3 way = b.subtract(a).scale(left * left).add(c.subtract(b).scale(2 * left * done)).add(d.subtract(c).scale(done * done));
		at = at.subtract(side.scale(GAP * shut * shut * shut));
		float loose = ease(t, 0, 8) * (1 - ease(t, until - 11, until - 1));
		// Always the same way round, wherever the goal may turn meanwhile. Over a short way it hardly turns towards it.
		float turn = Mth.wrapDegrees(heading(over) - plan.yaw) * ease((float) over.length(), 1.5f, 9), back = Mth.wrapDegrees(plan.turned - plan.yaw - turn) + facing - plan.turned;
		float yaw = plan.yaw + turn * ease(t, 0, 13) + back * ease(t, Math.max(0, until - 19), until - 1);
		double fast = level(way).length();
		float ahead = (float) (fast / (fast + 1 + 0.6 * span)); // none where it turns back
		return new Frame(at, yaw, 32 * ahead * loose * ease(t, 2, 14) + sway(t, 0.36f, 6, loose), sway(t, 0.45f, 12, loose), loose, 0, 0, 0,
				ease(t, 0, 4) * (1 - 0.85f * ease(t, until - 6, plan.ticks)));
	}

	/**
	 * A new path for something that was seen on another one: from there and at the speed it had, it joins the new one little by little.
	 *
	 * @param seen  as it was, and its speed
	 * @param first where the new path begins, and at which speed
	 * @param now   where it is on the new path after t ticks
	 */
	public static Frame join(Frame seen, Vec3 speed, Frame first, Vec3 firstSpeed, Frame now, float t) {
		float u = Mth.clamp(t / JOIN, 0f, 1f);
		if (u >= 1) return now;
		Vec3 at = now.at.add(seen.at.subtract(first.at).scale(1 + u * u * (2 * u - 3))).add(speed.subtract(firstSpeed).scale(JOIN * u * (1 - u) * (1 - u)));
		float b = ease(t, 0, JOIN);
		return new Frame(at, now.yaw - Mth.wrapDegrees(first.yaw - seen.yaw) * (1 - b), Mth.lerp(b, seen.lean, now.lean), Mth.lerp(b, seen.roll, now.roll), Mth.lerp(b, seen.air, now.air),
				Mth.lerp(b, seen.crouch, now.crouch), Mth.lerp(b, seen.kick, now.kick), Mth.lerp(b, seen.open, now.open), Mth.lerp(b, seen.thrust, now.thrust));
	}
}
