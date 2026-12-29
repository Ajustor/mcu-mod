package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.suit.CaseRig.Limb;
import com.mcumod.core.suit.PlateSequence.Plate;
import com.mcumod.core.suit.PodRig.Arm;
import com.mcumod.core.suit.PodRig.Group;
import com.mcumod.core.suit.PodRig.Holder;
import com.mcumod.core.suit.PodRig.Load;
import com.mcumod.core.suit.PodRig.Shell;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.function.Function;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class PodSequenceTest {

	private static final float STEP = 0.02f;
	/** The whole suit on somebody who stands, then who falls, and some of it: no breastplate, nothing else, boots alone. */
	private static final List<Load> LOADS = List.of(Load.WHOLE, new Load(EnumSet.allOf(SuitPiece.class), new Vector3f(0f, 0f, 1f), 0f), new Load(EnumSet.of(SuitPiece.HELMET, SuitPiece.LEGS), new Vector3f(0f, -1f, 0f), 0f),
			new Load(EnumSet.of(SuitPiece.CHEST), new Vector3f(0f, 0f, 1f), 0f), new Load(EnumSet.of(SuitPiece.BOOTS), new Vector3f(0f, -1f, 0f), 0f));
	/** Farthest anything goes in one step: the pod comes and goes at some three blocks a tick, then the quickest is an arm that folds, and
	 * more so the one that had the helmet of a suit without a breastplate, which it held across the empty place. */
	private static final float DIVE = 60f * STEP, FAR = 24f * STEP, ACROSS = 32f * STEP;

	/** A body held out as the sequence wants it, its arms and legs spread. */
	private static Function<Limb, Matrix4f> body(float t) {
		return limb -> {
			float s = Math.signum(limb.x);
			Matrix4f at = new Matrix4f().translation(limb.x, limb.y, 0f);
			return switch (limb) {
				case RIGHT_ARM, LEFT_ARM -> at.rotateZ(-s * PodSequence.arms(t) * PodSequence.held(t));
				case RIGHT_LEG, LEFT_LEG -> at.rotateZ(-s * PodSequence.legs(t) * PodSequence.held(t));
				default -> at;
			};
		};
	}

	/** Everything there is at that moment, each by its name. */
	private static List<Matrix4f> all(float t, Function<Limb, Matrix4f> body) {
		return all(t, body, Load.WHOLE);
	}

	private static List<Matrix4f> all(float t, Function<Limb, Matrix4f> body, Load load) {
		List<Matrix4f> all = new ArrayList<>();
		for (Group group : Group.values()) all.add(PodRig.place(group, t, body, load));
		for (Shell shell : Shell.values()) all.add(PodRig.place(shell, t, body.apply(Limb.BODY), load));
		for (Holder holder : Holder.values()) {
			Arm arm = PodRig.arm(holder, t, body, load);
			all.addAll(List.of(arm.bone(), arm.fore(), arm.shoulder(), arm.elbow(), arm.claw()));
		}
		all.add(PodRig.rail(t, body, load));
		return all;
	}

	@Test
	void oneThingAfterTheOther() {
		float[] all = {0f, PodSequence.MATCH, PodSequence.DOORS, PodSequence.THERE, PodSequence.OUT, PodSequence.UNFOLD, PodSequence.PRESS, PodSequence.BACK, PodSequence.ARMS, PodSequence.LEGS, PodSequence.HELMET, PodSequence.MASK, PodSequence.SHUTS, PodSequence.LOCK, PodSequence.EYES, PodSequence.THRUST, PodSequence.GONE};
		for (int i = 1; i < all.length; i++) assertTrue(all[i] > all[i - 1], "moment " + i);
		assertEquals(60, PodSequence.LENGTH, "three seconds to the mask");
		assertEquals(PodSequence.LENGTH, PodSequence.inPlace(SuitPiece.HELMET), 1e-4f, "shut then");
		assertTrue(PodSequence.PRESS - PodSequence.UNFOLD - 6f >= 8f, "the open suit is seen for that long between the pod and its owner");
	}

	@Test
	void theTorsoThenTheArmsThenTheLegsAndTheMaskAfterAll() {
		Plate[] order = {Plate.RIGHT_DOOR, Plate.LEFT_DOOR, Plate.RIGHT_SLEEVE, Plate.LEFT_SLEEVE, Plate.RIGHT_CUFF, Plate.LEFT_CUFF, Plate.RIGHT_LEG, Plate.LEFT_LEG, Plate.RIGHT_HEEL, Plate.LEFT_HEEL, Plate.VISOR};
		for (int i = 1; i < order.length; i++) assertTrue(PodSequence.shuts(order[i]) > PodSequence.shuts(order[i - 1]), order[i] + " after " + order[i - 1]);
		for (Plate plate : Plate.values()) {
			if (plate != Plate.VISOR) assertEquals(0f, PodSequence.open(plate, PodSequence.MASK), 1e-4f, plate + " has shut before the mask falls");
			if (plate != Plate.NAPE) assertEquals(1f, PodSequence.open(plate, PodSequence.PRESS), 1e-4f, plate + " is wide open when it goes for the back");
			assertEquals(0f, PodSequence.open(plate, PodSequence.OUT), 1e-4f, plate + " is shut in the pod");
		}
		for (SuitPiece piece : SuitPiece.values()) {
			assertTrue(PodSequence.covers(piece) >= PodSequence.BACK && PodSequence.inPlace(piece) > PodSequence.covers(piece));
			if (piece != SuitPiece.HELMET) assertTrue(PodSequence.inPlace(piece) < PodSequence.MASK, piece + " is worn before the mask falls");
		}
		assertTrue(PodSequence.inPlace(SuitPiece.HELMET) <= PodSequence.THRUST);
		assertEquals(0f, PodSequence.thrusters(PodSequence.LOCK));
		assertEquals(0f, PodSequence.eyes(PodSequence.LOCK));
		assertEquals(1f, PodSequence.thrusters(PodSequence.GONE));
		assertEquals(1f, PodSequence.eyes(PodSequence.GONE));
	}

	@Test
	void nothingEverBends() {
		for (float t = 0f; t <= PodSequence.GONE; t += 0.25f) for (Load load : LOADS) for (Matrix4f at : all(t, body(t), load)) {
			Vector3f x = at.transformDirection(new Vector3f(1f, 0f, 0f)), y = at.transformDirection(new Vector3f(0f, 1f, 0f)), z = at.transformDirection(new Vector3f(0f, 0f, 1f));
			for (Vector3f axis : new Vector3f[]{x, y, z}) assertEquals(1f, axis.length(), 1e-3f, "at " + t);
			assertEquals(1f, x.cross(y, new Vector3f()).dot(z), 1e-3f, "at " + t);
		}
	}

	@Test
	void nothingJumps() {
		List<String> jumps = new ArrayList<>();
		for (Load load : LOADS) jumps.addAll(jumps(load));
		assertTrue(jumps.isEmpty(), String.join("\n", jumps.subList(0, Math.min(40, jumps.size()))));
	}

	private static List<String> jumps(Load load) {
		List<String> jumps = new ArrayList<>();
		List<Matrix4f> before = all(0f, body(0f), load);
		for (float t = STEP; t <= PodSequence.GONE; t += STEP) {
			List<Matrix4f> now = all(t, body(t), load);
			for (int i = 0; i < now.size(); i++) for (Vector3f corner : new Vector3f[]{new Vector3f(4f, 0f, 2f), new Vector3f(-4f, 9f, -2f)}) {
				float far = now.get(i).transformPosition(corner, new Vector3f()).distance(before.get(i).transformPosition(corner, new Vector3f()));
				if (!(far < (t < PodSequence.THERE || t > PodSequence.LEAVES ? DIVE : load.holds(Holder.RIGHT_ARM) == Group.HELMET ? ACROSS : FAR))) jumps.add("number " + i + " at " + t + ": " + far);
			}
			before = now;
			for (Plate plate : Plate.values()) if (Math.abs(PodSequence.open(plate, t) - PodSequence.open(plate, t - STEP)) > 0.03f) jumps.add(plate + " at " + t);
			for (Function<Float, Float> channel : List.<Function<Float, Float>>of(PodSequence::held, PodSequence::arms, PodSequence::legs, PodSequence::jets)) if (Math.abs(channel.apply(t) - channel.apply(t - STEP)) > 0.02f) jumps.add("body at " + t);
		}
		return jumps;
	}

	@Test
	void itGoesWithTheBody() {
		// Flat on their front, far away, turned: the very same picture, only moved. That is what keeps it smooth in a fall.
		Matrix4f fall = new Matrix4f().translation(300f, -900f, 40f).rotateY(0.7f).rotateX((float) Math.PI / 2);
		for (float t = 0f; t <= PodSequence.GONE; t += 0.5f) {
			Function<Limb, Matrix4f> body = body(t);
			List<Matrix4f> standing = all(t, body), falling = all(t, limb -> new Matrix4f(fall).mul(body.apply(limb)));
			for (int i = 0; i < standing.size(); i++) for (Vector3f corner : new Vector3f[]{new Vector3f(4f, 0f, 2f), new Vector3f(-4f, 9f, -2f)}) {
				Vector3f there = fall.transformPosition(standing.get(i).transformPosition(corner, new Vector3f()));
				assertTrue(there.distance(falling.get(i).transformPosition(corner, new Vector3f())) < 0.02f, "number " + i + " at " + t);
			}
		}
	}

	@Test
	void theLastFrameIsTheSuitOnTheBody() {
		for (float t : new float[]{PodSequence.MASK, PodSequence.LENGTH}) for (Group group : Group.values()) {
			assertTrue(PodRig.place(group, t, body(t), Load.WHOLE).equals(body(t).apply(group.limb), 1e-4f), group + " is on its limb");
		}
		for (float open : PodSequence.open(PodSequence.LENGTH)) assertEquals(0f, open);
		assertFalse(PodRig.isOpen(PodSequence.LENGTH), "the pod has shut on its arms");
		assertFalse(PodRig.isRailSeen(PodSequence.MASK, Load.WHOLE));
		assertEquals(0f, PodSequence.held(0f), 1e-4f);
		assertEquals(0f, PodSequence.held(PodSequence.LENGTH), 1e-4f, "they have their limbs back");
	}

	@Test
	void thePodComesFromBehindKeepsItsPlaceThenLeavesForTheSky() {
		assertTrue(PodRig.pod(0f, Load.WHOLE).m32() > 200f, "from some fifteen blocks behind, which is above in a fall");
		assertTrue(PodRig.pod(1f, Load.WHOLE).transformDirection(new Vector3f(0f, -1f, 0f)).z < -0.9f, "nose first");
		Matrix4f there = PodRig.pod(PodSequence.THERE, Load.WHOLE);
		assertTrue(there.equals(new Matrix4f().translation(0f, -PodRig.LIFTED, PodRig.AWAY), 1e-3f), "along the back, behind it");
		for (float t = PodSequence.THERE; t <= PodSequence.LEAVES; t += 0.25f) assertTrue(PodRig.pod(t, Load.WHOLE).equals(there, 1e-3f), "it keeps that place at " + t);
		for (Load load : LOADS) {
			float before = 0f;
			for (float t = PodSequence.LEAVES; t <= PodSequence.GONE; t += 0.25f) {
				float up = PodRig.pod(t, load).getTranslation(new Vector3f()).dot(load.up());
				assertTrue(up >= before - 1.5f, "always farther up, at " + t);
				before = up;
			}
			assertTrue(before > 400f);
			assertTrue(PodRig.pod(PodSequence.GONE, load).transformDirection(new Vector3f(0f, -1f, 0f)).dot(load.up()) > 0.999f, "its nose to the sky");
		}
	}

	/** Nothing hangs in the air: whatever is not on the body yet is held by an arm that reaches it. */
	@Test
	void theArmsHoldWhatTheyBring() {
		for (Load load : LOADS) for (float t = PodSequence.DOORS; t < PodSequence.LEAVES; t += 0.25f) for (Holder holder : Holder.values()) {
			Arm arm = PodRig.arm(holder, t, body(t), load);
			Vector3f end = new Vector3f(0f, PodRig.BONE, 0f), elbow = arm.elbow().getTranslation(new Vector3f()), claw = arm.claw().getTranslation(new Vector3f());
			assertTrue(arm.bone().transformPosition(end, new Vector3f()).distance(elbow) < 0.02f, holder + " bends at its elbow at " + t);
			assertTrue(arm.fore().transformPosition(end, new Vector3f()).distance(claw) < 0.05f, holder + " reaches what it holds at " + t);
			Group held = load.holds(holder);
			Vector3f hold = held == Group.HELMET ? new Vector3f(0f, -3.5f, 5.1f) : new Vector3f(0f, 5f, 3.3f);
			if (held != null && t < PodRig.lets(holder, load)) assertTrue(PodRig.place(held, t, body(t), load).invert().transformPosition(claw).distance(hold) < 1.2f, holder + " has it in its claw at " + t);
			if (held == null) assertTrue(claw.z > PodRig.AWAY - 4f, holder + " has nothing to bring: it stays in");
		}
		for (Load load : LOADS) for (Holder holder : Holder.values()) assertTrue(PodRig.lets(holder, load) + 6f <= PodSequence.LEAVES);
	}

	@Test
	void leavingIsTheSamePathBackwards() {
		assertEquals(0f, PodSequence.at(0f, false));
		assertEquals(PodSequence.GONE, PodSequence.at(0f, true));
		for (float t = 0f; t <= PodSequence.GONE; t += 0.5f) assertEquals(PodSequence.at(t, false), PodSequence.at(PodSequence.GONE - t, true), 1e-4f);
		assertEquals(PodSequence.GONE, PodSequence.at(500f, false), "it stays at its end");
		assertEquals(0f, PodSequence.at(500f, true));
	}
}
