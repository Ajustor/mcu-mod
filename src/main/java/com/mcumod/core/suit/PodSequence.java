package com.mcumod.core.suit;

import com.mcumod.core.suit.PlateSequence.Plate;

/**
 * The Mark VII pod bringing the armour to its owner, in a fall or on their feet: one clock, in ticks, that runs up to {@link #GONE} to put it
 * on and back down to 0 to take it away, over the very same path. The pod comes from behind, keeps its place there and opens; its arms hold
 * the suit out, which opens on the way, is pressed on their back and shuts: torso, arms, legs, helmet, and the mask last. The arms go back in,
 * the pod shuts and leaves, and the thrusters of the suit light up. From {@link #LENGTH} on it is worn like any other, and nothing real is in
 * the pod. Where everything is goes with the body, never with the world: it is as smooth at any speed. What moves and how is in
 * {@link PodRig}. No Minecraft types, unit-tested.
 */
public final class PodSequence {

	/** The pod begins to turn along the body; it is behind it, and begins to open; its arms bring the suit out, which begins to open. */
	public static final float MATCH = 9f, THERE = 14f, DOORS = 12.5f, OUT = 17f, UNFOLD = 20f;
	/** The suit goes for the back, from in front of the pod; it is there. */
	public static final float PRESS = 34f, BACK = 38f;
	/** The plates of the torso begin to shut, those of the arms, of the legs; the helmet comes down on the head. */
	public static final float TORSO = 38f, ARMS = 40.5f, LEGS = 44f, HELMET = 48f;
	/** The mask falls and locks; the eyes are on; the thrusters are. */
	public static final float MASK = 54f, LOCK = MASK + PlateSequence.CLICK, EYES = LOCK + 0.8f, THRUST = MASK + PlateSequence.SHUT;
	/** The arms are back in the pod, which shuts, then leaves. */
	public static final float SHUTS = 55.5f, LEAVES = 59.5f;
	/** Ticks from the pod in the sky to a suit like any other, at its usual pace; to the pod out of sight. */
	public static final int LENGTH = 60, GONE = 80;
	/** Ticks the sequence is held at its end, for whoever hears of it late. */
	public static final int LINGER = 5;
	/** Ticks a plate takes to open. */
	private static final float OPENS = 5f;

	private PodSequence() {
	}

	/** Where that clock is. @param ticks since it began, at that pace @param leaving it runs backwards */
	public static float at(float ticks, boolean leaving) {
		return Math.clamp(leaving ? GONE - ticks : ticks, 0f, GONE);
	}

	// ------------------------------------------------------------------------------------------------ the plates

	/** When a plate begins to open on its way out of the pod. */
	private static float opens(Plate plate) {
		return switch (plate) {
			case VISOR, RIGHT_DOOR, LEFT_DOOR -> UNFOLD;
			case RIGHT_SLEEVE, LEFT_SLEEVE, RIGHT_LEG, LEFT_LEG, NAPE -> UNFOLD + 0.5f;
			case RIGHT_CUFF, LEFT_CUFF, RIGHT_HEEL, LEFT_HEEL -> UNFOLD + 1f;
		};
	}

	/** When it begins to shut on the body. */
	public static float shuts(Plate plate) {
		return switch (plate) {
			case RIGHT_DOOR -> TORSO;
			case LEFT_DOOR -> TORSO + 1.5f;
			case RIGHT_SLEEVE -> ARMS;
			case LEFT_SLEEVE -> ARMS + 0.8f;
			case RIGHT_CUFF -> ARMS + 2.2f;
			case LEFT_CUFF -> ARMS + 3f;
			case RIGHT_LEG -> LEGS;
			case LEFT_LEG -> LEGS + 0.8f;
			case RIGHT_HEEL -> LEGS + 2.2f;
			case LEFT_HEEL -> LEGS + 3f;
			case NAPE -> HELMET + 4f;
			case VISOR -> MASK;
		};
	}

	/** 0 shut, 1 wide open. The nape never opens: the helmet comes from above. */
	public static float open(Plate plate, float t) {
		if (plate == Plate.NAPE) return 0f;
		float shuts = shuts(plate);
		return t < shuts ? ease(t, opens(plate), opens(plate) + OPENS) : PlateSequence.slam((t - shuts) / PlateSequence.SHUT);
	}

	/** By {@link Plate}, as whoever draws a suit wants them. */
	public static float[] open(float t) {
		float[] open = new float[Plate.values().length];
		for (Plate plate : Plate.values()) open[plate.ordinal()] = open(plate, t);
		return open;
	}

	/** When nothing of a piece moves any more: whoever wears it has it from then on. */
	public static float inPlace(SuitPiece piece) {
		float last = 0f;
		for (Plate plate : Plate.values()) if (plate.piece() == piece) last = Math.max(last, shuts(plate) + PlateSequence.SHUT);
		return last;
	}

	/** When it begins to be over what was worn there. */
	public static float covers(SuitPiece piece) {
		return piece == SuitPiece.HELMET ? HELMET : BACK;
	}

	// ------------------------------------------------------------------------------------------------ the body

	/** How far this animation has the limbs, 0 to 1: the rest is how they were held. */
	public static float held(float t) {
		return ease(t, 4f, 14f) * (1f - ease(t, MASK, LENGTH));
	}

	/** How far an arm is held out, radians from the side of the body; it comes back once its glove has shut. */
	public static float arms(float t) {
		return PodRig.ARMS_OUT * (1f - 0.8f * ease(t, ARMS + 9f, MASK + 4f));
	}

	/** The same for a leg. */
	public static float legs(float t) {
		return PodRig.LEGS_OUT * (1f - 0.7f * ease(t, LEGS + 9f, THRUST));
	}

	// ------------------------------------------------------------------------------------------------ light

	/** How hard the jets of the pod push: at their most as it comes and as it leaves. */
	public static float jets(float t) {
		return 1f - 0.5f * ease(t, MATCH, THERE + 2f) * (1f - ease(t, SHUTS + 1f, LEAVES + 1f));
	}

	public static float eyes(float t) {
		return flicker(t - EYES);
	}

	/** Under the feet, in the palms and on the back, once everything has shut. */
	public static float thrusters(float t) {
		return flicker(t - THRUST);
	}

	/** It hesitates, then stays on. */
	private static float flicker(float t) {
		if (t < 0f || t >= 1f && t < 1.8f || t >= 2.8f && t < 3.4f) return 0f;
		return t < 1f ? 0.55f : t < 2.8f ? 0.8f : 1f;
	}

	static float ease(float t, float from, float to) {
		return CaseSequence.ease(t, from, to);
	}
}
