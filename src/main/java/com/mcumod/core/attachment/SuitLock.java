package com.mcumod.core.attachment;

import com.mojang.serialization.Codec;

/**
 * Bitmask of armour slots (by {@link com.mcumod.core.suit.SuitPiece} ordinal) that were legitimately filled by a
 * platform. Server-only, persistent. Any STATION_ONLY piece found in a slot whose bit is not set is ejected.
 */
public record SuitLock(int sealedMask) {

	public static final SuitLock NONE = new SuitLock(0);
	public static final Codec<SuitLock> CODEC = Codec.INT.xmap(SuitLock::new, SuitLock::sealedMask);

	public boolean isSealed(int pieceOrdinal) {
		return (sealedMask & (1 << pieceOrdinal)) != 0;
	}

	public SuitLock seal(int pieceOrdinal) {
		return new SuitLock(sealedMask | (1 << pieceOrdinal));
	}

	public SuitLock unseal(int pieceOrdinal) {
		return new SuitLock(sealedMask & ~(1 << pieceOrdinal));
	}
}
