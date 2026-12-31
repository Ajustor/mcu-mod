package com.mcumod.core.suit;

import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.ActionSlot;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Declarative description of a suit (Mark I, Mark II, prototype rig...). Items reference their definition; ability
 * providers read it to know what the worn pieces grant. Adding a suit = adding a definition, no new logic.
 *
 * @param id        stable id, also the item id prefix and the equipment asset name ({@code mark2} → {@code mcu:mark2_helmet})
 * @param equipMode how the pieces get on the wearer
 * @param pieces    pieces this suit has (the prototype rig only has CHEST + BOOTS)
 * @param abilities what each key does by default. UTILITY comes from the BOOTS (jets), the rest from the CHEST
 * @param flies     its BOOTS carry their wearer. On no key: one takes off by jumping twice
 * @param crude     hammered out of scraps, without any electronics: nothing to read on its visor, and nobody to talk to in there
 */
public record SuitDefinition(String id, SuitEquipMode equipMode, Set<SuitPiece> pieces, Map<ActionSlot, AbilityId> abilities, boolean flies, boolean crude) {

	public SuitDefinition {
		pieces = Set.copyOf(pieces);
		abilities = Map.copyOf(abilities);
	}

	/** One with all that a workshop puts in it. */
	public SuitDefinition(String id, SuitEquipMode equipMode, Set<SuitPiece> pieces, Map<ActionSlot, AbilityId> abilities, boolean flies) {
		this(id, equipMode, pieces, abilities, flies, false);
	}

	/** One that stays on the ground. */
	public SuitDefinition(String id, SuitEquipMode equipMode, Set<SuitPiece> pieces, Map<ActionSlot, AbilityId> abilities) {
		this(id, equipMode, pieces, abilities, false);
	}

	/** Pieces are locked on the wearer: only a suit-up platform puts them on or takes them off. */
	public boolean isStationOnly() {
		return equipMode == SuitEquipMode.STATION_ONLY;
	}

	/** Goes on and comes off by hand, piece by piece: like any armour, it is in nobody's way. */
	public boolean isByHand() {
		return equipMode == SuitEquipMode.MANUAL || equipMode == SuitEquipMode.PLATE_BY_PLATE;
	}

	/** Never put on by hand: only its beacon or its housing does it, over what goes underneath. */
	public boolean isCarrierOnly() {
		return equipMode == SuitEquipMode.ORBITAL || equipMode == SuitEquipMode.NANOTECH;
	}

	/** Stands and goes on its own: it opens for its wearer, waits in a charging station and comes when called, wherever that is. */
	public boolean isAutonomous() {
		return equipMode == SuitEquipMode.WALK_IN || equipMode == SuitEquipMode.POD || travelsInPieces();
	}

	/** Each of its {@link SuitPart parts} goes its own way: one can leave, come and stay without the others. */
	public boolean travelsInPieces() {
		return equipMode == SuitEquipMode.MODULAR_ASSEMBLY;
	}

	/** A suit of Iron Man, run by the reactor; the others are clothes. */
	public boolean isPowered() {
		return !abilities.isEmpty();
	}

	/** Ability this piece grants on this key, if any. */
	public Optional<AbilityId> grant(SuitPiece piece, ActionSlot slot) {
		SuitPiece owner = slot == ActionSlot.UTILITY ? SuitPiece.BOOTS : SuitPiece.CHEST;
		return piece == owner ? Optional.ofNullable(abilities.get(slot)) : Optional.empty();
	}
}
