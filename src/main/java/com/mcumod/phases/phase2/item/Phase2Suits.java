package com.mcumod.phases.phase2.item;

import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase2.ability.Hulkbuster;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Phase 2 suits: no gantry any more.
 * <ul>
 *   <li>{@link #MARK_42} flies to its owner piece by piece (Iron Man 3).</li>
 *   <li>{@link #MARK_43} stands guard on its own and opens for its owner to step in (Age of Ultron).</li>
 *   <li>{@link #HULKBUSTER}, the Mark 44, is dropped from orbit around the Mark 43 ({@link Hulkbuster}).</li>
 *   <li>{@link #CLOAK} is a relic, but it is worn and drawn exactly like a one-piece suit.</li>
 * </ul>
 */
public final class Phase2Suits {

	private Phase2Suits() {
	}

	private static final Set<SuitPiece> FULL = EnumSet.allOf(SuitPiece.class);
	private static final Map<ActionSlot, AbilityId> ARSENAL = Map.of(
			ActionSlot.PRIMARY, IronManAbilities.REPULSOR,
			ActionSlot.SECONDARY, IronManAbilities.MISSILES,
			ActionSlot.UTILITY, IronManAbilities.HOVER,
			ActionSlot.ULTIMATE, IronManAbilities.UNIBEAM);

	public static final SuitDefinition MARK_42 = new SuitDefinition("mark42", SuitEquipMode.MODULAR_ASSEMBLY, FULL, ARSENAL);
	public static final SuitDefinition MARK_43 = new SuitDefinition("mark43", SuitEquipMode.WALK_IN, FULL, ARSENAL);
	public static final SuitDefinition HULKBUSTER = new SuitDefinition("mark44", SuitEquipMode.ORBITAL, FULL, Map.of(
			ActionSlot.PRIMARY, IronManAbilities.REPULSOR,
			ActionSlot.SECONDARY, Hulkbuster.JACKHAMMER,
			ActionSlot.UTILITY, IronManAbilities.HOVER,
			ActionSlot.ULTIMATE, IronManAbilities.UNIBEAM));
	public static final SuitDefinition CLOAK = new SuitDefinition("cloak_of_levitation", SuitEquipMode.MANUAL,
			EnumSet.of(SuitPiece.CHEST), Map.of());
}
