package com.mcumod.core.suit;

import com.mcumod.core.suit.SuitMotion.Frame;
import java.util.Arrays;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * How a whole suit that goes on its own holds itself: every tick it is told what it does, and its pose goes there as if on springs. So it leans,
 * brakes, lands and aims without ever jumping from one pose to another, whatever it is told. No world here, unit-tested.
 */
public final class SuitStance {

	/** What it does with its body. */
	public enum Mode {
		/** On its feet, walking or not. */
		GROUND,
		/** Bends its knees, then pushes off: lasts {@link SuitMotion#CROUCH} ticks. */
		TAKE_OFF,
		FLYING,
		/** On its way straight down onto its feet. */
		LANDING,
		/** They have just touched the ground: lasts {@link SuitMotion#SETTLE} ticks. */
		TOUCH,
		/** In as many pieces as it has parts, see {@link SuitSwarm}. */
		APART;

		public boolean isInTheAir() {
			return this == FLYING || this == LANDING || this == APART;
		}
	}

	private static final int LEAN = 0, ROLL = 1, AIR = 2, CROUCH = 3, KICK = 4, OPEN = 5, THRUST = 6, RIGHT = 7, LEFT = 8, SLUMP = 9, IDLE = 10, SIZE = 11;
	/** How tight each spring is: the knees and the flames follow at once, a body takes its time. */
	private static final float[] TIGHT = {0.07f, 0.06f, 0.2f, 0.3f, 0.12f, 0.14f, 0.3f, 0.2f, 0.2f, 0.03f, 0.02f};
	/** Degrees it leans at full speed, then into a turn at most. */
	private static final float DIVE = 56, BANK = 42;

	private final float[] now = new float[SIZE], before = new float[SIZE], pace = new float[SIZE], wanted = new float[SIZE];
	/** Blocks a tick, smoothed: the way comes in bits. */
	private Vec3 speed = Vec3.ZERO;
	private float turning;

	/**
	 * One tick.
	 *
	 * @param clock ticks since it does that
	 * @param moved blocks within this tick
	 * @param yaw   the way its body is turned; turned: by how much it has been within this tick
	 * @param side  the arm it aims with: 1 right, -1 left, 0 neither
	 * @param empty out of power
	 */
	public void tick(Mode mode, int clock, Vec3 moved, float yaw, float turned, int side, boolean empty) {
		Vec3 last = speed;
		speed = speed.lerp(moved, 0.4);
		turning = Mth.lerp(0.3f, turning, turned);
		Vec3 ahead = Vec3.directionFromRotation(0f, yaw), right = new Vec3(-ahead.z, 0, ahead.x), pull = speed.subtract(last);
		float forward = (float) (speed.dot(ahead) / SuitPilot.CRUISE), aside = (float) (speed.dot(right) / SuitPilot.CRUISE), brake = (float) Math.clamp(-pull.dot(ahead) / SuitPilot.BRAKE, 0, 1) * Mth.clamp(forward * 3, 0, 1);
		float fast = (float) Math.min(1, speed.length() / SuitPilot.CRUISE);
		Arrays.fill(wanted, 0);
		switch (mode) {
			case TAKE_OFF -> {
				wanted[CROUCH] = 1;
				wanted[OPEN] = 0.35f;
				wanted[THRUST] = clock >= 2 ? 1 : 0;
			}
			case FLYING -> {
				wanted[AIR] = 1;
				wanted[IDLE] = 1 - fast;
				// Head first, flatter the faster it goes; it sits back on its flames to slow down.
				wanted[LEAN] = DIVE * Mth.clamp(forward * 1.15f, -0.4f, 1) * (1 - brake) - 20 * brake;
				wanted[ROLL] = Mth.clamp(turning * 5.5f * Math.max(0, forward) + aside * 38, -BANK, BANK);
				wanted[KICK] = 0.45f * brake;
				wanted[OPEN] = Mth.lerp(fast, 0.34f, 0.06f) + 0.5f * brake;
				wanted[THRUST] = Math.min(1, 0.42f + 0.45f * fast + 0.4f * brake + (float) Math.clamp(speed.y * 2, -0.1, 0.4));
			}
			case LANDING -> {
				wanted[AIR] = 1;
				wanted[LEAN] = -9;
				wanted[KICK] = 0.32f;
				wanted[OPEN] = 0.62f;
				wanted[THRUST] = 1;
			}
			case TOUCH -> {
				wanted[CROUCH] = clock < 5 ? 1.15f : 0;
				wanted[OPEN] = clock < 7 ? 0.3f : 0;
			}
			case GROUND, APART -> {
			}
		}
		if (side > 0) wanted[RIGHT] = 1;
		if (side < 0) wanted[LEFT] = 1;
		if (empty) {
			wanted[SLUMP] = 1;
			wanted[RIGHT] = wanted[LEFT] = 0;
		}
		for (int i = 0; i < SIZE; i++) {
			before[i] = now[i];
			pace[i] += (wanted[i] - now[i]) * TIGHT[i] - pace[i] * 2 * Mth.sqrt(TIGHT[i]);
			now[i] += pace[i];
		}
	}

	private float at(int i, float partial) {
		return Mth.lerp(partial, before[i], now[i]);
	}

	/** Between two ticks. @param at its feet; age: ticks, to breathe with */
	public Frame at(Vec3 at, float yaw, float age, float partial) {
		float air = Mth.clamp(at(AIR, partial), 0, 1), idle = air * at(IDLE, partial);
		// It never quite hangs still.
		Vec3 sway = new Vec3(0.035 * Mth.sin(age * 0.047f), 0.06 * Mth.sin(age * 0.083f), 0.035 * Mth.sin(age * 0.061f + 1)).scale(idle);
		return new Frame(at.add(sway), yaw, at(LEAN, partial) + 2.2f * Mth.sin(age * 0.071f + 2) * idle, at(ROLL, partial) + 2.6f * Mth.sin(age * 0.053f) * idle, air,
				Mth.clamp(at(CROUCH, partial), 0, 1) + 0.2f * at(SLUMP, partial), at(KICK, partial) + (0.13f + 0.1f * Mth.sin(age * 0.057f + 1)) * idle, Math.max(0, at(OPEN, partial) + 0.06f * Mth.sin(age * 0.067f) * idle), Mth.clamp(at(THRUST, partial), 0, 1));
	}

	/** How far that arm is stretched towards the target, 0 to 1. */
	public float aim(boolean right, float partial) {
		return Mth.clamp(at(right ? RIGHT : LEFT, partial), 0, 1);
	}

	/** How far it hangs its head, 0 to 1. */
	public float slump(float partial) {
		return at(SLUMP, partial);
	}

	/** One leg in front of the other while it hangs in the air, and back: how far the right one swings, radians. */
	public float legs(float age, float partial) {
		return (0.1f + 0.17f * Mth.sin(age * 0.063f)) * Mth.clamp(at(AIR, partial), 0, 1) * at(IDLE, partial);
	}

	/** Nothing of what it did before: it has just come into view. */
	public void reset(Mode mode, int side, boolean empty) {
		for (int i = 0; i < 200; i++) tick(mode, 100, Vec3.ZERO, 0, 0, side, empty);
	}
}
