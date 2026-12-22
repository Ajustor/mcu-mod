package com.mcumod.phases.phase1.item;

import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Phase 1 suits, in film order (Iron Man, 2008):
 * <ol>
 *   <li>{@link #PROTOTYPE_RIG} — the bare repulsor frame Tony uses for flight tests: palm repulsors on a harness
 *       (CHEST) + boot jets (BOOTS). Worn by hand. Required in the Mark II and Mark III recipes.</li>
 *   <li>{@link #MARK_I} — cave-built scrap iron suit. Heavy, no repulsors: flamethrower and escape rockets.</li>
 *   <li>{@link #MARK_II} — silver prototype, first suit with repulsors and flight.</li>
 *   <li>{@link #MARK_III} — red &amp; gold, the definitive Phase 1 suit.</li>
 * </ol>
 */
public final class Phase1Suits {

	private Phase1Suits() {
	}

	private static final Set<SuitPiece> FULL = EnumSet.allOf(SuitPiece.class);

	public static final SuitDefinition PROTOTYPE_RIG = new SuitDefinition("prototype_rig", SuitEquipMode.MANUAL,
			EnumSet.of(SuitPiece.CHEST, SuitPiece.BOOTS), Map.of(
					ActionSlot.PRIMARY, IronManAbilities.REPULSOR,
					ActionSlot.UTILITY, IronManAbilities.HOVER));

	public static final SuitDefinition MARK_I = new SuitDefinition("mark1", SuitEquipMode.STATION_ONLY, FULL, Map.of(
			ActionSlot.PRIMARY, IronManAbilities.FLAMETHROWER,
			ActionSlot.UTILITY, IronManAbilities.ROCKET_JUMP));

	public static final SuitDefinition MARK_II = new SuitDefinition("mark2", SuitEquipMode.STATION_ONLY, FULL, Map.of(
			ActionSlot.PRIMARY, IronManAbilities.REPULSOR,
			ActionSlot.UTILITY, IronManAbilities.HOVER));

	public static final SuitDefinition MARK_III = new SuitDefinition("mark3", SuitEquipMode.STATION_ONLY, FULL, Map.of(
			ActionSlot.PRIMARY, IronManAbilities.REPULSOR,
			ActionSlot.SECONDARY, IronManAbilities.MISSILES,
			ActionSlot.UTILITY, IronManAbilities.HOVER,
			ActionSlot.ULTIMATE, IronManAbilities.UNIBEAM));
}
