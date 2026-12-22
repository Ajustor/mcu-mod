package com.mcumod.core.phase;

/** MCU phases. Mod major version N == Phase N. */
public enum ModPhase {
	PHASE_1(1, "phase1"),
	PHASE_2(2, "phase2"),
	PHASE_3(3, "phase3"),
	PHASE_4(4, "phase4");

	private final int number;
	private final String key;

	ModPhase(int number, String key) {
		this.number = number;
		this.key = key;
	}

	public int number() {
		return number;
	}

	public String key() {
		return key;
	}

	/** Prefix used for Phase 2+ ids and assets ({@code p2_...}); Phase 1 ids stay unprefixed for compatibility. */
	public String assetPrefix() {
		return "p" + number + "_";
	}
}
