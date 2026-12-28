package com.mcumod.client.render;

import com.mcumod.core.suit.PlateSequence;
import com.mcumod.core.suit.PlateSequence.Plate;
import com.mcumod.core.suit.SuitPart;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.util.Mth;

/**
 * How plated armour is open on one frame, see {@link PlateSequence}: on a body, in the air, or standing empty. Whoever draws a suit puts it in
 * {@link McuRenderData#PLATES} when any of it moves.
 *
 * @param open   by {@link Plate}, 0 shut to 1 wide open
 * @param lamps  by {@link SuitPart}, 0 to 1
 * @param coming by {@link SuitPart}: ticks left, below 0, for one that comes round from behind whoever put it on by hand
 * @param spread how far arms and legs are held apart for somebody to step in
 * @param toes   the boots open in front, and not at the heel
 * @param shins  there is no boot around the shins
 */
public record SuitPlates(float[] open, float[] lamps, float[] coming, float spread, boolean toes, boolean shins) {

	private static final Map<SuitPart, Set<Plate>> PLATES = new EnumMap<>(Map.of(
			SuitPart.HELMET, EnumSet.of(Plate.NAPE, Plate.VISOR), SuitPart.TORSO, EnumSet.of(Plate.RIGHT_DOOR, Plate.LEFT_DOOR),
			SuitPart.RIGHT_ARM, EnumSet.of(Plate.RIGHT_SLEEVE), SuitPart.LEFT_ARM, EnumSet.of(Plate.LEFT_SLEEVE),
			SuitPart.RIGHT_GLOVE, EnumSet.of(Plate.RIGHT_CUFF), SuitPart.LEFT_GLOVE, EnumSet.of(Plate.LEFT_CUFF),
			SuitPart.LEGS, EnumSet.of(Plate.RIGHT_LEG, Plate.LEFT_LEG), SuitPart.BOOTS, EnumSet.of(Plate.RIGHT_HEEL, Plate.LEFT_HEEL)));

	/** What opens on that part. */
	public static Set<Plate> of(SuitPart part) {
		return PLATES.get(part);
	}

	/** All of it shut, and lit. */
	public static SuitPlates shut(boolean shins) {
		return shut(0f, false, shins);
	}

	/** All of it shut, without power. */
	public static SuitPlates dark() {
		SuitPlates plates = shut(false);
		Arrays.fill(plates.lamps, 0f);
		return plates;
	}

	private static SuitPlates shut(float spread, boolean toes, boolean shins) {
		float[] lamps = new float[SuitPart.values().length];
		Arrays.fill(lamps, 1f);
		return new SuitPlates(new float[Plate.values().length], lamps, new float[lamps.length], spread, toes, shins);
	}

	/** One that somebody steps into: the mask first, then the chest, the arms, the legs and the boots. @param opening of the whole, 0 to 1 */
	static SuitPlates standing(float opening) {
		SuitPlates plates = shut(Mth.clamp(opening * 2f, 0f, 1f), true, false);
		for (Plate plate : Plate.values()) {
			float from = switch (plate) {
				case NAPE -> 1f; // nobody comes from there
				case VISOR -> 0f;
				case RIGHT_DOOR, LEFT_DOOR -> 0.12f;
				case RIGHT_SLEEVE, LEFT_SLEEVE, RIGHT_CUFF, LEFT_CUFF -> 0.28f;
				case RIGHT_LEG, LEFT_LEG -> 0.38f;
				case RIGHT_HEEL, LEFT_HEEL -> 0.5f;
			};
			plates.open[plate.ordinal()] = (float) Mth.smoothstep(Mth.clamp((opening - from) * 2f, 0f, 1f));
		}
		Arrays.fill(plates.lamps, Math.max(0f, 1f - 6f * opening));
		return plates;
	}

	/** That part, so many ticks from the moment it is in its place; the more open of the two if it was given another time already. */
	public SuitPlates at(SuitPart part, float t) {
		for (Plate plate : of(part)) open[plate.ordinal()] = Math.max(open[plate.ordinal()], PlateSequence.open(plate, t));
		lamps[part.ordinal()] = Math.min(lamps[part.ordinal()], PlateSequence.lamps(part.piece(), t));
		return this;
	}

	/** Both at once. @param other or null */
	public SuitPlates with(SuitPlates other) {
		if (other == null) return this;
		for (int i = 0; i < open.length; i++) open[i] = Math.max(open[i], other.open[i]);
		for (int i = 0; i < lamps.length; i++) lamps[i] = Math.min(lamps[i], other.lamps[i]);
		return this;
	}

	/** The mask alone, at the wish of the wearer. */
	public void visor(float up, float eyes) {
		open[Plate.VISOR.ordinal()] = Math.max(open[Plate.VISOR.ordinal()], up);
		lamps[SuitPart.HELMET.ordinal()] = Math.min(lamps[SuitPart.HELMET.ordinal()], eyes);
	}

	/** Of the most open plate. */
	public float widest() {
		float widest = 0f;
		for (float one : open) widest = Math.max(widest, one);
		return widest;
	}

	/** Not as it is on somebody who has it on. */
	public boolean moves(SuitPart part) {
		if (lamps[part.ordinal()] < 1f || coming[part.ordinal()] < 0f) return true;
		for (Plate plate : of(part)) if (open[plate.ordinal()] > 0f) return true;
		return false;
	}
}
