package com.mcumod.core.suit;

import com.mcumod.core.suit.SuitCourse.Air;
import com.mcumod.core.suit.SuitCourse.Body;
import com.mcumod.core.suit.SuitMotion.Frame;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The parts of a suit that comes apart, on their way together: they leave one after the other, each flies its own curve around the same path,
 * close to it where that is narrow, and they find each other again at the end. Both sides work out the same, so that only the {@link Plan} has
 * to be sent. It says where the parts are seen, not where they are kept: they are all in the {@code SuitSentry}. No world here, unit-tested.
 */
public final class SuitSwarm {

	/** Ticks between two parts. */
	private static final int BETWEEN = 3;
	/** Ticks a part takes to leave the body, to be free of it, and to get back to its place. */
	private static final int LEAVE = 16, FREE = 14, JOIN = 24;
	/** Blocks a part flies away from the path where there is room, and how far in front of its place it lines up. */
	public static final double SPREAD = 1.5;
	private static final double GAP = 0.4;
	/** The same, how high above it: each comes down on what is there already instead of going through it. */
	private static final Map<SuitPart, Double> ABOVE = Map.of(SuitPart.LEGS, 0.4, SuitPart.TORSO, 0.35, SuitPart.RIGHT_ARM, 0.15, SuitPart.LEFT_ARM, 0.15);
	/** How fast the room around the path may change from one point of it to the next. */
	private static final float NARROWS = 0.2f;

	/**
	 * @param way    of the middle of them all, a point every block or so; the first is where it begins
	 * @param room   how far they may spread at each of these points, 0 to 1
	 * @param from   feet of the suit that comes apart; yaw: how it is turned
	 * @param to     feet of the suit they make; turned: how it will be turned
	 * @param loose  in parts already when it begins; gathers: whole again when it ends
	 * @param parts  a bit each
	 * @param pace   blocks a tick they go at when it begins, loose as they are
	 */
	public record Plan(List<Vec3> way, List<Float> room, Vec3 from, float yaw, Vec3 to, float turned, boolean loose, boolean gathers, int parts, float pace) {

		public static final Plan NONE = new Plan(List.of(), List.of(), Vec3.ZERO, 0, Vec3.ZERO, 0, false, false, 0, 0);
	}

	private final Plan plan;
	private final List<SuitPart> parts;
	/** Blocks from the beginning to each point; the same, counting for more where they go slowly; how slowly they do there. */
	private final double[] along, effort, slow;
	/** The heading at each point, counted on past a full turn. */
	private final float[] heading;
	private final int travel;
	/** What it begins with, out of the speed that would take it there at a steady pace. */
	private final double running;

	public SuitSwarm(Plan plan) {
		this.plan = plan;
		parts = List.copyOf(SuitPart.of(plan.parts));
		int n = plan.way.size();
		along = new double[n];
		effort = new double[n];
		heading = new float[n];
		slow = slow(plan);
		for (int i = 1; i < n; i++) {
			along[i] = along[i - 1] + plan.way.get(i).distanceTo(plan.way.get(i - 1));
			effort[i] = effort[i - 1] + (along[i] - along[i - 1]) * (slow[i] + slow[i - 1]) / 2;
		}
		travel = Math.clamp(Math.round(30 + (n == 0 ? 0 : effort[n - 1]) * 0.95), 34, 130);
		running = n < 2 ? 0 : Math.min(2.6, plan.pace * slow[0] * (travel - SuitMotion.LOCK) / effort[n - 1] * (1 + BETWEEN * (parts.size() - 1) / 2f / travel));
		float last = plan.yaw;
		for (int i = 0; i < n; i++) {
			Vec3 way = plan.way.get(Math.min(n - 1, i + 2)).subtract(plan.way.get(Math.max(0, i - 2)));
			if (way.horizontalDistance() > 0.8) last += Mth.wrapDegrees(SuitPilot.heading(way) - last);
			heading[i] = last;
		}
	}

	/** 1 in the open; more where it is narrow, or where the path turns. */
	private static double[] slow(Plan plan) {
		int n = plan.way.size();
		double[] slow = new double[n];
		for (int i = 0; i < n; i++) {
			slow[i] = 1 + 1.2 * (1 - plan.room.get(i));
			if (i == 0 || i == n - 1) continue;
			Vec3 in = plan.way.get(i).subtract(plan.way.get(i - 1)).normalize(), out = plan.way.get(i + 1).subtract(plan.way.get(i)).normalize();
			slow[i] += 1.6 * Math.acos(Math.clamp(in.dot(out), -1, 1));
		}
		for (int again = 0; again < 3; again++) {
			double[] was = slow.clone();
			for (int i = 0; i < n; i++) slow[i] = (was[Math.max(0, i - 1)] + 2 * was[i] + was[Math.min(n - 1, i + 1)]) / 4;
		}
		return slow;
	}

	/** The parts on a screen: whatever they have been told, each goes on from where it was last drawn. */
	public static final class Sight {
		private SuitSwarm swarm;
		private float since;
		private final Map<SuitPart, Frame> seen = new EnumMap<>(SuitPart.class), first = new EnumMap<>(SuitPart.class);
		private final Map<SuitPart, Vec3> speed = new EnumMap<>(SuitPart.class), firstSpeed = new EnumMap<>(SuitPart.class);

		/**
		 * @param now  when they were last drawn
		 * @param late ticks the plan has been going for already, for whoever has only just come
		 * @param body where a part is as long as the suit is whole; pace: how fast that goes
		 */
		public void follow(Plan plan, float now, int late, Function<SuitPart, Frame> body, Vec3 pace) {
			SuitSwarm next = new SuitSwarm(plan);
			Map<SuitPart, Frame> was = new EnumMap<>(SuitPart.class);
			Map<SuitPart, Vec3> went = new EnumMap<>(SuitPart.class);
			if (late < 5) for (SuitPart part : next.parts) {
				Frame from = swarm == null ? body.apply(part) : at(part, now);
				was.put(part, from);
				went.put(part, swarm == null ? pace : from.at().subtract(at(part, now - 0.1f).at()).scale(10));
			}
			forget();
			swarm = next;
			since = now - late;
			seen.putAll(was);
			speed.putAll(went);
			for (SuitPart part : seen.keySet()) {
				first.put(part, next.at(part, 0));
				firstSpeed.put(part, next.at(part, 0.05f).at().subtract(first.get(part).at()).scale(20));
			}
		}

		public void forget() {
			swarm = null;
			for (Map<SuitPart, ?> all : List.of(seen, first, speed, firstSpeed)) all.clear();
		}

		public boolean isEmpty() {
			return swarm == null;
		}

		public Frame at(SuitPart part, float now) {
			Frame there = swarm.at(part, now - since), was = seen.get(part);
			return was == null ? there : SuitMotion.join(was, speed.get(part), first.get(part), firstSpeed.get(part), there, now - since);
		}
	}

	// ------------------------------------------------------------------------------------------------ planning

	/**
	 * @param middle of the parts when it begins
	 * @param way    for the middle of them, see {@link SuitCourse}
	 * @param speed  of the middle of them when it begins
	 */
	public static Plan plan(Air air, Vec3 from, float yaw, Vec3 middle, List<Vec3> way, Vec3 to, float turned, boolean loose, boolean gathers, Set<SuitPart> parts, Vec3 speed) {
		List<Vec3> points = new ArrayList<>();
		points.add(middle);
		points.addAll(way);
		points = SuitCourse.round(air, Body.PART, points.stream().map(p -> p.add(0, -0.3, 0)).toList()).stream().map(p -> p.add(0, 0.3, 0)).toList();
		List<Float> room = new ArrayList<>();
		for (Vec3 point : points) {
			float most = 0;
			for (float wide = 1; wide > 0.1f && most == 0; wide -= 0.25f) if (SuitCourse.fits(air, new Body(0.3 + SPREAD * wide, 0.6 + 1.2 * SPREAD * wide), point.add(0, -0.3 - 0.6 * SPREAD * wide, 0))) most = wide;
			room.add(most);
		}
		for (int i = 1; i < room.size(); i++) room.set(i, Math.min(room.get(i), room.get(i - 1) + NARROWS));
		for (int i = room.size() - 2; i >= 0; i--) room.set(i, Math.min(room.get(i), room.get(i + 1) + NARROWS));
		double pace = loose && points.size() > 1 ? Math.max(0, speed.dot(points.get(1).subtract(points.get(0)).normalize())) : 0;
		return new Plan(points, room, from, yaw, to, turned, loose, gathers, SuitPart.mask(parts), (float) pace);
	}

	/** They stay there, around the same point, until there is somewhere to go. */
	public static Plan hover(Air air, Vec3 middle, float yaw, Set<SuitPart> parts) {
		return plan(air, middle, yaw, middle, List.of(), middle, yaw, true, false, parts, Vec3.ZERO);
	}

	// ------------------------------------------------------------------------------------------------ on the way

	public Plan plan() {
		return plan;
	}

	/** Ticks until the last part is there. */
	public int end() {
		return travel + BETWEEN * (Math.max(1, parts.size()) - 1);
	}

	/** One leaves after the other; those that are on their way already do not wait, but take longer. */
	private float own(float t, float rank) {
		return plan.loose ? t * travel / (travel + BETWEEN * rank) : t - BETWEEN * rank;
	}

	/** Where that part is seen, its middle, that many ticks after it began. */
	public Frame at(SuitPart part, float t) {
		Vec3 start = part.place(plan.from, plan.yaw, TALL, 1);
		if (plan.way.isEmpty()) return Frame.still(start, plan.yaw);
		float u = own(t, Math.max(0, parts.indexOf(part)));
		if (!plan.loose && u <= 0) return Frame.still(start, plan.yaw);
		u = Math.max(0, u);
		int until = travel - SuitMotion.LOCK;
		double gone = gone(u);
		float near = plan.gathers ? SuitMotion.ease(u, until - JOIN, until) : 0, shut = plan.gathers ? Mth.clamp((u - until) / SuitMotion.LOCK, 0f, 1f) : 0;
		float loose = (plan.loose ? 1 : SuitMotion.ease(u, 0, FREE)) * (1 - near);
		Vec3 at = curve(gone).add(lane(part, t).scale(SPREAD * room(gone) * loose));
		if (!plan.loose) at = at.add(start.subtract(plan.way.getFirst()).scale(1 - SuitMotion.ease(u, 0, LEAVE)));
		if (plan.gathers) {
			Vec3 side = part.out(plan.turned, false).scale(GAP).add(0, ABOVE.getOrDefault(part, 0.0), 0);
			at = at.add(part.place(plan.to, plan.turned, TALL, 1).subtract(plan.way.getLast()).add(side).scale(near)).subtract(side.scale(shut * shut * shut));
		}
		float yaw = heading(gone), fast = Mth.clamp(speed(u, until), 0, 1);
		if (!plan.loose) yaw = Mth.lerp(SuitMotion.ease(u, 0, 13), plan.yaw, yaw);
		if (plan.gathers) yaw = Mth.lerp(near, yaw, heading[heading.length - 1] + Mth.wrapDegrees(plan.turned - heading[heading.length - 1]));
		int own = part.ordinal();
		return new Frame(at, yaw, 34 * fast * loose + 6 * Mth.sin(t * 0.33f + own) * loose, 12 * Mth.sin(t * 0.41f + own * 2) * loose, loose, 0, 0, 0,
				(plan.loose ? 1 : SuitMotion.ease(u, 0, 4)) * (1 - 0.85f * shut) * Mth.lerp(fast, 0.6f, 1));
	}

	/** Out of the best speed there is. */
	private float speed(float u, int until) {
		float x = Mth.clamp(u / until, 0f, 1f);
		return (float) ((6 * x * (1 - x) + running * (3 * x - 1) * (x - 1)) * along[along.length - 1] / until / SuitPilot.CRUISE);
	}

	/** Blocks along the path of a part that left so many ticks ago. */
	private double gone(float u) {
		int n = along.length;
		if (n < 2) return 0;
		double x = Math.clamp(u / (travel - SuitMotion.LOCK), 0.0, 1.0), done = (x * x * (3 - 2 * x) + running * x * (x - 1) * (x - 1)) * effort[n - 1];
		int i = 0;
		while (i < n - 2 && effort[i + 1] <= done) i++;
		double step = effort[i + 1] - effort[i];
		return through(along[i], along[i + 1], step / slow[i], step / slow[i + 1], Math.clamp((done - effort[i]) / step, 0, 1));
	}

	/** From a to b, at those speeds at both ends. */
	private static double through(double a, double b, double first, double last, double x) {
		double v = x * x, w = v * x;
		return a * (2 * w - 3 * v + 1) + b * (3 * v - 2 * w) + first * (w - 2 * v + x) + last * (w - v);
	}

	/** Between the sentry and its parts: where the entity is kept, its feet. */
	public Vec3 middle(float t) {
		if (plan.way.isEmpty()) return plan.from;
		float u = own(t, (parts.size() - 1) / 2f), first = plan.loose ? 0 : 1 - SuitMotion.ease(t, 0, LEAVE), last = plan.gathers ? SuitMotion.ease(t, end() - JOIN, end()) : 0;
		Vec3 low = new Vec3(0, -0.3, 0), at = curve(gone(u)).add(low);
		return at.add(plan.from.subtract(plan.way.getFirst().add(low)).scale(first)).add(plan.to.subtract(plan.way.getLast().add(low)).scale(last));
	}

	/** The heading of the whole of them. */
	public float yaw(float t) {
		return plan.way.isEmpty() ? plan.yaw : t >= end() && plan.gathers ? plan.turned : heading(gone(own(t, (parts.size() - 1) / 2f)));
	}

	/** Its own way round the path, on and on. */
	private static Vec3 lane(SuitPart part, float t) {
		float own = part.ordinal() * Mth.TWO_PI * 3 / 8;
		return new Vec3(Mth.cos(own + 0.085f * t), 0.55 * Mth.sin(own * 1.7f + 0.067f * t), Mth.sin(own + 0.085f * t));
	}

	private static final double TALL = 1.95;

	private int before(double gone) {
		int i = 0;
		while (i < along.length - 2 && along[i + 1] <= gone) i++;
		return i;
	}

	private double between(int i, double gone) {
		return along.length < 2 ? 0 : Math.clamp((gone - along[i]) / Math.max(1.0E-6, along[i + 1] - along[i]), 0, 1);
	}

	/** Smooth through every point, however far from each other they are. */
	private Vec3 curve(double gone) {
		List<Vec3> way = plan.way;
		if (way.size() < 2) return way.getFirst();
		int i = before(gone);
		double u = between(i, gone), step = along[i + 1] - along[i];
		Vec3 a = way.get(i), b = way.get(i + 1), first = slope(i).scale(step), last = slope(i + 1).scale(step);
		return new Vec3(through(a.x, b.x, first.x, last.x, u), through(a.y, b.y, first.y, last.y, u), through(a.z, b.z, first.z, last.z, u));
	}

	private Vec3 slope(int i) {
		int a = Math.max(0, i - 1), b = Math.min(along.length - 1, i + 1);
		return plan.way.get(b).subtract(plan.way.get(a)).scale(1 / Math.max(1.0E-6, along[b] - along[a]));
	}

	private double room(double gone) {
		if (along.length < 2) return plan.room.getFirst();
		int i = before(gone);
		return Math.max(0, through(plan.room.get(i), plan.room.get(i + 1), widens(i), widens(i + 1), between(i, gone)));
	}

	/** Never so much that the curve would go past the room there is. */
	private double widens(int i) {
		double before = plan.room.get(i) - plan.room.get(Math.max(0, i - 1)), after = plan.room.get(Math.min(along.length - 1, i + 1)) - plan.room.get(i);
		return before * after <= 0 ? 0 : 2 * before * after / (before + after);
	}

	private float heading(double gone) {
		if (along.length < 2) return heading[0];
		int i = before(gone);
		return Mth.lerp((float) between(i, gone), heading[i], heading[i + 1]);
	}
}
