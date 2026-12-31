package com.mcumod.client.fx;

import com.mcumod.client.OldWorld;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Light that runs along something, and stays on whoever it touches while they move: the charged threads, the suit that keeps a blow. */
final class ComboWires {

	/** Ticks the lightning takes from one to the next, how long a thread goes on glowing, and how long it takes to go out. */
	static final int RUNS = 3, HOLDS = 24;
	private static final float GOES = 10;
	/** A thread is made of that many strands, of so many pieces. */
	private static final int STRANDS = 4, PIECES = 14;
	/** Light over a suit: how many streaks, of how many pieces; how long they run, and how much of the way each one covers. */
	private static final int STREAKS = 9, STEPS = 18;
	private static final float SPREADS = 11, LENGTH = 0.55f;

	private record Thread(int from, int to, int rgb, long since) {
	}

	/** What runs around somebody held by one of these threads. */
	private record Crackle(int around, int rgb, long since) {
	}

	/** @param ways each its points on the body: turned from the front of it, and up from the feet */
	private record Streaks(int body, int rgb, long since, List<double[][]> ways) {
	}

	private static final List<Thread> THREADS = new ArrayList<>();
	private static final List<Crackle> CRACKLING = new ArrayList<>();
	private static final List<Streaks> STREAKING = new ArrayList<>();

	private ComboWires() {
	}

	static void register() {
		OldWorld.forget(() -> {
			THREADS.clear();
			CRACKLING.clear();
			STREAKING.clear();
		});
	}

	static boolean isEmpty() {
		return THREADS.isEmpty() && CRACKLING.isEmpty() && STREAKING.isEmpty();
	}

	/** For the scenes. */
	static int threads() {
		return THREADS.size();
	}

	static int streaking() {
		return STREAKING.size();
	}

	static void thread(ClientLevel level, Entity from, Entity to, int rgb, int delay) {
		THREADS.add(new Thread(from.getId(), to.getId(), rgb, level.getGameTime() + delay));
	}

	static void crackle(ClientLevel level, Entity around, int rgb, int delay) {
		CRACKLING.add(new Crackle(around.getId(), rgb, level.getGameTime() + delay));
	}

	/** @param at where it starts, from the feet */
	static void streaks(ClientLevel level, Player body, Vec3 at, int rgb) {
		RandomSource random = level.getRandom();
		Vec3 on = at.yRot(body.yBodyRot * Mth.DEG_TO_RAD);
		double turn = Math.atan2(on.x, on.z), up = Mth.clamp(at.y, 0.3, 1.7);
		List<double[][]> ways = new ArrayList<>();
		for (int i = 0; i < STREAKS; i++) {
			double[][] way = new double[STEPS + 1][];
			double part = i * Math.PI * 2 / STREAKS, turns = Math.cos(part) * 2.6, climbs = Math.sin(part) * 1.2, a = turn, h = up;
			for (int k = 0; k <= STEPS; k++) {
				way[k] = new double[]{a, Mth.clamp(h, 0.08, 1.86)};
				// Now along, now across, as the seams of the suit do.
				boolean across = (k / 2 + i) % 2 == 0;
				a += turns / STEPS * (across ? 1.7 : 0.3) + (random.nextDouble() - 0.5) * 0.06;
				h += climbs / STEPS * (across ? 0.3 : 1.7) + (random.nextDouble() - 0.5) * 0.03;
			}
			ways.add(way);
		}
		STREAKING.add(new Streaks(body.getId(), rgb, level.getGameTime(), ways));
	}

	static void draw(ClientLevel level, SubmitNodeCollector out, PoseStack pose, Vec3 camera, float partial, boolean inside, Entity viewer) {
		float now = level.getGameTime() + partial;
		THREADS.removeIf(t -> now >= t.since + RUNS + HOLDS || now < t.since - 60);
		for (Thread t : THREADS) {
			Entity from = level.getEntity(t.from), to = level.getEntity(t.to);
			if (now < t.since || from == null || to == null) continue;
			float age = now - t.since, runs = Math.min(1f, age / RUNS), strong = Math.clamp((RUNS + HOLDS - age) / GOES, 0f, 1f) * (0.72f + 0.28f * Mth.sin(age * 1.9f + t.to));
			thread(out, pose, middle(from, partial).subtract(camera), middle(to, partial).subtract(camera), t, runs, strong, age);
		}
		CRACKLING.removeIf(c -> now >= c.since + RUNS + HOLDS || now < c.since - 60);
		for (Crackle c : CRACKLING) {
			Entity around = level.getEntity(c.around);
			if (now < c.since || around == null) continue;
			float strong = Math.clamp((RUNS + HOLDS - (now - c.since)) / GOES, 0f, 1f);
			crackle(out, pose, around, around.getPosition(partial).subtract(camera), RandomSource.create((long) (now / 2) * 31 + c.around), c.rgb, strong);
		}
		STREAKING.removeIf(s -> now >= s.since + SPREADS + 4);
		for (Streaks s : STREAKING) {
			if (!(level.getEntity(s.body) instanceof Player body) || inside && body == viewer) continue;
			Vec3 feet = body.getPosition(partial).subtract(camera);
			float yaw = -Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot) * Mth.DEG_TO_RAD, age = now - s.since, head = age / SPREADS * (1 + LENGTH);
			List<Vec3> bright = new ArrayList<>(), dim = new ArrayList<>();
			for (double[][] way : s.ways) {
				for (int k = 0; k < STEPS; k++) {
					float place = (k + 0.5f) / STEPS, behind = head - place;
					if (behind < 0 || behind > LENGTH) continue;
					List<Vec3> ends = behind < LENGTH * 0.45f ? bright : dim;
					ends.add(feet.add(on(way[k]).yRot(yaw)));
					ends.add(feet.add(on(way[k + 1]).yRot(yaw)));
				}
			}
			if (!dim.isEmpty()) BeamRenderer.threads(pose, out, dim, s.rgb, 0.035f, 0.7f);
			if (!bright.isEmpty()) {
				BeamRenderer.threads(pose, out, bright, s.rgb, 0.075f);
				BeamRenderer.threads(pose, out, bright, 0xEFE2FF, 0.028f);
			}
		}
	}

	private static Vec3 middle(Entity of, float partial) {
		return of.getPosition(partial).add(0, of.getBbHeight() * 0.55, 0);
	}

	/** Strands that part in the middle and hang a little, lit from one end to the other. */
	private static void thread(SubmitNodeCollector out, PoseStack pose, Vec3 from, Vec3 to, Thread t, float runs, float strong, float age) {
		double length = from.distanceTo(to);
		Vec3 side = to.subtract(from).cross(new Vec3(0, 1, 0));
		side = side.lengthSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : side.normalize();
		List<Vec3> strands = new ArrayList<>(), core = new ArrayList<>();
		for (int s = 0; s < STRANDS; s++) {
			double apart = (s - (STRANDS - 1) / 2.0) * 0.16, sags = 0.05 + 0.05 * (s * 7 % STRANDS);
			Vec3 last = null;
			for (int k = 0; k <= PIECES && k <= runs * PIECES + 1; k++) {
				double p = Math.min(runs, k / (double) PIECES), bow = 4 * p * (1 - p);
				Vec3 at = from.lerp(to, p).add(side.scale(apart * bow)).subtract(0, sags * length * 0.35 * bow, 0);
				if (last != null) {
					(s == 1 ? core : strands).add(last);
					(s == 1 ? core : strands).add(at);
				}
				last = at;
			}
		}
		if (!strands.isEmpty()) BeamRenderer.threads(pose, out, strands, t.rgb, 0.05f, strong);
		for (int k = 0; k + 1 < core.size(); k += 2) BeamRenderer.beam(pose, out, core.get(k), core.get(k + 1), t.rgb, 0.085f, strong);
		// And the lightning around it, never twice the same way.
		RandomSource random = RandomSource.create((long) (age / 2) * 31 + t.to);
		List<Vec3> leaps = new ArrayList<>();
		for (int k = 0; k + 1 < core.size(); k += 2) {
			leaps.add(k == 0 ? core.get(k) : leaps.getLast());
			leaps.add(core.get(k + 1).add((random.nextDouble() - 0.5) * 0.5, (random.nextDouble() - 0.5) * 0.6, (random.nextDouble() - 0.5) * 0.5));
		}
		if (!leaps.isEmpty()) BeamRenderer.threads(pose, out, leaps, 0xDCEBFF, 0.035f, strong);
		// What runs on along it, again and again.
		double p = runs < 1 ? runs : age * 0.09 % 1, bow = 4 * p * (1 - p);
		Vec3 bead = from.lerp(to, p).add(side.scale(-0.08 * bow)).subtract(0, 0.2 * length * 0.35 * bow, 0);
		Vec3 along = to.subtract(from).normalize().scale(0.22);
		BeamRenderer.beam(pose, out, bead.subtract(along), bead.add(along), t.rgb, 0.2f, strong);
	}

	private static void crackle(SubmitNodeCollector out, PoseStack pose, Entity around, Vec3 feet, RandomSource random, int rgb, float strong) {
		double far = around.getBbWidth() * 0.5 + 0.14, high = around.getBbHeight();
		List<Vec3> ends = new ArrayList<>();
		for (int arc = 0; arc < 6; arc++) {
			double a = random.nextDouble() * Math.PI * 2, h = high * (0.1 + 0.8 * random.nextDouble()), way = random.nextBoolean() ? 1 : -1;
			Vec3 last = null;
			for (int k = 0; k < 5; k++) {
				Vec3 at = feet.add(Math.cos(a) * far, h, Math.sin(a) * far);
				if (last != null) {
					ends.add(last);
					ends.add(at);
				}
				last = at;
				a += way * (0.25 + 0.4 * random.nextDouble());
				h = Math.clamp(h + (random.nextDouble() - 0.5) * high * 0.24, 0.05, high);
			}
		}
		BeamRenderer.threads(pose, out, ends, rgb, 0.055f, strong);
		BeamRenderer.threads(pose, out, ends, 0xE8F2FF, 0.022f, strong);
	}

	/** On the outside of a body made of boxes. */
	private static Vec3 on(double[] point) {
		double h = point[1], wide = h < 0.72 ? 0.27 : h < 1.42 ? 0.5 : 0.28, deep = h < 1.42 ? 0.18 : 0.28;
		double x = Math.sin(point[0]), z = Math.cos(point[0]), far = Math.max(Math.abs(x) / wide, Math.abs(z) / deep);
		return new Vec3(x / far, h, z / far).multiply(1.06, 1, 1.12);
	}
}
