package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.*;

import com.mcumod.core.suit.LineRig.Form;
import com.mcumod.core.suit.LineRig.Size;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

class LineRigTest {

	private static final float STEP = 0.25f, P = LineRig.PIXEL;
	/** Blocks a tick at most: of a hand and an elbow, of a piece, of the press, of the hoist. */
	private static final float HAND = 0.25f, ELBOW = 0.32f, PIECE = 0.17f, PRESS = 0.22f, HOIST = 0.2f;

	/** A thick line. */
	private record Bone(String name, Vector3f a, Vector3f b, float thick) {
	}

	/** Upright in its own space. */
	private record Box(String name, Vector3f low, Vector3f high, Matrix4f into) {

		private Box(String name, float x1, float y1, float z1, float x2, float y2, float z2) {
			this(name, new Vector3f(x1, y1, z1), new Vector3f(x2, y2, z2), new Matrix4f());
		}

		private float gap(Vector3f point) {
			Vector3f p = into.transformPosition(new Vector3f(point)), out = new Vector3f(low).sub(p).max(new Vector3f(p).sub(high));
			float inside = Math.min(0f, Math.max(out.x, Math.max(out.y, out.z)));
			return out.max(new Vector3f()).length() + inside;
		}
	}

	private static List<Bone> bones(int which, WorkshopArm b) {
		String name = which == 0 ? "driver" : "welder";
		return List.of(new Bone(name + " upper", b.foot(), b.elbow(), 0.055f), new Bone(name + " fore", b.elbow(), b.wrist(), 0.045f), new Bone(name + " hand", b.wrist(), b.tip(), 0.03f));
	}

	private static float gap(Bone bone, Box box) {
		float least = Float.MAX_VALUE;
		for (int i = 0; i <= 24; i++) least = Math.min(least, box.gap(new Vector3f(bone.a).lerp(bone.b, i / 24f)));
		return least - bone.thick;
	}

	private static float gap(Bone one, Bone two) {
		float least = Float.MAX_VALUE;
		for (int i = 0; i <= 24; i++) {
			Vector3f p = new Vector3f(one.a).lerp(one.b, i / 24f), line = new Vector3f(two.b).sub(two.a);
			float k = Math.max(0f, Math.min(1f, new Vector3f(p).sub(two.a).dot(line) / Math.max(1e-9f, line.lengthSquared())));
			least = Math.min(least, p.distance(line.mul(k).add(two.a)));
		}
		return least - one.thick - two.thick;
	}

	/** What a piece fills: a trunk and two sleeves, two legs, a head; in pixels, a little less than its plates. */
	private static List<Box> body(Size size, SuitPiece piece, Matrix4f at) {
		Form form = size.of(piece);
		boolean wide = size == Size.WIDE;
		List<Vector3f[]> all = new ArrayList<>();
		if (piece == SuitPiece.CHEST) {
			float trunk = wide ? 7 : 4, deep = wide ? 5 : 2.4f, sleeve = wide ? 4.5f : 2.4f;
			all.add(new Vector3f[]{new Vector3f(-trunk, wide ? 15 : 12, -deep), new Vector3f(trunk, 24.5f, deep)});
			for (int side = -1; side <= 1; side += 2) {
				float a = side * trunk, b = side * (form.halfX() - 0.4f);
				all.add(new Vector3f[]{new Vector3f(Math.min(a, b), form.low(), -sleeve), new Vector3f(Math.max(a, b), wide ? 28 : 24.5f, sleeve)});
			}
		} else if (piece == SuitPiece.HELMET) all.add(new Vector3f[]{new Vector3f(-4.3f, form.low(), -4.6f), new Vector3f(4.3f, 32.4f, 4.6f)});
		else all.add(new Vector3f[]{new Vector3f(0.6f - form.halfX(), form.low(), -2.2f), new Vector3f(form.halfX() - 0.6f, form.top() - 0.4f, 2.2f)});
		List<Box> boxes = new ArrayList<>();
		for (Vector3f[] one : all) boxes.add(new Box("piece", one[0].mul(P), one[1].mul(P), new Matrix4f(at).invert()));
		return boxes;
	}

	/** What does not depend on the piece, and what moves. */
	private static List<Box> machine(Size size, SuitPiece piece, float t) {
		float gate = LineRig.gate(t), hoist = LineRig.hoist(t), half = LineRig.GATE_HALF, press = LineRig.press(t);
		return List.of(new Box("belt", LineRig.END, 0f, -0.6f, 2.5f, LineRig.BELT - 0.02f, 0.6f), new Box("bench", -0.85f, 0f, 0.625f, 2.5f, LineRig.RAIL_Y - 0.09f, 1f),
				new Box("columns", LineRig.PRESS - 0.5f, 0f, 0.62f, LineRig.PRESS + 0.5f, 2.42f, 1f), new Box("press", LineRig.PRESS - 0.56f, press, -0.5f, LineRig.PRESS + 0.56f, press + 0.16f, 0.62f),
				new Box("beam", -2.4f, LineRig.BEAM, -0.08f, 1.2f, 2.6f, 0.08f), new Box("back", -2.5f, 0f, 0.8f, -1.15f, 1.95f, 1f),
				new Box("gate", gate - 0.03f, LineRig.BELT, half, gate + 0.03f, 2.17f, half + 0.06f), new Box("gate", gate - 0.03f, LineRig.BELT, -half - 0.06f, gate + 0.03f, 2.17f, -half),
				new Box("gate", gate - 0.03f, LineRig.GATE_TOP, -half, gate + 0.03f, 2.17f, half), new Box("hoist", hoist - 0.2f, LineRig.magnet(size, piece, t), -0.15f, hoist + 0.2f, LineRig.BEAM, 0.15f));
	}

	/** Deepest of each kind of touch, all of them at once: easier to tune than the first one. */
	private static final class Worst {
		private final Map<String, Float> deepest = new HashMap<>();
		private final TreeMap<String, String> words = new TreeMap<>();

		void note(String what, float gap, float t) {
			if (gap >= deepest.getOrDefault(what, 0f)) return;
			deepest.put(what, gap);
			words.put(what, what + " " + gap + " at " + t);
		}

		void check() {
			assertTrue(words.isEmpty(), () -> String.join("\n", words.values()));
		}
	}

	private interface Look {
		void at(Size size, SuitPiece piece, float t, String name);
	}

	private static void all(Look look) {
		for (Size size : Size.values()) for (SuitPiece piece : SuitPiece.values()) for (float t = 0f; t <= LineSequence.TICKS; t += STEP) look.at(size, piece, t, size + " " + piece + ": ");
	}

	@Test
	void nothingJumps() {
		Worst worst = new Worst();
		all((size, piece, t, name) -> {
			if (t == 0f) return;
			float b = t - STEP;
			for (int arm = 0; arm < 2; arm++) {
				WorkshopArm now = LineRig.arm(size, piece, arm, t).bones(), before = LineRig.arm(size, piece, arm, b).bones();
				worst.note(name + "elbow " + arm, ELBOW * STEP - now.elbow().distance(before.elbow()), t);
				worst.note(name + "tip " + arm, HAND * STEP - now.tip().distance(before.tip()), t);
			}
			for (float x : new float[]{-1f, 0f, 1f}) {
				Vector3f foot = new Vector3f(x * size.of(piece).halfX() * P, size.of(piece).low() * P, 0f);
				worst.note(name + "piece", PIECE * STEP - LineRig.place(size, piece, t).transformPosition(new Vector3f(foot)).distance(LineRig.place(size, piece, b).transformPosition(new Vector3f(foot))), t);
			}
			worst.note(name + "press", PRESS * STEP - Math.abs(LineRig.press(t) - LineRig.press(b)), t);
			worst.note(name + "gate", HOIST * STEP - Math.abs(LineRig.gate(t) - LineRig.gate(b)), t);
			worst.note(name + "hoist", HOIST * STEP - Math.abs(LineRig.hoist(t) - LineRig.hoist(b)), t);
			worst.note(name + "magnet", HOIST * STEP - Math.abs(LineRig.magnet(size, piece, t) - LineRig.magnet(size, piece, b)), t);
			assertTrue(LineRig.belt(t) >= LineRig.belt(b), "the belt never goes back");
		});
		worst.check();
	}

	/** One piece ends where the next begins, and at rest. */
	@Test
	void goesRound() {
		for (Size size : Size.values()) for (SuitPiece piece : SuitPiece.values()) for (SuitPiece next : SuitPiece.values()) {
			float end = LineSequence.TICKS;
			assertEquals(LineRig.press(0f), LineRig.press(end), 1e-4f);
			assertEquals(LineRig.gate(0f), LineRig.gate(end), 1e-4f);
			assertEquals(LineRig.hoist(0f), LineRig.hoist(end), 1e-4f);
			assertEquals(LineRig.magnet(size, next, 0f), LineRig.magnet(size, piece, end), 1e-4f);
			assertEquals(LineRig.disc(0f), LineRig.disc(end), 1e-4f);
			float slats = (LineRig.belt(end) - LineRig.belt(0f)) / LineRig.PITCH;
			assertEquals(Math.round(slats), slats, 1e-3f);
			if (next.ordinal() == piece.ordinal() + 1) assertEquals(LineRig.post(next, 0f), LineRig.post(piece, end), 1e-4f);
			for (int arm = 0; arm < 2; arm++) {
				WorkshopArm a = LineRig.arm(size, next, arm, 0f).bones(), b = LineRig.arm(size, piece, arm, end).bones();
				assertEquals(0f, a.elbow().distance(b.elbow()) + a.tip().distance(b.tip()), 1e-4f);
			}
		}
	}

	@Test
	void armsReachWhatTheyWorkOnAndKeepTheirLength() {
		Worst worst = new Worst();
		all((size, piece, t, name) -> {
			for (int arm = 0; arm < 2; arm++) {
				WorkshopArm b = LineRig.arm(size, piece, arm, t).bones();
				assertEquals(LineRig.ARM.upper(), b.foot().distance(b.elbow()), 1e-3f);
				assertEquals(LineRig.ARM.fore(), b.elbow().distance(b.wrist()), 1e-3f);
				assertEquals(LineRig.ARM.hand(), b.wrist().distance(b.tip()), 1e-3f);
				if (!b.reached()) worst.note(name + "too short " + arm, -b.foot().distance(b.wrist()), t);
				assertTrue(b.elbow().y < 2.4f, "higher than the machine");
				worst.note(name + "elbow behind the machine " + arm, 1f - b.elbow().z, t);
			}
		});
		for (Size size : Size.values()) for (SuitPiece piece : SuitPiece.values()) for (int i = 0; i < LineRig.TOUCHES; i++) {
			float[] at = size.of(piece).touches()[i];
			LineRig.Arm arm = LineRig.arm(size, piece, LineRig.arm(i), LineRig.at(i) + 1f);
			assertEquals(1f, arm.hold());
			assertEquals(0f, arm.bones().tip().distance(LineRig.place(size, piece, LineRig.at(i) + 1f).transformPosition(new Vector3f(at[0], at[1], at[2]).mul(P))), 2e-3f);
			assertEquals(1f, LineRig.open(i, LineRig.at(i) - 4f));
			assertEquals(0f, LineRig.open(i, LineRig.at(i) + 2f));
		}
		worst.check();
	}

	@Test
	void armsGoThroughNothing() {
		Worst worst = new Worst();
		all((size, piece, t, name) -> {
			List<Box> things = new ArrayList<>(machine(size, piece, t));
			if (t > LineRig.DRAWN) things.addAll(body(size, piece, LineRig.place(size, piece, t)));
			for (SuitPiece there : SuitPiece.values()) if (there.ordinal() < piece.ordinal()) things.addAll(body(size, there, LineRig.stand()));
			List<List<Bone>> arms = List.of(bones(0, LineRig.arm(size, piece, 0, t).bones()), bones(1, LineRig.arm(size, piece, 1, t).bones()));
			for (List<Bone> arm : arms) for (Bone bone : arm) for (Box box : things) {
				if (box.name.equals("bench") && bone.name.endsWith("upper")) continue; // it stands on it
				boolean touches = box.name.equals("piece") && bone.name.endsWith("hand");
				worst.note(name + bone.name + " / " + box.name, gap(bone, box) + (touches ? 0.07f : 0f), t);
			}
			for (Bone one : arms.get(0)) for (Bone two : arms.get(1)) worst.note(name + one.name + " / " + two.name, Math.min(gap(one, two), gap(two, one)), t);
		});
		worst.check();
	}

	/** Neither the press nor the gate, the hoist, the belt or what is already on the stand. */
	@Test
	void thePieceGoesThroughNothing() {
		Worst worst = new Worst();
		all((size, piece, t, name) -> {
			if (t < LineRig.DRAWN) return;
			Matrix4f at = LineRig.place(size, piece, t);
			List<Box> things = new ArrayList<>(machine(size, piece, t));
			things.removeIf(box -> box.name.equals("hoist") && t > 326f || box.name.equals("belt") && LineRig.hoist(t) > -1f || box.name.equals("press") && t < 92f);
			for (SuitPiece there : SuitPiece.values()) {
				// They slide one into the other as it comes down.
				if (there.ordinal() < piece.ordinal() && t < 363f) things.addAll(body(size, there, LineRig.stand()));
			}
			for (Box part : body(size, piece, at)) for (int i = 0; i < 125; i++) {
				Vector3f p = at.transformPosition(new Vector3f(part.low).lerp(part.high, 1f).set(part.low.x + (part.high.x - part.low.x) * (i % 5) / 4f,
						part.low.y + (part.high.y - part.low.y) * (i / 5 % 5) / 4f, part.low.z + (part.high.z - part.low.z) * (i / 25) / 4f));
				for (Box box : things) worst.note(name + box.name, box.gap(p) + 0.005f, t);
			}
		});
		worst.check();
	}

	@Test
	void theGateAndTheHoistKeepClear() {
		Worst worst = new Worst();
		all((size, piece, t, name) -> {
			if (LineRig.magnet(size, piece, t) < 2.17f || LineRig.hoist(t) > -1f) worst.note(name + "gate / hoist", LineRig.gate(t) - LineRig.hoist(t) - 0.22f, t);
			if (t > 300f && t < 326f) worst.note(name + "gate / hoist up", LineRig.gate(t) - LineRig.hoist(t) - 0.22f, t);
			if (LineRig.press(t) < 2.17f) worst.note(name + "gate / press", LineRig.PRESS - 0.56f - LineRig.gate(t) - 0.03f, t);
			assertTrue(LineRig.magnet(size, piece, t) + 0.06f <= LineRig.BEAM - 0.1f, "the hoist goes into its beam");
		});
		worst.check();
	}

	/** Nothing of the machine is wider or higher than what it is said to take. */
	@Test
	void thePieceEndsOnTheStand() {
		for (Size size : Size.values()) for (SuitPiece piece : SuitPiece.values()) for (float t = LineRig.PLACED; t <= LineSequence.TICKS; t++) {
			assertTrue(LineRig.stand().equals(LineRig.place(size, piece, t), 1e-4f));
			for (int i = 0; i < LineRig.TOUCHES; i++) assertEquals(0f, LineRig.open(i, t));
			assertEquals(1f, LineRig.lamps(t));
			assertEquals(0f, LineRig.heat(t));
		}
	}

	/** For tools/preview_line.py. */
	@Test
	@EnabledIfEnvironmentVariable(named = "MCU_LINE_PICTURES", matches = ".+")
	void pictures() throws Exception {
		LinePictures.write(Path.of("build", "line"));
	}
}
