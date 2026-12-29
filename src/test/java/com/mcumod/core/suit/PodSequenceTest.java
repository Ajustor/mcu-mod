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
import java.util.List;
import java.util.function.Function;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class PodSequenceTest {

	private static final float STEP = 0.02f;
	/** Farthest anything goes in one step: the pod dives at some two blocks a tick, then the quickest is an arm that folds. */
	private static final float DIVE = 45f * STEP, FAR = 18f * STEP;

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
		List<Matrix4f> all = new ArrayList<>();
		for (Group group : Group.values()) all.add(PodRig.place(group, t, body, Load.WHOLE));
		for (Shell shell : Shell.values()) all.add(PodRig.place(shell, t, body.apply(Limb.BODY), Load.WHOLE));
		for (Holder holder : Holder.values()) {
			Arm arm = PodRig.arm(holder, t, body, Load.WHOLE);
			all.addAll(List.of(arm.bone(), arm.fore(), arm.shoulder(), arm.elbow(), arm.claw()));
		}
		all.add(PodRig.rail(t, body, Load.WHOLE));
		return all;
	}

	@Test
	void oneThingAfterTheOther() {
		float[] all = {0f, PodSequence.MATCH, PodSequence.UNFOLD, PodSequence.PRESS, PodSequence.BACK, PodSequence.TORSO, PodSequence.ARMS, PodSequence.LEGS, PodSequence.HELMET, PodSequence.MASK, PodSequence.LOCK, PodSequence.EYES, PodSequence.THRUST, PodSequence.LENGTH};
		for (int i = 1; i < all.length; i++) assertTrue(all[i] > all[i - 1], "moment " + i);
		assertEquals(60, PodSequence.LENGTH, 2, "about three seconds");
	}

	@Test
	void theTorsoThenTheArmsThenTheLegsAndTheMaskAfterAll() {
		Plate[] order = {Plate.RIGHT_DOOR, Plate.LEFT_DOOR, Plate.RIGHT_SLEEVE, Plate.LEFT_SLEEVE, Plate.RIGHT_CUFF, Plate.LEFT_CUFF, Plate.RIGHT_LEG, Plate.LEFT_LEG, Plate.RIGHT_HEEL, Plate.LEFT_HEEL, Plate.VISOR};
		for (int i = 1; i < order.length; i++) assertTrue(PodSequence.shuts(order[i]) > PodSequence.shuts(order[i - 1]), order[i] + " after " + order[i - 1]);
		for (Plate plate : Plate.values()) {
			if (plate != Plate.VISOR) assertEquals(0f, PodSequence.open(plate, PodSequence.MASK), 1e-4f, plate + " has shut before the mask falls");
			if (plate != Plate.NAPE) assertEquals(1f, PodSequence.open(plate, PodSequence.PRESS), 1e-4f, plate + " is wide open when it goes for the back");
			assertEquals(0f, PodSequence.open(plate, PodSequence.UNFOLD), 1e-4f, plate + " is shut in the pod");
		}
		for (SuitPiece piece : SuitPiece.values()) {
			assertTrue(PodSequence.covers(piece) >= PodSequence.BACK && PodSequence.inPlace(piece) > PodSequence.covers(piece));
			if (piece != SuitPiece.HELMET) assertTrue(PodSequence.inPlace(piece) < PodSequence.MASK, piece + " is worn before the mask falls");
		}
		assertTrue(PodSequence.inPlace(SuitPiece.HELMET) <= PodSequence.THRUST);
		assertEquals(0f, PodSequence.thrusters(PodSequence.LOCK));
		assertEquals(0f, PodSequence.eyes(PodSequence.LOCK));
		assertEquals(1f, PodSequence.thrusters(PodSequence.LENGTH));
		assertEquals(1f, PodSequence.eyes(PodSequence.LENGTH));
	}

	@Test
	void nothingEverBends() {
		for (float t = 0f; t <= PodSequence.LENGTH; t += 0.25f) for (Matrix4f at : all(t, body(t))) {
			Vector3f x = at.transformDirection(new Vector3f(1f, 0f, 0f)), y = at.transformDirection(new Vector3f(0f, 1f, 0f)), z = at.transformDirection(new Vector3f(0f, 0f, 1f));
			for (Vector3f axis : new Vector3f[]{x, y, z}) assertEquals(1f, axis.length(), 1e-3f, "at " + t);
			assertEquals(1f, x.cross(y, new Vector3f()).dot(z), 1e-3f, "at " + t);
		}
	}

	@Test
	void nothingJumps() {
		List<String> jumps = new ArrayList<>();
		List<Matrix4f> before = all(0f, body(0f));
		for (float t = STEP; t <= PodSequence.LENGTH; t += STEP) {
			List<Matrix4f> now = all(t, body(t));
			for (int i = 0; i < now.size(); i++) for (Vector3f corner : new Vector3f[]{new Vector3f(4f, 0f, 2f), new Vector3f(-4f, 9f, -2f)}) {
				float far = now.get(i).transformPosition(corner, new Vector3f()).distance(before.get(i).transformPosition(corner, new Vector3f()));
				if (!(far < (t < PodSequence.UNFOLD ? DIVE : FAR))) jumps.add("number " + i + " at " + t + ": " + far);
			}
			before = now;
			for (Plate plate : Plate.values()) if (Math.abs(PodSequence.open(plate, t) - PodSequence.open(plate, t - STEP)) > 0.03f) jumps.add(plate + " at " + t);
			for (Function<Float, Float> channel : List.<Function<Float, Float>>of(PodSequence::held, PodSequence::arms, PodSequence::legs, PodSequence::jets)) if (Math.abs(channel.apply(t) - channel.apply(t - STEP)) > 0.02f) jumps.add("body at " + t);
		}
		assertTrue(jumps.isEmpty(), String.join("\n", jumps));
	}

	@Test
	void itGoesWithTheBody() {
		// Flat on their front, far away, turned: the very same picture, only moved. That is what keeps it smooth in a fall.
		Matrix4f fall = new Matrix4f().translation(300f, -900f, 40f).rotateY(0.7f).rotateX((float) Math.PI / 2);
		for (float t = 0f; t <= PodSequence.LENGTH; t += 0.5f) {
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
		for (Shell shell : Shell.values()) assertTrue(PodRig.isSeen(shell, 0f, Load.WHOLE) && !PodRig.isSeen(shell, PodSequence.HELMET, Load.WHOLE), "nothing is left of the hull");
		for (Holder holder : Holder.values()) assertFalse(PodRig.isSeen(holder, PodSequence.LOCK, Load.WHOLE), "nor of the arms");
		assertFalse(PodRig.isRailSeen(PodSequence.MASK, Load.WHOLE));
		assertEquals(0f, PodSequence.held(0f), 1e-4f);
		assertEquals(0f, PodSequence.held(PodSequence.LENGTH), 1e-4f, "they have their limbs back");
	}

	@Test
	void thePodComesFromBehindThenLiesAlongTheBack() {
		assertTrue(PodRig.pod(0f).m32() > 150f, "from some ten blocks behind, which is above in a fall");
		assertTrue(PodRig.pod(1f).transformDirection(new Vector3f(0f, -1f, 0f)).z < -0.9f, "nose first");
		Vector3f nose = PodRig.pod(PodSequence.UNFOLD).transformDirection(new Vector3f(0f, -1f, 0f));
		assertEquals(-1f, nose.y, 1e-3f, "along the back");
		assertTrue(PodRig.pod(PodSequence.BACK).equals(new Matrix4f(), 1e-3f), "on the back");
		for (float t = 0f; t < PodSequence.PRESS; t += 0.25f) assertTrue(PodRig.pod(t).m32() > 10f, "it keeps clear of them until it is open");
	}

	/** Nothing hangs in the air: whatever is not on the body yet is held by an arm that reaches it. */
	@Test
	void theArmsHoldWhatTheyBring() {
		for (float t = PodSequence.UNFOLD + 2f; t <= PodSequence.LENGTH; t += 0.25f) for (Holder holder : Holder.values()) {
			if (!PodRig.isSeen(holder, t, Load.WHOLE)) continue;
			Arm arm = PodRig.arm(holder, t, body(t), Load.WHOLE);
			Vector3f end = new Vector3f(0f, PodRig.BONE, 0f), elbow = arm.elbow().getTranslation(new Vector3f()), claw = arm.claw().getTranslation(new Vector3f());
			assertTrue(arm.bone().transformPosition(end, new Vector3f()).distance(elbow) < 0.02f, holder + " bends at its elbow at " + t);
			assertTrue(arm.fore().transformPosition(end, new Vector3f()).distance(claw) < 0.05f, holder + " reaches what it holds at " + t);
			if (t < PodRig.lets(holder)) assertTrue(PodRig.place(holder.holds, t, body(t), Load.WHOLE).invert().transformPosition(claw).distance(0f, 5f, 3.3f) < 1.2f, holder + " has it in its claw at " + t);
		}
		for (Holder holder : Holder.values()) assertTrue(PodRig.lets(holder) + 5f <= PodSequence.LOCK);
		for (Group group : Group.values()) if (group.end) for (float t = PodSequence.PRESS; t <= PodSequence.LENGTH; t += 0.25f) {
			assertTrue(PodRig.place(group, t, body(t), Load.WHOLE).equals(PodRig.place(Group.values()[group.ordinal() - 2], t, body(t), Load.WHOLE), 1e-3f), group + " is one with its limb once it is out");
		}
	}

	@Test
	void leavingIsTheSamePathBackwards() {
		assertEquals(0f, PodSequence.at(0f, false));
		assertEquals(PodSequence.LENGTH, PodSequence.at(0f, true));
		for (float t = 0f; t <= PodSequence.LENGTH; t += 0.5f) assertEquals(PodSequence.at(t, false), PodSequence.at(PodSequence.LENGTH - t, true), 1e-4f);
		assertEquals(PodSequence.LENGTH, PodSequence.at(500f, false), "it stays at its end");
		assertEquals(0f, PodSequence.at(500f, true));
	}
}
