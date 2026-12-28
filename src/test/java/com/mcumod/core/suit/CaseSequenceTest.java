package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.suit.CaseRig.Limb;
import com.mcumod.core.suit.CaseRig.Plate;
import com.mcumod.core.suit.CaseRig.Side;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class CaseSequenceTest {

	private static final float STEP = 0.01f;

	private static List<Plate> suit() {
		return CaseRig.plates().stream().filter(plate -> plate.piece != null).toList();
	}

	private static List<Plate> of(Limb limb) {
		return suit().stream().filter(plate -> plate.limb == limb).toList();
	}

	private static float last(List<Plate> plates) {
		return (float) plates.stream().mapToDouble(plate -> plate.shut).max().orElseThrow();
	}

	private static float first(List<Plate> plates) {
		return (float) plates.stream().mapToDouble(plate -> plate.shut).min().orElseThrow();
	}

	@Test
	void oneThingAfterTheOther() {
		float[] all = {0f, CaseSequence.DOWN, CaseSequence.STEP, CaseSequence.GRIP, CaseSequence.CLAMP, CaseSequence.UNFOLD, CaseSequence.HELMET, CaseSequence.VISOR, CaseSequence.LOCK, CaseSequence.EYES, CaseSequence.LENGTH};
		for (int i = 1; i < all.length; i++) assertTrue(all[i] > all[i - 1], "moment " + i);
		assertEquals(60, CaseSequence.LENGTH, 6, "about three seconds");
	}

	@Test
	void theFootIsFirstThenTheChest() {
		for (Plate plate : suit()) {
			boolean foot = plate.piece == SuitPiece.BOOTS && plate.limb == Limb.RIGHT_LEG, breast = plate.limb == Limb.BODY && plate.side == Side.FRONT && plate.begins == CaseSequence.CLAMP;
			if (foot) assertTrue(plate.begins >= CaseSequence.STEP && plate.shut < CaseSequence.CLAMP, "the boot closes while the case is lifted");
			else if (breast) assertTrue(plate.isHome(CaseSequence.CLAMP), "the case is the breastplate");
			else if (plate.shut > CaseSequence.CLAMP) assertTrue(plate.begins >= CaseSequence.UNFOLD - 1.5f, plate.limb + " waits for the case to be on the chest");
		}
	}

	@Test
	void itUnfoldsFromBothAtOnce() {
		float leg = (float) of(Limb.RIGHT_LEG).stream().filter(plate -> plate.piece == SuitPiece.LEGS && plate.begins > CaseSequence.CLAMP).mapToDouble(plate -> plate.shut).min().orElseThrow();
		float torso = (float) of(Limb.BODY).stream().filter(plate -> plate.piece == SuitPiece.CHEST && plate.begins > CaseSequence.CLAMP).mapToDouble(plate -> plate.shut).min().orElseThrow();
		assertEquals(leg, torso, 3f);
		float hips = last(of(Limb.BODY).stream().filter(plate -> plate.piece == SuitPiece.LEGS && plate.side == Side.RIGHT).toList());
		assertTrue(last(of(Limb.RIGHT_LEG)) < hips && hips < first(of(Limb.LEFT_LEG).stream().filter(plate -> plate.piece == SuitPiece.LEGS && plate.begins != plate.shut).toList()), "up one leg, across, down the other");
		assertTrue(last(of(Limb.LEFT_LEG).stream().filter(plate -> plate.piece == SuitPiece.LEGS).toList()) < last(of(Limb.LEFT_LEG).stream().filter(plate -> plate.piece == SuitPiece.BOOTS).toList()), "to its boot");
		// One path runs while the other does.
		assertTrue(first(of(Limb.LEFT_LEG)) < last(of(Limb.RIGHT_ARM)) && first(of(Limb.RIGHT_ARM)) < last(of(Limb.LEFT_LEG)));
		assertEquals(last(of(Limb.RIGHT_ARM)), last(of(Limb.LEFT_ARM)), "both arms alike");
	}

	@Test
	void theHelmetIsLastAndItsVisorAfterAll() {
		float others = last(suit().stream().filter(plate -> plate.limb != Limb.HEAD).toList());
		assertTrue(first(of(Limb.HEAD)) >= others, "nothing else is still moving when it closes");
		for (Plate plate : of(Limb.HEAD)) if (plate != CaseRig.mask()) assertTrue(plate.shut <= CaseSequence.VISOR + 1e-3f);
		assertEquals(0f, CaseRig.visor(CaseSequence.VISOR + PlateSequence.SHUT), 1e-3f);
		assertTrue(CaseRig.visor(CaseSequence.VISOR) > 1.2f, "still up when it begins to fall");
		assertEquals(0f, CaseSequence.eyes(CaseSequence.LOCK));
		assertEquals(1f, CaseSequence.eyes(CaseSequence.LENGTH));
		for (SuitPiece piece : SuitPiece.values()) {
			assertTrue(CaseSequence.inPlace(piece) > CaseSequence.covers(piece) && CaseSequence.inPlace(piece) < CaseSequence.LENGTH);
			if (piece != SuitPiece.HELMET) assertTrue(CaseSequence.inPlace(piece) < CaseSequence.inPlace(SuitPiece.HELMET));
		}
	}

	@Test
	void clicksGetFaster() {
		for (int i = 2; i <= CaseRig.CLICKS; i++) {
			float gap = CaseRig.beat(i) - CaseRig.beat(i - 1), before = CaseRig.beat(i - 1) - CaseRig.beat(i - 2);
			assertTrue(gap > 0.9f && gap < before, "click " + i);
		}
		assertTrue(CaseRig.beat(CaseRig.CLICKS) <= CaseSequence.VISOR + 0.1f);
	}

	@Test
	void platesAreRigid() {
		for (Plate plate : CaseRig.plates()) for (float t = 0f; t <= CaseSequence.LENGTH; t += 0.25f) {
			Matrix4f at = plate.place(t);
			Vector3f x = at.transformDirection(new Vector3f(1f, 0f, 0f)), y = at.transformDirection(new Vector3f(0f, 1f, 0f)), z = at.transformDirection(new Vector3f(0f, 0f, 1f));
			for (Vector3f axis : new Vector3f[]{x, y, z}) assertEquals(1f, axis.length(), 1e-3f, plate.limb + " " + plate.side + " at " + t);
			assertEquals(1f, x.cross(y, new Vector3f()).dot(z), 1e-3f, "turned, neither bent nor mirrored");
		}
		Matrix4f hand = new Matrix4f().translation(-7f, 11f, -3f).rotateXYZ(1f, 2f, 0.4f);
		for (float t = 0f; t <= CaseSequence.LENGTH; t += 0.25f) assertEquals(1f, CaseRig.suitcase(t, hand, new Matrix4f()).transformDirection(new Vector3f(1f, 0f, 0f)).length(), 1e-3f);
	}

	@Test
	void theLastFrameIsTheClosedSuit() {
		for (Plate plate : suit()) {
			assertTrue(plate.isSeen(CaseSequence.LENGTH) && plate.isHome(CaseSequence.LENGTH));
			assertTrue(plate.place(CaseSequence.LENGTH).equals(new Matrix4f(), 1e-4f), plate.limb + " " + plate.side);
		}
		for (Plate plate : CaseRig.plates()) if (plate.piece == null) assertTrue(plate.isSeen(0f) && !plate.isSeen(CaseSequence.HELMET), "nothing is left of the case");
		for (Function<Float, Float> channel : List.<Function<Float, Float>>of(CaseSequence::held, CaseSequence::hidden, CaseSequence::bend, CaseSequence::leg)) {
			assertEquals(0f, channel.apply(0f), 1e-3f);
			assertEquals(0f, channel.apply((float) CaseSequence.LENGTH), 1e-3f);
		}
	}

	@Test
	void whatIsInItsPlaceStaysThere() {
		for (Plate plate : suit()) {
			boolean home = false, seen = false;
			for (float t = 0f; t <= CaseSequence.LENGTH; t += 0.25f) {
				assertTrue(!home || plate.isHome(t));
				assertTrue(!seen || plate.isSeen(t));
				home = plate.isHome(t);
				seen = plate.isSeen(t);
			}
		}
	}

	/** The middle of what a plate is made of, roughly: its region, no farther than its limb. */
	private static Vector3f middle(Plate plate) {
		boolean arm = plate.limb == Limb.RIGHT_ARM || plate.limb == Limb.LEFT_ARM, body = plate.limb == Limb.BODY, head = plate.limb == Limb.HEAD, suitcase = plate.limb == Limb.CASE;
		float x = arm || !body && !head && !suitcase ? 2.3f : suitcase ? CaseRig.WIDE : 4.4f, z = suitcase ? CaseRig.DEEP : head ? 4.5f : 2.4f, top = head ? -8.4f : arm ? -2f : suitcase ? -CaseRig.TALL : 0f, foot = head ? 0f : arm ? 10f : suitcase ? CaseRig.TALL : 12f;
		float[] r = plate.region;
		return new Vector3f((Math.clamp(r[0], -x, x) + Math.clamp(r[3], -x, x)) / 2 + plate.side.x * x * (r[0] < -100 && r[3] > 100 ? 1 : 0), (Math.clamp(r[1], top, foot) + Math.clamp(r[4], top, foot)) / 2, plate.side.z * z);
	}

	@Test
	void nothingJumps() {
		List<String> jumps = new ArrayList<>();
		for (Plate plate : CaseRig.plates()) {
			Vector3f middle = middle(plate), before = null;
			for (float t = 0f; t <= CaseSequence.LENGTH; t += STEP) {
				Vector3f now = plate.isSeen(t) ? plate.place(t).transformPosition(middle, new Vector3f()) : null;
				if (now != null && before != null && now.distance(before) > 0.4f) jumps.add(plate.piece + " " + plate.limb + " " + plate.side + " at " + t + ": " + now.distance(before));
				before = now;
			}
		}
		Matrix4f hand = new Matrix4f().translation(-7f, 11f, -3f).rotateXYZ(1f, 2f, 0.4f), body = new Matrix4f();
		for (Vector3f corner : new Vector3f[]{new Vector3f(5f, 4f, 1f), new Vector3f(-5f, -4f, -1f)}) for (float t = STEP; t <= CaseSequence.LENGTH; t += STEP) {
			float far = CaseRig.suitcase(t, hand, body).transformPosition(corner, new Vector3f()).distance(CaseRig.suitcase(t - STEP, hand, body).transformPosition(corner, new Vector3f()));
			if (far > 0.1f) jumps.add("case at " + t + ": " + far);
		}
		for (Function<Float, Float> channel : List.<Function<Float, Float>>of(CaseSequence::held, CaseSequence::hidden, CaseSequence::bend, CaseSequence::leg, CaseSequence::carries, CaseSequence::grips, CaseSequence::spread, CaseSequence::ownArms, CaseSequence::lowered, CaseRig::followsHead)) {
			for (float t = STEP; t <= CaseSequence.LENGTH; t += STEP) if (Math.abs(channel.apply(t) - channel.apply(t - STEP)) > 0.01f) jumps.add("body at " + t);
		}
		assertTrue(jumps.isEmpty(), String.join("\n", jumps));
	}

	@Test
	void theCaseGoesFromTheHandToTheChest() {
		Matrix4f hand = new Matrix4f().translation(-7f, 11f, -3f).rotateXYZ(1f, 2f, 0.4f);
		assertTrue(CaseRig.suitcase(0f, hand, new Matrix4f()).equals(hand, 1e-3f), "it is taken from where the hand has it");
		assertTrue(CaseRig.suitcase(CaseSequence.CLAMP, hand, new Matrix4f()).equals(new Matrix4f().translation(CaseRig.WORN), 1e-3f), "flat against the chest");
		float ground = CaseRig.suitcase(CaseSequence.DOWN, hand, new Matrix4f()).transformPosition(new Vector3f(0f, 0f, -CaseRig.DEEP)).y;
		assertEquals(24f, ground, 0.4f, "on the ground, its back up for the foot");
	}

	@Test
	void storingIsTheSamePathBackwards() {
		assertEquals(0f, CaseSequence.at(0f, false));
		assertEquals(CaseSequence.LENGTH, CaseSequence.at(0f, true));
		for (float t = 0f; t <= CaseSequence.LENGTH; t += 0.5f) assertEquals(CaseSequence.at(t, false), CaseSequence.at(CaseSequence.LENGTH - t, true), 1e-4f);
		assertEquals(CaseSequence.LENGTH, CaseSequence.at(500f, false), "it stays at its end");
		assertEquals(0f, CaseSequence.at(500f, true));
	}
}
