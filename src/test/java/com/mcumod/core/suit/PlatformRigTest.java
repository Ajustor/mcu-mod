package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.*;

import com.mcumod.core.suit.PlatformRig.Arm;
import com.mcumod.core.suit.PlatformRig.Load;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

class PlatformRigTest {

	private static final float STEP = 0.25f;
	/** Blocks a tick at most: an elbow swings wider than the hand it follows. */
	private static final float HAND = 0.5f, ELBOW = 0.7f;

	/** A thick line. */
	private record Bone(String name, Vector3f a, Vector3f b, float thick) {
	}

	private static List<Bone> bones(String name, Arm arm) {
		WorkshopArm b = arm.bones();
		return List.of(new Bone(name + " upper", b.foot(), b.elbow(), 0.07f), new Bone(name + " fore", b.elbow(), b.wrist(), 0.055f), new Bone(name + " hand", b.wrist(), b.tip(), 0.03f));
	}

	private static List<List<Bone>> arms(float t) {
		return List.of(bones("carrier 0", PlatformRig.carrier(0, t)), bones("carrier 1", PlatformRig.carrier(1, t)), bones("tool 0", PlatformRig.tool(0, t)), bones("tool 1", PlatformRig.tool(1, t)));
	}

	/** Head, trunk, legs and arms as thick lines. */
	private static List<Bone> body(float t) {
		float p = PlatformRig.PIXEL;
		List<Bone> all = new ArrayList<>(List.of(new Bone("head", new Vector3f(0, 28 * p, 0), new Vector3f(0, 28.5f * p, 0), 4 * p), new Bone("trunk", new Vector3f(-2 * p, 14 * p, 0), new Vector3f(-2 * p, 22 * p, 0), 2 * p),
				new Bone("trunk", new Vector3f(2 * p, 14 * p, 0), new Vector3f(2 * p, 22 * p, 0), 2 * p), new Bone("leg", new Vector3f(2 * p, 2 * p, 0), new Vector3f(2 * p, 12 * p, 0), 2 * p),
				new Bone("leg", new Vector3f(-2 * p, 2 * p, 0), new Vector3f(-2 * p, 12 * p, 0), 2 * p)));
		for (int side = -1; side <= 1; side += 2) {
			Matrix4f at = PlatformRig.arm(side, t);
			all.add(new Bone("arm", at.transformPosition(new Vector3f(side * 6 * p, 22 * p, 0)), at.transformPosition(new Vector3f(side * 6 * p, 14 * p, 0)), 2 * p));
		}
		return all;
	}

	private static float gap(Bone one, Bone two) {
		float least = Float.MAX_VALUE;
		for (int i = 0; i <= 12; i++) {
			Vector3f p = new Vector3f(one.a).lerp(one.b, i / 12f), line = new Vector3f(two.b).sub(two.a);
			float k = Math.max(0f, Math.min(1f, new Vector3f(p).sub(two.a).dot(line) / Math.max(1e-9f, line.lengthSquared())));
			least = Math.min(least, p.distance(line.mul(k).add(two.a)));
		}
		return least - one.thick - two.thick;
	}

	/** How far the hand is held out. */
	private static float wish(WorkshopArm b) {
		return b.foot().distance(b.wrist());
	}

	/** Deepest of each kind of touch, all of them at once: easier to tune than the first one. */
	private static void check(TreeMap<String, String> worst) {
		assertTrue(worst.isEmpty(), () -> String.join("\n", worst.values()));
	}

	private static void note(TreeMap<String, String> worst, TreeMap<String, Float> deepest, String what, float gap, float t) {
		if (gap >= deepest.getOrDefault(what, 0f)) return;
		deepest.put(what, gap);
		worst.put(what, what + " " + gap + " at " + t);
	}

	@Test
	void nothingJumps() {
		TreeMap<String, String> worst = new TreeMap<>();
		TreeMap<String, Float> deepest = new TreeMap<>();
		for (float t = STEP; t <= PlatformRig.ASLEEP; t += STEP) {
			List<List<Bone>> before = arms(t - STEP), now = arms(t);
			for (int i = 0; i < 4; i++) for (int k = 0; k < 3; k++) {
				note(worst, deepest, now.get(i).get(k).name, (k == 0 ? ELBOW : HAND) * STEP - now.get(i).get(k).b.distance(before.get(i).get(k).b), t);
			}
			for (Load load : Load.values()) {
				Vector3f middle = load.middle();
				boolean hidden = PlatformRig.place(load, t).transformPosition(new Vector3f(middle)).y < -0.3f;
				note(worst, deepest, "load " + load, (hidden ? 1.3f : 0.45f) * STEP - PlatformRig.place(load, t).transformPosition(new Vector3f(middle)).distance(PlatformRig.place(load, t - STEP).transformPosition(new Vector3f(middle))), t);
			}
		}
		check(worst);
	}

	@Test
	void armsReachWhatTheyHoldAndKeepTheirLength() {
		TreeMap<String, String> worst = new TreeMap<>();
		TreeMap<String, Float> deepest = new TreeMap<>();
		for (float t = 0; t <= PlatformRig.ASLEEP; t += STEP) for (int pair = 0; pair < 2; pair++) for (int kind = 0; kind < 2; kind++) {
			Arm arm = kind == 0 ? PlatformRig.carrier(pair, t) : PlatformRig.tool(pair, t);
			WorkshopArm.Build build = kind == 0 ? PlatformRig.CARRIER : PlatformRig.TOOL;
			WorkshopArm b = arm.bones();
			assertEquals(build.upper(), b.foot().distance(b.elbow()), 1e-3f);
			assertEquals(build.fore(), b.elbow().distance(b.wrist()), 1e-3f);
			assertEquals(build.hand(), b.wrist().distance(b.tip()), 1e-3f);
			if (!b.reached()) note(worst, deepest, (kind == 0 ? "carrier " : "tool ") + pair + " too short", -1f - wish(b), t);
			for (Load load : Load.values()) {
				if (kind == 1 || load.pair != pair || t < load.taken || t > load.shut) continue;
				Vector3f inLoad = PlatformRig.place(load, t).invert().transformPosition(new Vector3f(b.tip()));
				Vector3f first = PlatformRig.place(load, load.taken).invert().transformPosition(new Vector3f(PlatformRig.carrier(pair, load.taken).bones().tip()));
				note(worst, deepest, load + " slips", 1e-3f - inLoad.distance(first), t);
			}
		}
		check(worst);
	}

	@Test
	void armsGoThroughNothing() {
		TreeMap<String, String> worst = new TreeMap<>();
		TreeMap<String, Float> deepest = new TreeMap<>();
		for (float t = 0; t <= PlatformRig.ASLEEP; t += STEP) {
			List<List<Bone>> arms = arms(t);
			for (int i = 0; i < 4; i++) for (Bone bone : arms.get(i)) {
				for (Bone limb : body(t)) note(worst, deepest, bone.name + " / " + limb.name, gap(bone, limb), t);
				for (int j = i + 1; j < 4; j++) for (Bone other : arms.get(j)) note(worst, deepest, bone.name + " / " + other.name, Math.min(gap(bone, other), gap(other, bone)), t);
				for (Load load : Load.values()) {
					if (i == load.pair && t > load.taken - 4 && t < load.shut + 4 || i == load.pair + 2 && t > load.there - 4 && t < load.shut + 5) continue;
					if (t < 9f) continue; // under the floor
					boolean sleeve = load == Load.RIGHT_ARM || load == Load.LEFT_ARM;
					float p = PlatformRig.PIXEL, wide = load == Load.HELMET ? 4 * p : sleeve ? 2.4f * p : 3 * p, tall = (load == Load.HELMET ? 0.5f : 3.5f) * p;
					Matrix4f at = PlatformRig.place(load, t);
					Vector3f middle = load.middle();
					note(worst, deepest, bone.name + " / " + load, gap(bone, new Bone("", at.transformPosition(new Vector3f(middle).add(0, -tall, 0)), at.transformPosition(new Vector3f(middle).add(0, tall, 0)), wide)), t);
				}
			}
		}
		check(worst);
	}

	@Test
	void theLastFrameIsTheWornSuit() {
		for (Load load : Load.values()) for (float t = load.shut; t <= PlatformRig.ASLEEP; t += 1f) {
			int side = load == Load.RIGHT_ARM ? 1 : load == Load.LEFT_ARM ? -1 : 0;
			Matrix4f worn = side == 0 ? new Matrix4f() : PlatformRig.arm(side, t);
			assertTrue(worn.equals(PlatformRig.place(load, t), 1e-4f), load + " at " + t);
			for (int plate = 0; plate < load.plates; plate++) assertEquals(0f, PlatformRig.open(load, plate, t), 1e-4f);
		}
	}

	@Test
	void nothingSticksOutAtRest() {
		for (float t : new float[]{0f, PlatformRig.ASLEEP}) {
			for (List<Bone> arm : arms(t)) for (Bone bone : arm) for (Vector3f end : List.of(bone.a, bone.b)) {
				assertTrue(end.y < -0.1f, bone.name + " " + end);
				assertEquals(PlatformRig.RING, Math.hypot(end.x, end.z), 0.13, bone.name);
			}
			for (int hatch = 0; hatch < 4; hatch++) {
				assertEquals(0f, PlatformRig.hatch(hatch, t));
				assertTrue(PlatformRig.rack(hatch, t) < -0.9f);
			}
		}
	}

	/** For tools/preview_platform.py. */
	@Test
	@EnabledIfEnvironmentVariable(named = "MCU_PLATFORM_PICTURES", matches = ".+")
	void pictures() throws Exception {
		PlatformPictures.write(Path.of("build", "platform"));
	}
}
