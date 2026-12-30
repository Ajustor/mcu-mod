package com.mcumod.core.suit;

/**
 * How a suit gets on the wearer. Most of the first Mark suits are {@link #STATION_ONLY}; later phases switch a suit to
 * another mode without touching the platform or equip logic.
 */
public enum SuitEquipMode {
	/** Ordinary armour: equipped by hand (flight-test prototype rig). */
	MANUAL,
	/** Only via the suit-up platform (Mark III). Manual equip from the inventory is refused. */
	STATION_ONLY,
	/** Made in a cave, without any machine: plate after plate by hand like ordinary armour, or by the suit-up platform (Mark I). */
	PLATE_BY_PLATE,
	/** Autonomous suit: the wearer steps into it (Mark VIII to X, Mark 43). */
	WALK_IN,
	/** Folded in a suitcase carried around, which unfolds onto the wearer (Mark V). */
	SUITCASE,
	/** Kept far away, called with bracelets and delivered from the sky in a pod (Mark VII). Left standing, it is like those one steps into. */
	POD,
	/** Kept in orbit, dropped on call and worn over another suit (Mark 44, the Hulkbuster). */
	ORBITAL,
	/** Pieces fly in / assemble on the wearer (Mark 42). */
	MODULAR_ASSEMBLY,
	/** Kept in a housing on the chest, flows out of the arc reactor over the body (Mark 50, Mark 85). */
	NANOTECH;

	/** Made of plates that open to let a body in: neither cloth nor a frame put on by hand, nor nanites that flow. */
	public boolean isPlated() {
		return this != MANUAL && this != NANOTECH;
	}
}
