package com.mcumod.core.suit;

/**
 * The Mark V suitcase becoming the armour, and the armour the suitcase: one clock, in ticks, that runs up to {@link #LENGTH} to put it on and
 * back down to 0 to store it, over the very same path. The case is set down, a foot steps in it, it is lifted and pressed on the chest, the
 * arms spread and it unfolds from two places at once, that foot and the chest; the helmet comes last. What each plate does is in
 * {@link CaseRig}. No Minecraft types, unit-tested.
 */
public final class CaseSequence {

	/** The case is on the ground; the foot is in it; the hands have it; it is on the chest, where the reactor lights up. */
	public static final float DOWN = 6f, STEP = 10f, GRIP = 14.5f, CLAMP = 20f;
	/** Everything unfolds from there, from the foot and from the chest; the helmet does; its visor falls and locks; the eyes are on. */
	public static final float UNFOLD = 21f, HELMET = 42f, VISOR = 50f, LOCK = VISOR + PlateSequence.CLICK, EYES = LOCK + 1f;
	/** Ticks from the case in hand to a suit like any other. */
	public static final int LENGTH = 62;
	/** Ticks the sequence is held at its end, for whoever hears of it late. */
	public static final int LINGER = 5;

	private CaseSequence() {
	}

	/** Where that clock is. @param ticks since it began, @param storing it runs backwards */
	public static float at(float ticks, boolean storing) {
		return Math.clamp(storing ? LENGTH - ticks : ticks, 0f, LENGTH);
	}

	/** When the last plate of a piece is in its place: whoever wears it has it from then on. */
	public static float inPlace(SuitPiece piece) {
		return CaseRig.inPlace(piece);
	}

	/** When the first ones close over what was worn there. */
	public static float covers(SuitPiece piece) {
		return switch (piece) {
			case BOOTS -> STEP;
			case CHEST -> CLAMP;
			case LEGS -> UNFOLD;
			case HELMET -> HELMET;
		};
	}

	// ------------------------------------------------------------------------------------------------ the body

	/** How far this animation has the limbs, 0 to 1: the rest is how they were held. */
	public static float held(float t) {
		return ease(t, 0f, 4f) * (1f - ease(t, LOCK + 1f, LENGTH - 0.5f));
	}

	/** How far the body bends over the case, radians. */
	public static float bend(float t) {
		return 0.62f * ease(t, 3f, 11.5f) * (1f - ease(t, GRIP - 1f, CLAMP - 0.5f)) - 0.09f * ease(t, CLAMP - 1f, UNFOLD + 3f) * (1f - ease(t, HELMET - 4f, HELMET + 4f));
	}

	/** How far the right leg is raised, radians: it steps in the case, brings it up to the hands, and comes back down in its boot. */
	public static float leg(float t) {
		return 0.75f * ease(t, 5f, 8f) - 0.30f * easeIn(t, 8f, STEP) + 0.42f * ease(t, STEP + 1f, GRIP) - 0.87f * ease(t, GRIP, CLAMP);
	}

	/** How far the hand that brings the case points at it, then both hands do. */
	public static float carries(float t) {
		return ease(t, 0f, 3f) * (1f - ease(t, CLAMP, UNFOLD + 4f));
	}

	public static float grips(float t) {
		return ease(t, 6f, 11f) * (1f - ease(t, CLAMP, UNFOLD + 4f));
	}

	/** How far the arms are held out for the plates to run along them. */
	public static float spread(float t) {
		return ease(t, CLAMP, UNFOLD + 4f) * (1f - ease(t, HELMET - 2f, HELMET + 7f));
	}

	/** In one's own eyes, where the sides cannot be seen: how far both arms are held out in front, then how far down they go again. */
	public static float ownArms(float t) {
		return ease(t, CLAMP, UNFOLD + 4f);
	}

	public static float lowered(float t) {
		return ease(t, HELMET - 1f, HELMET + 6f);
	}

	/** In one's own eyes: how far one's hands are out of the screen, before the case comes up and once the visor is down. */
	public static float hidden(float t) {
		return ease(t, 0f, 5f) * (1f - ease(t, LOCK + 1f, LENGTH));
	}

	// ------------------------------------------------------------------------------------------------ light and sound

	/** How bright the reactor is, once the case is on the chest. */
	public static float reactor(float t) {
		return flicker(t - CLAMP);
	}

	public static float eyes(float t) {
		return flicker(t - EYES);
	}

	/** It hesitates, then stays on. */
	private static float flicker(float t) {
		if (t < 0f || t >= 1f && t < 2.2f || t >= 3.2f && t < 4f) return 0f;
		return t < 1f ? 0.55f : t < 3.2f ? 0.8f : t < 5f ? 0.9f : 1f;
	}

	// ------------------------------------------------------------------------------------------------ curves

	static float ease(float t, float from, float to) {
		float x = Math.clamp((t - from) / (to - from), 0f, 1f);
		return x * x * (3f - 2f * x);
	}

	/** Ever faster. */
	static float easeIn(float t, float from, float to) {
		float x = Math.clamp((t - from) / (to - from), 0f, 1f);
		return x * x;
	}

	/** Ever slower. */
	static float easeOut(float t, float from, float to) {
		float x = Math.clamp((t - from) / (to - from), 0f, 1f);
		return x * (2f - x);
	}
}
