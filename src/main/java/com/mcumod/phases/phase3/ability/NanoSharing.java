package com.mcumod.phases.phase3.ability;

import com.mcumod.core.matter.MovingMatter;
import com.mcumod.core.matter.Needs;
import com.mcumod.core.suit.SuitPart;
import java.util.Arrays;
import java.util.Set;

/** What {@link MovingMatter} is told about the nanites of a suit: how many there are left, and where they are wanted. Numbers only, unit-tested. */
public final class NanoSharing {

	/** Ticks they take to flow from one part to another. */
	public static final int FLOW = 8;
	/** Of a whole suit: a missing share is told to everybody in steps of that size. */
	public static final int STEPS = 100;
	/** Below that much wear a suit is as good as new. From there on it loses its nanites, up to this share of them. */
	private static final float SCRATCHES = 0.04f, WORN_OUT = 0.9f, LOST = 0.75f;
	/** Steps it must be away from what was told last before something else is: a stitch closes a hole and what it costs the store opens it again. */
	private static final float HOLDS = 0.9f;
	/** Of those, how many a full store makes up for. */
	private static final float MADE_UP = 0.3f;
	/** Blows of a fall that the legs take when all the nanites are there, and what each of them costs. */
	private static final float SOFTENED = 0.6f, PER_BLOW = 1.5f;

	/** What each part takes to cover, in square units of its model, by the order of the enum. */
	private static final float[] SIZES = {192, 224, 352, 112, 112, 112, 112, 384};
	/** The head and what is around the reactor are never bare. */
	private static final float[] LEAST = {0, 0, 0.25f, 0, 0, 0, 0, 0.25f};

	/** What the wearer does that some parts are for. Sent as bits: new ones at the end. */
	public enum Need {
		/** The thrusters. */
		FLIGHT(8, 2, 10, SuitPart.BOOTS, SuitPart.RIGHT_GLOVE, SuitPart.LEFT_GLOVE),
		/** The ground comes: this one goes before anything else. */
		FALL(24, 1, 8, SuitPart.BOOTS, SuitPart.LEGS),
		RIGHT_ARM(8, 0, 10, SuitPart.RIGHT_ARM, SuitPart.RIGHT_GLOVE),
		LEFT_ARM(8, 0, 10, SuitPart.LEFT_ARM, SuitPart.LEFT_GLOVE),
		RIGHT_SHIELD(8, 0, 10, SuitPart.RIGHT_ARM, SuitPart.RIGHT_GLOVE, SuitPart.TORSO),
		LEFT_SHIELD(8, 0, 10, SuitPart.LEFT_ARM, SuitPart.LEFT_GLOVE, SuitPart.TORSO),
		/** Under water or in space, helmet closed. */
		SEALED(12, 4, 20, SuitPart.HELMET);

		private static final Need[] ALL = values();

		/** How much more those parts are wanted than the others. */
		private final float want;
		private final int rises, lingers;
		private final Set<SuitPart> parts;

		Need(float want, int rises, int lingers, SuitPart... parts) {
			this.want = want;
			this.rises = rises;
			this.lingers = lingers;
			this.parts = Set.of(parts);
		}

		public int bit() {
			return 1 << ordinal();
		}
	}

	private NanoSharing() {
	}

	public static MovingMatter matter() {
		return new MovingMatter(SIZES, LEAST, FLOW);
	}

	/** Those of one player: a situation that comes and goes from one tick to the next moves nothing. */
	public static Needs needs() {
		return new Needs(Arrays.stream(Need.ALL).mapToInt(n -> n.rises).toArray(), Arrays.stream(Need.ALL).mapToInt(n -> n.lingers).toArray());
	}

	/** How much each part is wanted. For several things at once, a part is wanted as much as the one that wants it most. */
	public static float[] wanted(int needs) {
		float[] wanted = new float[SIZES.length];
		Arrays.fill(wanted, 1f);
		for (Need need : Need.ALL) {
			if ((needs & need.bit()) == 0) continue;
			for (SuitPart part : need.parts) wanted[part.ordinal()] = Math.max(wanted[part.ordinal()], need.want);
		}
		return wanted;
	}

	/** @param wear of each part, 0 to 1; @param there the parts that are worn, a bit each; @return that of all of them together */
	public static float wear(float[] wear, int there) {
		float worn = 0f, all = 0f;
		for (int i = 0; i < SIZES.length; i++) {
			if ((there >> i & 1) == 0) continue;
			worn += SIZES[i] * wear[i];
			all += SIZES[i];
		}
		return all <= 0f ? 0f : worn / all;
	}

	/**
	 * Steps out of {@link #STEPS} that nothing is left to cover. None for a suit without wear, whatever is in the store: those that make
	 * a weapon do not come from what covers the body.
	 *
	 * @param store 0 to 1
	 */
	public static int missing(float wear, float store) {
		return Math.round(lost(wear, store));
	}

	/** The same from one moment to the next: the edge of a hole does not go back and forth. @param told the last time */
	public static int missing(float wear, float store, int told) {
		float lost = lost(wear, store);
		return Math.abs(lost - told) < HOLDS ? told : Math.round(lost);
	}

	private static float lost(float wear, float store) {
		float lost = Math.clamp((wear - SCRATCHES) / (WORN_OUT - SCRATCHES), 0f, 1f) * LOST;
		return STEPS * lost * (1f - MADE_UP * Math.clamp(store, 0f, 1f));
	}

	public static float left(int missing) {
		return missing <= 0 ? 1f : 1f - Math.min(missing, STEPS) / (float) STEPS;
	}

	/**
	 * What the legs take of the damage of a fall.
	 *
	 * @param falling ticks since the nanites were wanted there
	 * @param cover   of the legs and boots
	 * @param store   nanites left, which is what it costs
	 */
	public static float softened(float damage, int falling, float cover, float store) {
		float arrived = Math.clamp(falling / (float) FLOW, 0f, 1f);
		return Math.min(damage * SOFTENED * arrived * Math.clamp(cover, 0f, 1f), Math.max(0f, store) / PER_BLOW);
	}

	/** Nanites used up by that. */
	public static float price(float softened) {
		return softened * PER_BLOW;
	}

	/** Of the legs and boots together. */
	public static float cover(MovingMatter matter, int there) {
		float covered = 0f, all = 0f;
		for (SuitPart part : Need.FALL.parts) {
			int i = part.ordinal();
			all += SIZES[i];
			if ((there >> i & 1) != 0) covered += SIZES[i] * matter.cover(i, 1f);
		}
		return covered / all;
	}

	/** For the tests: what the parts take together. */
	static float size(SuitPart part) {
		return SIZES[part.ordinal()];
	}
}
