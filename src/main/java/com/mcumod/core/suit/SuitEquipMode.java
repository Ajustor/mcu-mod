package com.mcumod.core.suit;

/**
 * How a suit gets on the wearer. Phase 1 Mark suits are {@link #STATION_ONLY}; later phases switch a suit to
 * another mode without touching the gantry or equip logic.
 */
public enum SuitEquipMode {
	/** Ordinary armour: equipped by hand (flight-test prototype rig). */
	MANUAL,
	/** Only via the armor gantry (Mark III, v1.0). Manual equip from the inventory is refused. */
	STATION_ONLY,
	/** Autonomous suit: the wearer steps into it (Mark 43). */
	WALK_IN,
	/** Pieces fly in / assemble on the wearer (Mark 42, later nanotech). */
	MODULAR_ASSEMBLY
}
