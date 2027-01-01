package com.mcumod.phases.phase3.knowhere;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/** The many peoples one meets at Knowhere: whose face, what grows on it, and how tall they stand beside a player. */
public enum FolkLook {
	MECHANIC(0.88f, Part.EARS, Part.GOGGLES, Part.PACK),
	GUNSMITH(1.12f, Part.HORNS, Part.SNOUT),
	VICTUALLER(0.95f, Part.CAP),
	ANTIQUARY(1.06f, Part.ANTENNAE, Part.COAT),
	BARKEEP(1.02f, Part.TENTACLES),
	DRIFTER_0(1f, Part.CREST),
	DRIFTER_1(0.96f, Part.EARS, Part.COAT),
	DRIFTER_2(0.92f, Part.ANTENNAE),
	DRIFTER_3(1.06f, Part.HORNS, Part.PACK),
	DRIFTER_4(0.84f, Part.CAP, Part.GOGGLES),
	DRIFTER_5(1f, Part.TENTACLES, Part.COAT),
	OUTLAW_0(1.08f, Part.HORNS, Part.COAT),
	OUTLAW_1(1f, Part.CREST, Part.GOGGLES, Part.PACK),
	OUTLAW_2(1.04f, Part.TENTACLES, Part.SNOUT, Part.COAT),
	CREW_PILOT(1f, Part.CREST, Part.GOGGLES, Part.COAT),
	CREW_MECHANIC(1.08f, Part.TENTACLES, Part.PACK, Part.GOGGLES),
	CREW_BRUISER(1.24f, Part.HORNS, Part.SNOUT),
	CREW_HEALER(0.96f, Part.LEAVES, Part.COAT);

	/** What a body may have that another has not. */
	public enum Part {
		HORNS, ANTENNAE, EARS, CREST, TENTACLES, CAP, SNOUT, GOGGLES, COAT, PACK, LEAVES;

		public final String id = name().toLowerCase(Locale.ROOT);
	}

	/** How many kinds of passers-by, and of outlaws. */
	public static final int DRIFTERS = 6, OUTLAWS = 3;

	public final String id = name().toLowerCase(Locale.ROOT);
	public final float size;
	private final Set<Part> parts;

	FolkLook(float size, Part first, Part... more) {
		this.size = size;
		parts = EnumSet.of(first, more);
	}

	public boolean has(Part part) {
		return parts.contains(part);
	}

	public static FolkLook drifter(int which) {
		return values()[DRIFTER_0.ordinal() + Math.floorMod(which, DRIFTERS)];
	}

	/** @param which in the order of {@code CrewRules.Member} */
	public static FolkLook crew(int which) {
		return values()[CREW_PILOT.ordinal() + which];
	}

	public static FolkLook outlaw(int which) {
		return values()[OUTLAW_0.ordinal() + Math.floorMod(which, OUTLAWS)];
	}
}
