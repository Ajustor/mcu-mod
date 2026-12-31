package com.mcumod.core.suit;

/**
 * How a piece of plated armour lets a body in and shuts on it. Time is in ticks from the moment it is in its place: less than none while it
 * comes and opens, wide open when it gets there, then the plates shut one after the other and the lamps come on. Taken off, it goes through
 * the same the other way. Whoever draws it, in the air, on a body or in the arms of a platform, asks here: nothing jumps when one takes over
 * from another. No Minecraft types, unit-tested.
 */
public final class PlateSequence {

	/** What turns on a hinge of its own. */
	public enum Plate {
		NAPE(SuitPiece.HELMET, 1), VISOR(SuitPiece.HELMET, 6),
		RIGHT_DOOR(SuitPiece.CHEST, 1), LEFT_DOOR(SuitPiece.CHEST, 4),
		RIGHT_SLEEVE(SuitPiece.CHEST, 1), LEFT_SLEEVE(SuitPiece.CHEST, 1), RIGHT_CUFF(SuitPiece.CHEST, 1), LEFT_CUFF(SuitPiece.CHEST, 1),
		RIGHT_LEG(SuitPiece.LEGS, 1), LEFT_LEG(SuitPiece.LEGS, 3),
		RIGHT_HEEL(SuitPiece.BOOTS, 1), LEFT_HEEL(SuitPiece.BOOTS, 3);

		private final SuitPiece piece;
		private final int from;

		Plate(SuitPiece piece, int from) {
			this.piece = piece;
			this.from = from;
		}

		public SuitPiece piece() {
			return piece;
		}

		/** When it meets the rest of the piece. */
		public float meets() {
			return from + CLICK;
		}
	}

	/** Ticks it begins to open before it is in its place; each plate takes that long to open, then that long to shut. */
	public static final int COMES = 16, OPEN = 7, SHUT = 6;
	/** Ticks the front of a helmet made of plain iron takes to go up: pushed by hand, slowly, and it settles back a little once it is there. */
	public static final int HEAVES = 14;
	private static final float SETTLES = 0.75f;
	/** Ticks the lamps flicker, once the last plate has shut; that a piece takes to let go of a body, all of it open. */
	public static final int LAMPS = 8, LEAVES = 14;
	/** Share of the time to shut after which a plate hits, and how far it bounces. */
	private static final float MEETS = 0.7f, BOUNCE = 0.06f;
	/** Ticks from the moment a plate begins to shut until it hits the rest of its piece. */
	public static final float CLICK = MEETS * SHUT;
	/** When the last plate of each piece begins to shut. */
	private static final int[] LAST = new int[SuitPiece.values().length];

	static {
		for (Plate plate : Plate.values()) LAST[plate.piece.ordinal()] = Math.max(LAST[plate.piece.ordinal()], plate.from);
	}

	private PlateSequence() {
	}

	/** 0 shut, 1 wide open. */
	public static float open(Plate plate, float t) {
		if (t >= 0f) return slam((t - plate.from) / SHUT);
		// The last to shut is the first to open.
		return ease((t + COMES - (last(plate.piece) - plate.from) / 2f) / OPEN);
	}

	/** The way a plate shuts: ever faster, then a small bounce. @param x 0 as it begins, 1 once it is done */
	public static float slam(float x) {
		if (x <= 0f) return 1f;
		if (x >= 1f) return 0f;
		return x < MEETS ? 1f - x * x / (MEETS * MEETS) : BOUNCE * (float) Math.sin(Math.PI * (x - MEETS) / (1f - MEETS));
	}

	private static int last(SuitPiece piece) {
		return LAST[piece.ordinal()];
	}

	/** Ticks until all of it has shut. */
	public static int shut(SuitPiece piece) {
		return last(piece) + SHUT;
	}

	/** Ticks until nothing of it moves nor flickers any more. */
	public static int done(SuitPiece piece) {
		return shut(piece) + LAMPS;
	}

	/** How bright the lamps of a piece are, 0 to 1: out while it is open, and they flicker before they stay on. */
	public static float lamps(SuitPiece piece, float t) {
		return t < 0f ? clamp(-(t + COMES - 3f) / 3f) : flicker(t - shut(piece));
	}

	private static float flicker(float t) {
		if (t < 0f || t >= 1f && t < 2.6f || t >= 4f && t < 5.2f) return 0f;
		return t < 1f ? 0.55f : t < 4f ? 0.8f : t < 6.5f ? 1f : t < LAMPS ? 0.75f : 1f;
	}

	/** The same time for a piece that lets go of a body: it opens on it, leaves, and shuts on its way. @param ticks since it was told to */
	public static float leaving(SuitPiece piece, float ticks) {
		float left = LEAVES - Math.max(0f, ticks), shut = shut(piece);
		return left <= shut ? left : shut + LAMPS * (left - shut) / (LEAVES - shut);
	}

	/** The visor of a helmet that stays on, at the wish of whoever wears it. @param t ticks since it began to move */
	public static float visor(boolean opens, float t) {
		return opens ? ease(t / OPEN) : open(Plate.VISOR, Plate.VISOR.from + t);
	}

	/** The same for one without any motor: it takes longer to lift, and falls as fast as the others shut. */
	public static float heavyVisor(boolean opens, float t) {
		float x = clamp(t / HEAVES);
		return !opens ? visor(false, t) : x < SETTLES ? ease(x / SETTLES) : 1f - BOUNCE * (float) Math.sin(Math.PI * (x - SETTLES) / (1f - SETTLES));
	}

	/** The eyes behind it. */
	public static float eyes(boolean opens, float t) {
		return opens ? clamp(1f - t / 2f) : lamps(SuitPiece.HELMET, Plate.VISOR.from + t);
	}

	private static float ease(float x) {
		x = clamp(x);
		return x * x * (3f - 2f * x);
	}

	private static float clamp(float v) {
		return Math.max(0f, Math.min(1f, v));
	}
}
