package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.suit.PlateSequence.Plate;
import org.junit.jupiter.api.Test;

class PlateSequenceTest {

	/** Of a tick; and how far a plate may go in that time. */
	private static final float STEP = 0.02f, MOST = 0.02f;

	@Test
	void comesShutThenIsWideOpenInItsPlace() {
		for (Plate plate : Plate.values()) {
			assertEquals(0f, PlateSequence.open(plate, -PlateSequence.COMES), 1e-6f, plate + " as it comes into sight");
			assertEquals(1f, PlateSequence.open(plate, -SuitMotion.LOCK), 1e-6f, plate + " before the body is in it");
			assertEquals(1f, PlateSequence.open(plate, -1e-4f), 1e-6f, plate + " as it lands");
			assertEquals(1f, PlateSequence.open(plate, 0f), 1e-6f, plate + " as whoever wears it takes over");
		}
	}

	@Test
	void thePlatesOfAPieceShutAndStayShut() {
		for (Plate plate : Plate.values()) {
			assertEquals(0f, PlateSequence.open(plate, plate.meets()), 1e-3f, plate + " when it is heard");
			for (SuitPiece piece : SuitPiece.values()) assertTrue(PlateSequence.done(piece) == PlateSequence.shut(piece) + PlateSequence.LAMPS);
		}
		for (Plate plate : new Plate[]{Plate.NAPE, Plate.VISOR}) for (float t = PlateSequence.shut(SuitPiece.HELMET); t < 100; t++) assertEquals(0f, PlateSequence.open(plate, t), plate + " at " + t);
	}

	@Test
	void theVisorComesDownLast() {
		assertTrue(Plate.VISOR.meets() > Plate.NAPE.meets() + 3);
		assertEquals(1f, PlateSequence.open(Plate.VISOR, Plate.NAPE.meets()));
		assertEquals(PlateSequence.shut(SuitPiece.HELMET), Plate.VISOR.meets() - PlateSequence.CLICK + PlateSequence.SHUT, 1e-4f);
	}

	@Test
	void theLampsWaitForTheLastPlate() {
		for (SuitPiece piece : SuitPiece.values()) {
			assertEquals(1f, PlateSequence.lamps(piece, -PlateSequence.COMES));
			for (float t = -10; t < PlateSequence.shut(piece); t += 0.1f) assertEquals(0f, PlateSequence.lamps(piece, t), piece + " at " + t);
			for (float t = PlateSequence.done(piece); t < 100; t++) assertEquals(1f, PlateSequence.lamps(piece, t), piece + " at " + t);
		}
	}

	@Test
	void nothingJumps() {
		for (Plate plate : Plate.values()) {
			for (float t = -PlateSequence.COMES - 2; t < 30; t += STEP) near(PlateSequence.open(plate, t), PlateSequence.open(plate, t + STEP), plate + " at " + t);
		}
		for (SuitPiece piece : SuitPiece.values()) for (Plate plate : Plate.values()) {
			if (plate.piece() == piece) for (float t = -2; t < 40; t += STEP) near(PlateSequence.open(plate, PlateSequence.leaving(piece, t)), PlateSequence.open(plate, PlateSequence.leaving(piece, t + STEP)), piece + " let go of, " + plate + " at " + t);
		}
		for (boolean opens : new boolean[]{true, false}) for (float t = -1; t < 20; t += STEP) near(PlateSequence.visor(opens, t), PlateSequence.visor(opens, t + STEP), "visor at " + t);
		for (boolean opens : new boolean[]{true, false}) for (float t = -1; t < 20; t += STEP) near(PlateSequence.heavyVisor(opens, t), PlateSequence.heavyVisor(opens, t + STEP), "heavy visor at " + t);
	}

	@Test
	void aFrontOfPlainIronIsSlowerToLiftAndSettles() {
		assertEquals(0f, PlateSequence.heavyVisor(true, 0));
		assertTrue(PlateSequence.heavyVisor(true, PlateSequence.OPEN) < 0.8f, "still on its way when the others are open");
		assertTrue(PlateSequence.heavyVisor(true, PlateSequence.HEAVES * 0.87f) < 0.96f, "settles back");
		for (float t = PlateSequence.HEAVES; t < 100; t++) assertEquals(1f, PlateSequence.heavyVisor(true, t), 1e-5f, "at " + t);
		for (float t = 0; t < 20; t += STEP) assertEquals(PlateSequence.visor(false, t), PlateSequence.heavyVisor(false, t), "it falls like the others, at " + t);
	}

	private static void near(float a, float b, String what) {
		assertEquals(a, b, MOST, what);
	}

	@Test
	void takenOffItOpensThenShutsOnItsWay() {
		for (SuitPiece piece : SuitPiece.values()) {
			assertEquals(PlateSequence.done(piece), PlateSequence.leaving(piece, 0));
			assertEquals(0f, PlateSequence.leaving(piece, PlateSequence.LEAVES), 1e-6f);
			assertEquals(-PlateSequence.COMES, PlateSequence.leaving(piece, PlateSequence.LEAVES + PlateSequence.COMES), 1e-6f);
		}
	}

	@Test
	void theVisorOfAWornHelmet() {
		assertEquals(0f, PlateSequence.visor(true, 0));
		assertEquals(1f, PlateSequence.visor(true, PlateSequence.OPEN));
		assertEquals(1f, PlateSequence.visor(false, 0));
		assertEquals(0f, PlateSequence.visor(false, PlateSequence.CLICK), 1e-3f);
		assertEquals(0f, PlateSequence.visor(false, PlateSequence.SHUT));
		assertEquals(0f, PlateSequence.eyes(true, 3));
		assertEquals(0f, PlateSequence.eyes(false, PlateSequence.SHUT - 0.1f), "eyes before the visor is down");
		assertEquals(1f, PlateSequence.eyes(false, PlateSequence.SHUT + PlateSequence.LAMPS));
	}
}
