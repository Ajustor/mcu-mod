package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.suit.CaseRig.Limb;
import com.mcumod.core.suit.PodRig.Group;
import com.mcumod.core.suit.PodRig.Load;
import com.mcumod.core.suit.PodRig.Shell;
import java.util.EnumSet;
import java.util.function.Function;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class PodHeadingTest {

	private static final Function<Limb, Matrix4f> BODY = limb -> new Matrix4f().translation(limb.x, limb.y, 0f);

	@Test
	void aGlanceBehindDoesNotThrowThePodAcrossTheSky() {
		PodHeading heading = new PodHeading(170f);
		float before = 170f;
		for (int t = 1; t < PodSequence.MATCH; t++) {
			heading.tick(-20f, t); // half a turn, all at once, across the seam
			float now = -20f + heading.behind(-20f, 1f);
			assertTrue(Math.abs(Math.IEEEremainder(now - before, 360)) < 23f, "at " + t);
			before = now;
		}
	}

	@Test
	void itHasTheirHeadingWhenItTouches() {
		PodHeading heading = new PodHeading(0f);
		for (int t = 1; t <= PodSequence.PRESS; t++) heading.tick(90f, t);
		assertEquals(0f, heading.behind(90f, 1f), 1f, "somebody who stopped turning");
		for (float t = PodSequence.BACK; t <= PodSequence.LEAVES; t += 0.5f) {
			Load late = new Load(EnumSet.allOf(SuitPiece.class), new Vector3f(0f, -1f, 0f), 2f);
			for (Group group : Group.values()) assertTrue(PodRig.place(group, t, BODY, late).equals(PodRig.place(group, t, BODY, Load.WHOLE), 1e-5f), "whoever goes on turning");
			for (Shell shell : Shell.values()) assertTrue(PodRig.place(shell, t, BODY.apply(Limb.BODY), late).equals(PodRig.place(shell, t, BODY.apply(Limb.BODY), Load.WHOLE), 1e-5f));
		}
	}

	@Test
	void betweenTwoTicksItIsBetweenBoth() {
		PodHeading heading = new PodHeading(0f);
		heading.tick(40f, 1f);
		float then = heading.behind(0f, 0f), now = heading.behind(0f, 1f);
		assertEquals((then + now) / 2f, heading.behind(0f, 0.5f), 1e-4f);
		assertTrue(now > then);
	}
}
