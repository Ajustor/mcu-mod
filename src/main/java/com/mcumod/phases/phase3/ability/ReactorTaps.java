package com.mcumod.phases.phase3.ability;

import com.mcumod.core.progression.ArcReactor;
import net.minecraft.world.entity.player.Player;

/**
 * Two taps of the hand on the reactor of the chest, and the nanites flow from there. Only something to see: the server has put the suit
 * on already, and every client counts these ticks from the moment it hears of it. Nothing is lost, then, when something cuts them
 * short: the nanites just come out at once. The numbers are apart from what draws them, and unit-tested.
 */
public final class ReactorTaps {

	/** Ticks from the call to each tap. The nanites come out at the second one; the hand is out of the way a little later. */
	public static final int FIRST = 3, SECOND = 8, OVER = 13;
	/** Ticks the light of a tap takes to fade: the second one has the suit to light up. */
	private static final float FADES = 4f, FADES_LAST = 7f;
	/** Of the arm, radians: how high it points, and how far across the chest away from the reactor and on it. */
	private static final float UP = -1.34f, AWAY = -0.3f, ON = -0.78f;

	private ReactorTaps() {
	}

	/** Whether those parts, all at once, are worth the gesture: one alone comes when it is picked, and without a reactor there is nothing to tap. */
	public static boolean call(Player player, int parts) {
		return parts > 1 && ArcReactor.inChest(player) == ArcReactor.NANOTECH && player.isAlive();
	}

	public static boolean isOver(float age) {
		return age < 0f || age >= OVER;
	}

	/** How much the reactor lights up, 0 to 1. */
	public static float light(float age) {
		if (age < FIRST || age >= SECOND + FADES_LAST) return 0f;
		return age < SECOND ? 0.75f * fades(age - FIRST, FADES) : fades(age - SECOND, FADES_LAST);
	}

	private static float fades(float since, float ticks) {
		float left = Math.max(0f, 1f - since / ticks);
		return left * left * (3f - 2f * left);
	}

	/** How near the reactor the hand is: 1 as it touches it, twice. */
	public static float touch(float age) {
		return smooth(1f - Math.min(Math.abs(age - FIRST), Math.abs(age - SECOND)) / 2f);
	}

	/** Where the right arm is asked to be at that tick: x, y and z of its model. It glides there, and is late by as much. */
	public static float[] arm(int age) {
		boolean on = age >= 1 && age <= FIRST || age > SECOND - 3 && age <= SECOND;
		return new float[]{UP, on ? ON : AWAY, 0f};
	}

	/** How far what is held has left the screen for the hand that taps, 0 to 1. */
	public static float lowered(float age) {
		return smooth(age / 1.5f) * (1f - smooth((age - OVER + 1.5f) / 1.5f));
	}

	/** How far that hand is on it. */
	public static float raised(float age) {
		return smooth((age - 0.6f) / 1.8f) * (1f - smooth((age - SECOND - 1.4f) / 2f));
	}

	private static float smooth(float t) {
		float x = Math.clamp(t, 0f, 1f);
		return x * x * (3f - 2f * x);
	}
}
