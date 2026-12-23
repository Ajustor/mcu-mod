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
 * Phase 1 suits, in film order (Iron Man to the early Iron Legion):
 * <ol>
 *   <li>{@link #PROTOTYPE_RIG} — the bare repulsor frame Tony uses for flight tests: palm repulsors on a harness
 *       (CHEST) + boot jets (BOOTS). Worn by hand. Required in the Mark II and Mark III recipes.</li>
 *   <li>{@link #MARK_I} — cave-built scrap iron suit. Heavy, no repulsors: flamethrower and escape rockets.</li>
 *   <li>{@link #MARK_II} — silver prototype, first suit with repulsors and flight.</li>
 *   <li>{@link #MARK_III} — red &amp; gold, the first complete suit.</li>
 *   <li>{@link #MARK_IV}, {@link #MARK_VI} — its successors of Iron Man 2, still worn through the gantry.</li>
 *   <li>{@link #MARK_V} — the suitcase: weaker, no flight and no missiles, but always at hand.</li>
 *   <li>{@link #MARK_VII} — The Avengers: called with bracelets, delivered by a pod wherever one stands.</li>
 *   <li>{@link #MARK_VIII}, {@link #MARK_IX}, {@link #MARK_X} — first of the Iron Legion, back at the gantry.</li>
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

	private static final Map<ActionSlot, AbilityId> ARSENAL = Map.of(
			ActionSlot.PRIMARY, IronManAbilities.REPULSOR,
			ActionSlot.SECONDARY, IronManAbilities.MISSILES,
			ActionSlot.UTILITY, IronManAbilities.HOVER,
			ActionSlot.ULTIMATE, IronManAbilities.UNIBEAM);

	public static final SuitDefinition MARK_III = new SuitDefinition("mark3", SuitEquipMode.STATION_ONLY, FULL, ARSENAL);
	public static final SuitDefinition MARK_IV = new SuitDefinition("mark4", SuitEquipMode.STATION_ONLY, FULL, ARSENAL);
	public static final SuitDefinition MARK_V = new SuitDefinition("mark5", SuitEquipMode.SUITCASE, FULL, Map.of(
			ActionSlot.PRIMARY, IronManAbilities.REPULSOR,
			ActionSlot.UTILITY, IronManAbilities.ROCKET_JUMP));
	public static final SuitDefinition MARK_VI = new SuitDefinition("mark6", SuitEquipMode.STATION_ONLY, FULL, ARSENAL);
	public static final SuitDefinition MARK_VII = new SuitDefinition("mark7", SuitEquipMode.POD, FULL, ARSENAL);
	public static final SuitDefinition MARK_VIII = new SuitDefinition("mark8", SuitEquipMode.STATION_ONLY, FULL, ARSENAL);
	public static final SuitDefinition MARK_IX = new SuitDefinition("mark9", SuitEquipMode.STATION_ONLY, FULL, ARSENAL);
	public static final SuitDefinition MARK_X = new SuitDefinition("mark10", SuitEquipMode.STATION_ONLY, FULL, ARSENAL);
}
