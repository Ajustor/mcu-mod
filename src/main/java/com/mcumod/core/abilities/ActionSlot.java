package com.mcumod.core.abilities;

/**
 * Generic action keys, decoupled from the held item, so HUD and key bindings stay stable across phases. The first
 * four follow the worn equipment until the player assigns something else; the last four are free. Ordinals are the
 * save and network ids: only append.
 */
public enum ActionSlot {
	PRIMARY, SECONDARY, UTILITY, ULTIMATE, SLOT_5, SLOT_6, SLOT_7, SLOT_8;

	public static ActionSlot byOrdinal(int i) {
		ActionSlot[] values = values();
		return i >= 0 && i < values.length ? values[i] : PRIMARY;
	}
}
