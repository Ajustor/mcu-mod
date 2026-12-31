package com.mcumod.phases.octopus;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.ObjIntConsumer;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Plays a few moments of somebody who wears the arms, and writes where everything is at each tick, for tools/preview_octopus.py to draw it without the game. */
final class OctopusPictures {

	/** A wearer, what the arms are told, and what there is around. */
	static final class Play {
		final ArmBody body = new ArmBody();
		final ArmTask[] tasks = new ArmTask[ArmChain.ARMS];
		final ArmMode[] modes = new ArmMode[ArmChain.ARMS];
		final GripPlanner planner = new GripPlanner();
		final ArmMotion motion = new ArmMotion(5);
		GripPlanner.Probe world = (x0, y0, z0, x1, y1, z1) -> plane(1, 0, x0, y0, z0, x1, y1, z1);
		long time = 1000;

		Play() {
			Arrays.fill(tasks, ArmTask.NONE);
			Arrays.fill(modes, ArmMode.REST);
			body.yaw = 180; // looks to -z
		}

		void all(ArmMode mode) {
			Arrays.fill(modes, mode);
			for (int i = 0; i < tasks.length; i++) tasks[i] = mode.aims ? ArmTask.NONE : new ArmTask(mode, 0, 0, 0, 0, 0, 0, time);
		}

		void tick() {
			time++;
			planner.tick(body, modes, time, world);
			for (int i = 0; i < tasks.length; i++) {
				if (!modes[i].isPlanted()) continue;
				GripPlanner.Spot spot = planner.spot(i);
				tasks[i] = spot == null ? ArmTask.NONE : new ArmTask(modes[i], spot.x(), spot.y(), spot.z(), spot.nx(), spot.ny(), spot.nz(), planner.since(i));
			}
			motion.tick(body, tasks, time);
		}

		void walk(double speed) {
			body.z -= speed;
			body.stride += (float) (speed * 4);
		}

		BodyFrame frame() {
			return new BodyFrame().set(body.x, body.y, body.z, body.yaw, body.scale, body.crouches);
		}

		/** An arm as it is at the end of the tick. */
		ArmChain chain(int arm, ArmPose pose) {
			motion.pose(arm, 1f, frame(), pose);
			return new ArmChain().solve(ArmChain.socket(arm, body.depth, new Vector3f()), pose, time, ArmPoses.own(5, arm), motion.floor(1f), ArmChain.Around.BODY);
		}
	}

	/** A surface through a coordinate, looking to the positive side of it, met by a line that comes from there. */
	static GripPlanner.Spot plane(int axis, double at, double x0, double y0, double z0, double x1, double y1, double z1) {
		double[] a = {x0, y0, z0}, b = {x1, y1, z1};
		if (a[axis] < at || b[axis] > at) return null;
		double t = a[axis] == b[axis] ? 0 : (a[axis] - at) / (a[axis] - b[axis]);
		return new GripPlanner.Spot(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, z0 + (z1 - z0) * t, axis == 0 ? 1 : 0, axis == 1 ? 1 : 0, axis == 2 ? 1 : 0);
	}

	record Film(int ticks, Consumer<Play> before, ObjIntConsumer<Play> each) {
	}

	static final Map<String, Film> FILMS = new LinkedHashMap<>();

	static {
		FILMS.put("rest", new Film(240, p -> { }, (p, t) -> { }));
		FILMS.put("walk", new Film(140, p -> { }, (p, t) -> {
			if (t > 20 && t < 110) p.walk(0.216);
		}));
		FILMS.put("run", new Film(80, p -> { }, (p, t) -> {
			if (t > 5) p.walk(0.28);
		}));
		FILMS.put("crouch", new Film(120, p -> { }, (p, t) -> p.body.crouches = t > 15 && t < 85));
		FILMS.put("fall", new Film(60, p -> p.body.y = 60, (p, t) -> {
			p.body.ground = t < 5;
			if (t >= 5) p.body.y -= Math.min(2, (t - 5) * 0.075);
		}));
		FILMS.put("wall", new Film(160, p -> {
			p.world = (x0, y0, z0, x1, y1, z1) -> plane(2, -0.35, x0, y0, z0, x1, y1, z1);
			p.body.ground = false;
			p.body.y = 1;
		}, (p, t) -> {
			if (t == 12) p.all(ArmMode.HOLD);
			if (t > 40 && t < 120) p.body.y += 0.09;
		}));
		FILMS.put("carry", new Film(140, p -> { }, (p, t) -> {
			if (t == 10) p.all(ArmMode.CARRY);
			if (t > 18) {
				p.body.ground = false;
				p.body.y = Math.min(1.0, (t - 18) * 0.06);
			}
			if (t > 45) p.walk(0.13);
		}));
		for (int height = 4; height <= 16; height += 4) {
			int high = height, up = 20 + Math.round(high / 0.3f);
			FILMS.put("carry_" + high, new Film(up + 190, p -> { }, (p, t) -> {
				if (t == 5) {
					p.all(ArmMode.CARRY);
					p.body.length = GripPlanner.length(high);
				}
				if (t > 20) {
					p.body.ground = false;
					p.body.y = Math.min(high, (t - 20) * 0.3);
				}
				if (t > up + 50) p.walk(0.216);
			}));
		}
		FILMS.put("limp", new Film(140, p -> { }, (p, t) -> {
			p.body.powered = t < 10 || t > 110;
			if (t > 50 && t < 100) p.walk(0.216);
		}));
		FILMS.put("strike", new Film(90, p -> { }, (p, t) -> {
			for (int i = 0; i < 4; i++) if (t == 15 + 7 * i) p.tasks[new int[]{0, 2, 1, 3}[i]] = new ArmTask(ArmMode.STRIKE, 0.1, 1.2, -2.3, 0, 0, 0, p.time + 1);
		}));
		FILMS.put("reach", new Film(90, p -> { }, (p, t) -> {
			if (t == 15) p.tasks[0] = new ArmTask(ArmMode.REACH, 0.6, 0.9, -2.2, 0, 0, 0, p.time + 1);
			if (t == 40) p.tasks[3] = new ArmTask(ArmMode.REACH, -1.4, 0.3, -1.2, 0, 0, 0, p.time + 1);
			if (t == 70) p.all(ArmMode.REST);
		}));
	}

	static {
		// In and out again at their ease, then in, and out in a hurry.
		FILMS.put("stow", new Film(150, p -> { }, (p, t) -> {
			if (t == 12 || t == 80) p.body.stow = ArmsStow.IN;
			if (t == 48) p.body.stow = ArmsStow.OUT;
			if (t == 118) p.body.stow = ArmsStow.RUSH;
		}));
	}

	private OctopusPictures() {
	}

	static void write(Path folder) throws IOException {
		Files.createDirectories(folder);
		StringBuilder out = new StringBuilder("{");
		FILMS.forEach((name, film) -> {
			out.append(out.length() > 1 ? ",\n" : "").append('"').append(name).append("\": [");
			Play play = new Play();
			film.before.accept(play);
			for (int t = 0; t < film.ticks; t++) {
				film.each.accept(play, t);
				play.tick();
				picture(out.append(t > 0 ? ",\n" : ""), play);
			}
			out.append(']');
		});
		// The two upper ones again, as their wearer sees them.
		out.append(",\n\"eyes\": [");
		Play play = new Play();
		for (int t = 0; t < 120; t++) {
			play.tick();
			out.append(t > 0 ? ",\n" : "").append("{\"arms\": [");
			for (int i = 0; i < ArmChain.ARMS; i += 2) {
				ArmPose pose = play.motion.pose(i, 1f, play.frame(), new ArmPose());
				arm(out.append(i > 0 ? ", " : ""), new ArmChain().solve(ArmChain.socket(i, play.body.depth, new Vector3f()), ArmSight.edge(i, pose, 16f / 9f), play.time, ArmPoses.own(5, i), 200f, ArmChain.Around.NOTHING), pose);
			}
			out.append("]}");
		}
		out.append(']');
		Files.writeString(folder.resolve("frames.json"), out.append("}\n"));
	}

	private static void picture(StringBuilder out, Play play) {
		ArmBody b = play.body;
		out.append(String.format(Locale.ROOT, "{\"body\": [%f, %f, %f, %f], \"crouch\": %b, \"stride\": %f, \"arms\": [", b.x, b.y, b.z, b.yaw, b.crouches, b.stride));
		ArmPose pose = new ArmPose();
		for (int i = 0; i < ArmChain.ARMS; i++) {
			arm(out.append(i > 0 ? ", " : ""), play.chain(i, pose), pose);
		}
		out.append("]}");
	}

	private static void arm(StringBuilder out, ArmChain chain, ArmPose pose) {
		Quaternionf hand = ArmClaw.turned(chain, pose, new Quaternionf());
		numbers(out.append("{\"joints\": "), Arrays.copyOf(chain.joints, 3 * (chain.links + 1)));
		numbers(out.append(", \"turns\": "), Arrays.copyOf(chain.turns, 4 * chain.links));
		numbers(out.append(", \"hidden\": "), chain.hidden);
		if (pose.in > 0f) numbers(out.append(", \"exit\": "), chain.socket.x, chain.socket.y, chain.socket.z, chain.exit.x, chain.exit.y, chain.exit.z, pose.in, chain.goesIn(pose) ? 1 : 0);
		numbers(out.append(", \"hand\": "), hand.x, hand.y, hand.z, hand.w);
		numbers(out.append(", \"fingers\": "), ArmClaw.first(pose.open), ArmClaw.second(pose.open));
		numbers(out.append(", \"light\": "), pose.glow, pose.anger);
		out.append('}');
	}

	private static void numbers(StringBuilder out, float... all) {
		out.append('[');
		for (int i = 0; i < all.length; i++) out.append(i > 0 ? ", " : "").append(String.format(Locale.ROOT, "%.4f", all[i]));
		out.append(']');
	}

	/** Without Gradle, while the movement is being tuned. */
	public static void main(String[] args) throws IOException {
		write(Path.of(args[0]));
	}
}
