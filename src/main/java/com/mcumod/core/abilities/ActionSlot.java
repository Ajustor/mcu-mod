package com.mcumod.core.abilities;

import java.util.List;

/**
 * Generic places for abilities, decoupled from the held item, so HUD and key bindings stay stable across phases. The first five are keys:
 * they follow the worn equipment until the player assigns something else. The last three are the reserve: equipment and powers offer abilities
 * there, nothing is pressed there, and {@link InputRouter} brings them to a key. Ordinals are the save and network ids: only append.
 */
public enum ActionSlot {
	PRIMARY, SECONDARY, UTILITY, ULTIMATE, SLOT_5, SLOT_6, SLOT_7, SLOT_8;

	private static final List<ActionSlot> KEYS = List.of(PRIMARY, SECONDARY, UTILITY, ULTIMATE, SLOT_5), RESERVE = List.of(SLOT_6, SLOT_7, SLOT_8);

	/** Those a player presses, sees and assigns. */
	public static List<ActionSlot> keys() {
		return KEYS;
	}

	/** Those that only hold what is offered besides the keys. */
	public static List<ActionSlot> reserve() {
		return RESERVE;
	}

	public boolean isKey() {
		return KEYS.contains(this);
	}

	public static ActionSlot byOrdinal(int i) {
		ActionSlot[] values = values();
		return i >= 0 && i < values.length ? values[i] : PRIMARY;
	}
}
