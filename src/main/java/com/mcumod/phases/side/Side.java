package com.mcumod.phases.side;

import java.util.Locale;

/** Whom one works for. No power depends on it, and it gives none. */
public enum Side {
	/** On nobody's side: everyone at first, and most for ever. */
	FREE,
	SHIELD,
	HYDRA;

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** Nobody's for a name that is not known. */
	public static Side of(String id) {
		for (Side side : values()) if (side.id().equals(id)) return side;
		return FREE;
	}
}
