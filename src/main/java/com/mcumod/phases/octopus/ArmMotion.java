package com.mcumod.phases.octopus;

import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * The four arms through time: heavy, always on their way to what is asked of them, never there at once. A free arm hangs on a spring and
 * feels what its wearer does; one that has a place to go to flies there, and once planted stays at that very point of the world however the
 * body moves. Whoever looks only gives what they see of the body and what the arms are told. No Minecraft types, unit-tested.
 */
public final class ArmMotion {

	/** Ticks of a strike: drawn back, thrown, there, and over. */
	public static final int DRAWN = 5, THROWN = 3, STAYS = 3, STRIKE = DRAWN + THROWN + STAYS;
	/** Ticks of the shortest and of the longest way a claw goes to hold something. Up to {@link #NEAR} is what an arm does without getting longer: over that it goes faster, and higher. */
	private static final int SHORTEST = 5, LONGEST = 20;
	static final int NEAR = 11;
	/** A long arm is that much longer than the way to its claw: nearly straight, only a little bowed. */
	private static final float SLACK = 1.017f;
	/** Pixels of it that come out of the harness or go back in, a tick at most; and how hard the harness pulls on what comes back. */
	private static final float SLIDES = 14f, PULLS = 48f;
	/** Blocks between a planted palm and the surface its fingers are on. */
	public static final float STANDS_OFF = ArmClaw.reach(1f) * BodyFrame.PIXEL;
	/** Pixels the palm stops before what it takes or strikes. */
	private static final float SHORT = 4f;
	/** Further than that in a tick, one has not moved but is elsewhere. */
	private static final double ELSEWHERE = 6;
	/** What is left of a move of the body in an arm that is not held. */
	private static final float LAGS = 0.42f;
	/** Pixels it may be away from where it should. */
	private static final float LOOSE = 34f;

	private static final class Arm {
		final ArmPose now = new ArmPose(), before = new ArmPose();
		final Vector3f speed = new Vector3f();
		ArmTask task = ArmTask.NONE;
		/** On its way to a place, or there. */
		boolean placed;
		/** Where it left from, and when; and where that place was a tick ago. */
		final Vector3d from = new Vector3d(), at = new Vector3d(), was = new Vector3d();
		final Vector3f normal = new Vector3f();
		/** The end of the tick it left at; and when it last came free. */
		long left, freed;
		int flight;
	}

	private final Arm[] arms = new Arm[ArmChain.ARMS];
	private final ArmPoses poses = new ArmPoses();
	private final ArmPose wanted = new ArmPose();
	private final BodyFrame frame = new BodyFrame(), last = new BodyFrame();
	private final Vector3f aimAt = new Vector3f(), fromAt = new Vector3f(), mix = new Vector3f();
	private final Vector3f move = new Vector3f(), pace = new Vector3f(), scratch = new Vector3f(), socket = new Vector3f();
	private final Vector3d there = new Vector3d();
	private final int seed;
	private double x, y, z;
	private float floor = BodyFrame.NECK, floorBefore = floor;
	private long ticks, now;
	private boolean known;
	/** How long the arms may be, and where they begin. */
	private float length = ArmChain.LENGTH, lengthBefore = length, depth = ArmChain.SOCKET_BARE;
	/** How much of them is out of the harness. */
	private float out = 1f, outBefore = out;

	/** @param seed any number of their wearer, the same for everybody who looks */
	public ArmMotion(int seed) {
		this.seed = seed;
		for (int i = 0; i < arms.length; i++) arms[i] = new Arm();
	}

	/** @param time that of the world: what the arms do on their own depends on it alone */
	public void tick(ArmBody body, ArmTask[] tasks, long time) {
		ticks++;
		now = time;
		boolean fresh = !known || Math.abs(body.x - x) + Math.abs(body.y - y) + Math.abs(body.z - z) > ELSEWHERE;
		frame.set(body.x, body.y, body.z, body.yaw, body.scale, body.crouches);
		if (fresh) {
			move.zero();
			pace.zero();
		} else {
			frame.turnToBody((float) (body.x - x), (float) (body.y - y), (float) (body.z - z), move).div(frame.unit());
			if (body.lies != 0f) move.rotateX(-body.lies);
			pace.lerp(move, 0.3f);
		}
		body.tick(fresh);
		outBefore = fresh ? body.out : out;
		out = body.out;
		floorBefore = floor;
		floor = body.floor();
		lengthBefore = length;
		if (fresh) floorBefore = floor;
		length = fresh ? body.length : length + Math.clamp(body.length - length, -SLIDES, SLIDES);
		lengthBefore = fresh ? length : lengthBefore;
		depth = body.depth;
		for (int i = 0; i < arms.length; i++) {
			Arm arm = arms[i];
			arm.before.set(arm.now);
			told(arm, i, body, tasks[i], fresh);
			boolean strikes = arm.task.mode() == ArmMode.STRIKE && since(arm) < STRIKE;
			if (strikes) strike(arm);
			ArmMode mode = arm.task.mode().aims ? ArmMode.REST : arm.task.mode();
			poses.at(i, body, mode, time(time, 0f), seed, pace.x, pace.y, pace.z, wanted);
			if (!body.powered) release(arm);
			if (arm.placed) place(arm, i, body, fresh);
			else free(arm, i, strikes && body.powered, fresh, body);
		}
		last.set(body.x, body.y, body.z, body.yaw, body.scale, body.crouches);
		x = body.x;
		y = body.y;
		z = body.z;
		known = true;
	}

	private long since(Arm arm) {
		return ticks - arm.left;
	}

	/** Something else than a tick ago: it leaves from wherever it is. */
	private void told(Arm arm, int i, ArmBody body, ArmTask task, boolean fresh) {
		arm.was.set(arm.at);
		boolean same = arm.task.goesOn(task);
		arm.task = task;
		if (same) {
			if (task.mode().aims) arm.at.set(task.x(), task.y(), task.z());
			return;
		}
		release(arm);
		if (task.mode().aims) leave(arm, body, fresh);
	}

	private void release(Arm arm) {
		if (arm.placed) arm.freed = ticks;
		arm.placed = false;
	}

	private void leave(Arm arm, ArmBody body, boolean fresh) {
		ArmTask task = arm.task;
		arm.left = ticks - 1;
		arm.at.set(task.x(), task.y(), task.z());
		arm.was.set(arm.at);
		arm.normal.set(task.nx(), task.ny(), task.nz());
		if (task.mode() == ArmMode.STRIKE) return; // drawn back first
		fly(arm, fresh);
	}

	private void fly(Arm arm, boolean fresh) {
		(known ? last : frame).toWorld(arm.now.tip, arm.from);
		arm.placed = true;
		arm.left = ticks - 1;
		arm.speed.zero();
		double far = arm.from.distance(arm.at);
		arm.flight = fresh ? 0 : arm.task.mode() == ArmMode.STRIKE ? THROWN : Math.clamp(flight(far) - (now - arm.task.since()), SHORTEST, LONGEST); // told late, it makes up for it
	}

	/** How long a claw takes to go that far, in ticks: whoever sends it must wait for as long. */
	static int flight(double blocks) {
		return (int) Math.clamp(Math.round(Math.min(4 + 1.7 * blocks, NEAR + 0.9 * (blocks - 4.1))), SHORTEST, LONGEST);
	}

	/** How long an arm is to reach that far, in pixels. */
	public static float length(float far, float most) {
		return Math.clamp(far * SLACK, ArmChain.LENGTH, Math.max(ArmChain.LENGTH, most));
	}

	/** The longest of the four, in pixels. */
	public float longest() {
		float most = ArmChain.LENGTH;
		for (Arm arm : arms) most = Math.max(most, arm.now.length);
		return most;
	}

	private void strike(Arm arm) {
		long age = ticks - arm.left;
		if (arm.placed) {
			if (age >= THROWN + STAYS) {
				release(arm);
				arm.left = ticks - STRIKE; // over
			}
		} else if (age >= DRAWN) {
			fly(arm, false);
		}
	}

	// ------------------------------------------------------------------------------------------------ on its own

	private void free(Arm arm, int i, boolean draws, boolean fresh, ArmBody body) {
		if (draws) draw(arm, i);
		if (fresh) {
			arm.now.set(wanted);
			arm.before.set(wanted);
			arm.speed.zero();
			return;
		}
		// The body goes, the claw stays behind for a while.
		last.toWorld(arm.now.tip, there);
		frame.toBody(there.x, there.y, there.z, scratch).sub(arm.now.tip).mul(LAGS);
		float most = 9f, far = scratch.length();
		if (far > most) scratch.mul(most / far);
		arm.now.tip.add(scratch);
		float stiff = draws ? 0.42f : (ArmChain.isUpper(i) ? 0.105f : 0.088f) + 0.006f * (i / 2), drag = draws ? 0.85f : body.powered ? 0.5f : 0.36f;
		if (!body.powered) stiff *= 0.8f;
		scratch.set(wanted.tip).sub(arm.now.tip);
		boolean slides = arm.now.length > ArmChain.LENGTH;
		if (slides && scratch.length() > PULLS) scratch.normalize(PULLS);
		arm.speed.add(scratch.x * stiff - arm.speed.x * drag, scratch.y * stiff - arm.speed.y * drag, scratch.z * stiff - arm.speed.z * drag);
		arm.now.tip.add(arm.speed);
		scratch.set(arm.now.tip).sub(wanted.tip);
		far = scratch.length();
		if (far > LOOSE && ticks - arm.freed > 25) arm.now.tip.set(wanted.tip).add(scratch.normalize(Math.max(LOOSE, far - 4f)));
		if (arm.now.tip.y > floor - 2f) {
			arm.now.tip.y = floor - 2f;
			arm.speed.y = Math.min(0f, arm.speed.y);
		}
		if (slides) {
			ArmChain.socket(i, depth, socket);
			far = arm.now.tip.distance(socket);
			arm.now.length = Math.max(Math.min(arm.now.length, length(far, arm.now.length)), arm.now.length - SLIDES);
		}
		arm.now.turn(wanted, draws ? 0.4f : 0.16f);
	}

	/** Reared up, away from what it is about to strike. */
	private void draw(Arm arm, int i) {
		int side = ArmChain.side(i);
		frame.toBody(arm.at.x, arm.at.y, arm.at.z, scratch);
		ArmChain.socket(i, ArmChain.SOCKET_BARE, socket);
		wanted.aim.set(scratch).sub(socket).normalize();
		wanted.tip.set(wanted.aim).mul(-9f).add(socket).add(side * 13f, ArmChain.isUpper(i) ? -17f : -3f, 0f);
		wanted.out.set(side * 0.6f, -0.5f, 0.7f);
		wanted.bend.set(side * 0.3f, -0.2f, 0.3f);
		wanted.coil = 0f;
		wanted.open = 0.9f;
		wanted.glow = wanted.anger = 1f;
	}

	// ------------------------------------------------------------------------------------------------ somewhere

	private void place(Arm arm, int i, ArmBody body, boolean fresh) {
		int side = ArmChain.side(i);
		ArmMode mode = arm.task.mode();
		float gone = arm.flight == 0 ? 1f : Math.min(1f, (ticks - arm.left) / (float) arm.flight);
		where(arm, 1f, frame, scratch, wanted.aim);
		wanted.tip.set(scratch);
		ArmChain.socket(i, body.depth, socket);
		scratch.sub(socket).normalize();
		if (mode.isPlanted()) {
			// Elbows out, and away from the surface.
			frame.turnToBody(arm.normal.x, arm.normal.y, arm.normal.z, socket);
			wanted.out.set(side * 0.55f, ArmChain.isUpper(i) ? -0.45f : 0.1f, 0.6f).add(scratch.x * 0.25f, scratch.y * 0.25f, scratch.z * 0.25f);
			wanted.bend.set(side * 0.3f + socket.x * 0.45f, socket.y * 0.45f + (mode == ArmMode.CARRY || ArmChain.isUpper(i) ? -0.25f : 0.05f), socket.z * 0.45f + 0.1f);
			float tall = ArmChain.smooth((arm.now.length / ArmChain.LENGTH - 1f) / 0.8f);
			if (tall > 0f) { // no arch any more: out of the harness and down, bowed away from the body
				float wide = (float) Math.sqrt(scratch.x * scratch.x + scratch.z * scratch.z) + 1.0E-3f, bx = scratch.x / wide, bz = scratch.z / wide;
				wanted.out.lerp(fromAt.set(side * 0.45f + scratch.x * 0.6f, scratch.y * 0.6f, 0.4f + scratch.z * 0.4f), tall);
				wanted.bend.lerp(fromAt.set(side * 0.1f + bx * 0.4f, 0f, bz * 0.4f), tall);
			}
			wanted.open = gone < 1f ? 0.45f + 0.35f * gone : 1f;
			wanted.glow = gone < 1f ? 0.7f : 0.9f;
			wanted.anger = 0f;
		} else {
			wanted.out.set(side * 0.8f, ArmChain.isUpper(i) ? -0.5f : 0f, 0.5f);
			wanted.bend.set(side * 0.35f, ArmChain.isUpper(i) ? -0.15f : 0f, 0.05f);
			boolean struck = mode == ArmMode.STRIKE;
			wanted.open = gone < 1f ? 0.95f : struck ? 0.05f : 0.18f;
			wanted.glow = 1f;
			wanted.anger = struck ? 1f : 0f;
		}
		wanted.coil = 0f;
		wanted.roll = 0f;
		if (fresh) arm.before.set(wanted);
		arm.now.turn(wanted, fresh ? 1f : mode == ArmMode.STRIKE || gone >= 1f && !mode.isPlanted() ? 0.5f : 0.3f);
		arm.now.tip.set(wanted.tip);
		arm.now.aim.set(wanted.aim);
		arm.now.length = length(arm.now.tip.distance(ArmChain.socket(i, depth, socket)), length);
		if (fresh) arm.before.length = arm.now.length;
	}

	/** Its palm in that body, and where it looks, between the tick before and this one. */
	private void where(Arm arm, float partial, BodyFrame body, Vector3f palm, Vector3f aim) {
		float t = arm.flight == 0 ? 1f : Math.clamp((ticks - arm.left - 1 + partial) / arm.flight, 0f, 1f);
		boolean strikes = arm.task.mode() == ArmMode.STRIKE;
		float e = strikes ? t * t : t * t * t * (t * (6f * t - 15f) + 10f), lift = 4f * t * (1f - t);
		double tx = arm.was.x + (arm.at.x - arm.was.x) * partial, ty = arm.was.y + (arm.at.y - arm.was.y) * partial, tz = arm.was.z + (arm.at.z - arm.was.z) * partial;
		if (arm.task.mode().isPlanted()) {
			float off = STANDS_OFF * body.unit() / BodyFrame.PIXEL, up = off + lift * (0.4f + 0.09f * Math.max(0, arm.flight - NEAR));
			body.toBody(arm.from.x + (tx - arm.from.x) * e + arm.normal.x * (off * e + (up - off)), arm.from.y + (ty - arm.from.y) * e + arm.normal.y * (off * e + (up - off)),
					arm.from.z + (tz - arm.from.z) * e + arm.normal.z * (off * e + (up - off)), palm);
			body.turnToBody(-arm.normal.x, -arm.normal.y, -arm.normal.z, aimAt);
		} else {
			// From the socket straight at it: it comes to the thing, not into it.
			body.toBody(tx, ty, tz, aimAt);
			palm.set(aimAt);
			aimAt.sub(0f, 6f, 0f).normalize();
			palm.sub(aimAt.x * SHORT, aimAt.y * SHORT, aimAt.z * SHORT);
			body.toBody(arm.from.x, arm.from.y, arm.from.z, fromAt);
			fromAt.lerp(palm, e, palm);
			if (!strikes) palm.y -= 3f * lift;
		}
		if (t >= 1f) aim.set(aimAt);
		else {
			mix.set(aim);
			aim.set(mix.lerp(aimAt, Math.max(0.35f, e))).normalize();
		}
	}

	// ------------------------------------------------------------------------------------------------ for those who draw them

	/** @param body where it is drawn at that moment */
	public ArmPose pose(int i, float partial, BodyFrame body, ArmPose to) {
		Arm arm = arms[i];
		to.set(arm.before).glide(arm.now, partial);
		if (arm.placed) {
			where(arm, partial, body, to.tip, to.aim);
			to.length = length(to.tip.distance(ArmChain.socket(i, depth, socket)), lengthBefore + (length - lengthBefore) * partial);
		}
		float out = out(partial);
		if (out < 1f) {
			float open = 1f - ArmsStow.shut(out);
			to.in = ArmsStow.drawn(i, out);
			to.open *= open;
			to.roll *= open;
			to.glow *= 1f - ArmChain.smooth((to.in - 0.55f) / 0.25f);
		}
		return to;
	}

	/** How much of them is out of the harness: with nothing, there is nothing to draw. */
	public float out(float partial) {
		return outBefore + (out - outBefore) * partial;
	}

	public float floor(float partial) {
		return Math.abs(floor - floorBefore) > 50f ? Math.min(floor, floorBefore) : floorBefore + (floor - floorBefore) * partial;
	}

	/** The time of the world as the arms count it: over again every hour, for a small number to be precise enough. */
	public static float time(long world, float partial) {
		return world % 72000 + partial;
	}

	/** Its own among the arms of all. */
	public float own(int i) {
		return ArmPoses.own(seed, i);
	}

	/** On its way to where it was told to go, or there. */
	public boolean isPlaced(int i) {
		return arms[i].placed;
	}

	/** Whether that claw is on what it was told to hold. */
	public boolean isPlanted(int i) {
		return arms[i].placed && arms[i].task.mode().isPlanted() && ticks - arms[i].left >= arms[i].flight;
	}
}
