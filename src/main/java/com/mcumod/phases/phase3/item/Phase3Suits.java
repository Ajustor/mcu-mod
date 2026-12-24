package com.mcumod.phases.phase3.item;

import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.core.suit.SuitPiece;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/** Phase 3 suits. */
public final class Phase3Suits {

	/** Woven vibranium: keeps the blows it receives (see {@code PantherAbilities}). Put on by hand, needs no reactor. */
	public static final SuitDefinition BLACK_PANTHER = new SuitDefinition("black_panther", SuitEquipMode.MANUAL, EnumSet.allOf(SuitPiece.class), Map.of());

	public static final List<SuitDefinition> ALL = List.of(BLACK_PANTHER);

	private Phase3Suits() {
	}
}
