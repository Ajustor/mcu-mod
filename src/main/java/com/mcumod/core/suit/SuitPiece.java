package com.mcumod.core.suit;

/**
 * Suit pieces in assembly order (boots → legs → chest → helmet). Disassembly runs in reverse.
 * Gauntlets are part of the chestplate in v1.0 (no extra vanilla slot).
 */
public enum SuitPiece {
	BOOTS, LEGS, CHEST, HELMET;

	public static SuitPiece byOrdinal(int i) {
		return values()[Math.max(0, Math.min(values().length - 1, i))];
	}
}
