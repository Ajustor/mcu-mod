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
	public static final int FIRST = 4, SECOND = 9, OVER = 15;
	/** Ticks the light of a tap takes to fade: the second one has the suit to light up. */
	private static final float FADES = 4f, FADES_LAST = 7f;
	/**
	 * The right arm with its palm on the reactor, and a hand away from it: how far its shoulder goes out and forwards, in pixels, how high
	 * the arm points and how far across the chest, in radians. An arm that does not bend is longer than the way from the shoulder to
	 * the reactor: without that step aside, the hand would stop in front of it, in the air.
	 */
	private static final float[] ON = {2.7f, 1.1f, -1.38f, -1.2f}, AWAY = {1.2f, 0.4f, -1.3f, -0.55f};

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

	/** How near the reactor the hand is: 1 as it touches it, twice, for a tick each time. */
	public static float touch(float age) {
		return smooth(1.25f - Math.min(Math.abs(age - FIRST), Math.abs(age - SECOND)) / 2f);
	}

	/** Where the right arm is then: out, forwards, up and across, see {@link #ON}. */
	public static float[] arm(float age) {
		float[] at = new float[ON.length];
		float touch = touch(age);
		for (int i = 0; i < at.length; i++) at[i] = AWAY[i] + (ON[i] - AWAY[i]) * touch;
		return at;
	}

	/** How much of the arm these taps have, 0 to 1: it leaves what it was doing, and goes back to it. */
	public static float hold(float age) {
		return smooth(age / 2.5f) * (1f - smooth((age - SECOND - 1.5f) / (OVER - SECOND - 1.5f)));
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
