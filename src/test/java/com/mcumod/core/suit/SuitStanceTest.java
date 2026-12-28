package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.suit.SuitMotion.Frame;
import com.mcumod.core.suit.SuitStance.Mode;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Whatever a suit is told to do, and however suddenly, its body gets there little by little. */
class SuitStanceTest {

	private final SuitStance stance = new SuitStance();
	private Frame last = Frame.still(Vec3.ZERO, 0);
	private int age;

	/** Between two ticks too. */
	private void go(Mode mode, int ticks, Vec3 moved, float turned, int side, boolean empty) {
		for (int clock = 0; clock < ticks; clock++) {
			stance.tick(mode, clock, moved, 0, turned, side, empty);
			age++;
			for (float partial = 0; partial < 1; partial += 0.25f) {
				Frame now = stance.at(Vec3.ZERO, 0, age - 1 + partial, partial);
				String when = " as " + mode + " " + clock;
				assertTrue(Math.abs(now.lean() - last.lean()) < 2.5, "leans by " + (now.lean() - last.lean()) + when);
				assertTrue(Math.abs(now.roll() - last.roll()) < 2.5, "rolls by " + (now.roll() - last.roll()) + when);
				assertTrue(Math.abs(now.air() - last.air()) + Math.abs(now.crouch() - last.crouch()) + Math.abs(now.kick() - last.kick()) + Math.abs(now.open() - last.open()) + Math.abs(now.thrust() - last.thrust()) < 0.25, "moves" + when);
				assertTrue(now.at().distanceTo(last.at()) < 0.01, "sways by " + now.at().distanceTo(last.at()) + when);
				assertTrue(now.crouch() >= 0 && now.crouch() <= 1.3 && now.air() >= 0 && now.thrust() >= 0 && now.open() >= 0, "out of joint" + when);
				last = now;
			}
		}
	}

	@Test
	void nothingJumps() {
		Vec3 cruise = new Vec3(0, 0, SuitPilot.CRUISE);
		go(Mode.GROUND, 10, Vec3.ZERO, 0, 0, false);
		assertEquals(Frame.still(Vec3.ZERO, 0), last);
		go(Mode.TAKE_OFF, SuitMotion.CROUCH, Vec3.ZERO, 0, 0, false);
		assertTrue(last.crouch() > 0.5, "its knees bend by " + last.crouch());
		go(Mode.FLYING, 30, cruise, 0, 0, false);
		assertTrue(last.lean() > 45 && last.air() > 0.95 && last.crouch() < 0.05, "it flies head first: " + last);
		go(Mode.FLYING, 15, cruise, 9, 0, false);
		assertTrue(last.roll() > 20, "it banks by " + last.roll());
		for (double speed = SuitPilot.CRUISE; speed > 0.1; speed -= SuitPilot.BRAKE) go(Mode.FLYING, 1, new Vec3(0, 0, speed), 0, 1, false);
		assertTrue(last.kick() > 0.1, "its legs go forward by " + last.kick());
		go(Mode.FLYING, 40, new Vec3(-0.25, 0, 0), 0, 1, false);
		assertTrue(last.roll() > 6, "pushed to its right, it leans that way by " + last.roll());
		assertEquals(1, stance.aim(true, 1), 0.02);
		assertEquals(0, stance.aim(false, 1), 0.02);
		go(Mode.LANDING, 30, new Vec3(0, -0.1, 0), 0, -1, false);
		go(Mode.TOUCH, SuitMotion.SETTLE, Vec3.ZERO, 0, 0, false);
		go(Mode.GROUND, 40, Vec3.ZERO, 0, 0, false);
		assertEquals(0, last.crouch() + last.air() + last.thrust() + last.open() + Math.abs(last.lean()), 0.05, "it stands again: " + last);
		go(Mode.GROUND, 80, Vec3.ZERO, 0, 1, true);
		assertTrue(stance.slump(1) > 0.95 && stance.aim(true, 1) < 0.01);
	}

	@Test
	void theKneesTakeTheLanding() {
		go(Mode.FLYING, 40, Vec3.ZERO, 0, 0, false);
		go(Mode.LANDING, 20, new Vec3(0, -0.1, 0), 0, 0, false);
		float most = 0;
		for (int clock = 0; clock < SuitMotion.SETTLE; clock++) {
			stance.tick(Mode.TOUCH, clock, Vec3.ZERO, 0, 0, 0, false);
			most = Math.max(most, stance.at(Vec3.ZERO, 0, 0, 1).crouch());
		}
		assertTrue(most > 0.6, "they bend by " + most);
	}

	@Test
	void comingIntoViewItIsAlreadyThere() {
		stance.reset(Mode.FLYING, 0, false);
		assertEquals(1, stance.at(Vec3.ZERO, 0, 0, 0).air(), 0.01);
	}
}
