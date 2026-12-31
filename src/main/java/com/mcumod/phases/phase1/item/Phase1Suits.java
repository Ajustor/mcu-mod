package com.mcumod.phases.phase1.item;

import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SuitWeapons;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Phase 1 suits, in film order (Iron Man to the early Iron Legion):
 * <ol>
 *   <li>{@link #PROTOTYPE_RIG} — the bare repulsor frame Tony uses for flight tests: palm repulsors on a harness
 *       (CHEST) + boot jets (BOOTS). Worn by hand. Required in the Mark II and Mark III recipes.</li>
 *   <li>{@link #MARK_I} — cave-built scrap iron suit. Heavy, no repulsors: flamethrower, one rocket at a time,
 *       escape rockets, and nothing to protect the back. No screen nor assistant in its helmet. Put on plate by plate, by hand or by the platform.</li>
 *   <li>{@link #MARK_II} — silver prototype, first suit with repulsors and flight. Ices up at high altitude.</li>
 *   <li>{@link #MARK_III} — red &amp; gold, the first complete suit.</li>
 *   <li>{@link #MARK_IV}, {@link #MARK_VI} — its successors of Iron Man 2, still worn through the gantry.</li>
 *   <li>{@link #MARK_V} — the suitcase: weaker, no flight and no missiles, but always at hand.</li>
 *   <li>{@link #MARK_VII} — The Avengers: called with bracelets, delivered by a pod wherever one stands. Out of them it goes on its own.</li>
 *   <li>{@link #MARK_VIII}, {@link #MARK_IX}, {@link #MARK_X} — first of the Iron Legion: they open for their wearer, and go on their own.</li>
 * </ol>
 */
public final class Phase1Suits {

	private Phase1Suits() {
	}

	private static final Set<SuitPiece> FULL = EnumSet.allOf(SuitPiece.class);

	public static final SuitDefinition PROTOTYPE_RIG = new SuitDefinition("prototype_rig", SuitEquipMode.MANUAL,
			EnumSet.of(SuitPiece.CHEST, SuitPiece.BOOTS), Map.of(
					ActionSlot.PRIMARY, IronManAbilities.REPULSOR), true);

	public static final SuitDefinition MARK_I = new SuitDefinition("mark1", SuitEquipMode.PLATE_BY_PLATE, FULL, Map.of(
			ActionSlot.PRIMARY, IronManAbilities.FLAMETHROWER,
			ActionSlot.SECONDARY, SuitWeapons.SCRAP_ROCKET,
			ActionSlot.UTILITY, IronManAbilities.ROCKET_JUMP), false, true);

	public static final SuitDefinition MARK_II = full("mark2", SuitEquipMode.STATION_ONLY, Map.of());

	/** Every complete suit: palms, chest, and boots that fly. The rest of the keys is what makes each one different; UTILITY is free. */
	public static SuitDefinition full(String id, SuitEquipMode mode, Map<ActionSlot, AbilityId> own) {
		Map<ActionSlot, AbilityId> all = new EnumMap<>(ActionSlot.class);
		all.put(ActionSlot.PRIMARY, IronManAbilities.REPULSOR);
		all.put(ActionSlot.ULTIMATE, IronManAbilities.UNIBEAM);
		all.putAll(own);
		return new SuitDefinition(id, mode, FULL, all, true);
	}

	// SLOT_5 stays free on every suit: it calls them and takes them off.
	public static final SuitDefinition MARK_III = full("mark3", SuitEquipMode.STATION_ONLY, Map.of(
			ActionSlot.SECONDARY, SuitWeapons.SHOULDER_GUNS,
			ActionSlot.SLOT_6, SuitWeapons.FLARES,
			ActionSlot.SLOT_7, SuitWeapons.WRIST_MISSILE));
	public static final SuitDefinition MARK_IV = full("mark4", SuitEquipMode.STATION_ONLY, Map.of(
			ActionSlot.SECONDARY, SuitWeapons.SHOULDER_GUNS,
			ActionSlot.SLOT_6, SuitWeapons.FLARES,
			ActionSlot.SLOT_7, SuitWeapons.WRIST_MISSILE,
			ActionSlot.SLOT_8, SuitWeapons.OPEN_HELMET));
	public static final SuitDefinition MARK_V = new SuitDefinition("mark5", SuitEquipMode.SUITCASE, FULL, Map.of(
			ActionSlot.PRIMARY, IronManAbilities.REPULSOR));
	public static final SuitDefinition MARK_VI = full("mark6", SuitEquipMode.STATION_ONLY, Map.of(
			ActionSlot.SECONDARY, IronManAbilities.MISSILES,
			ActionSlot.SLOT_6, SuitWeapons.GRENADES,
			ActionSlot.SLOT_7, SuitWeapons.WRIST_LASERS));
	/** Those that do not close by themselves: a platform or the ring puts them on. */
	public static final Set<SuitDefinition> FIRST_SIX = Set.of(MARK_I, MARK_II, MARK_III, MARK_IV, MARK_V, MARK_VI);

	/** A piece of that suit. */
	public static boolean isOf(net.minecraft.world.item.ItemStack stack, SuitDefinition suit) {
		return stack.getItem() instanceof MarkSuitPieceItem piece && piece.suit() == suit;
	}

	public static final SuitDefinition MARK_VII = full("mark7", SuitEquipMode.POD, Map.of(
			ActionSlot.SECONDARY, IronManAbilities.MISSILES,
			ActionSlot.SLOT_7, SuitWeapons.HAND_LASERS));
	public static final SuitDefinition MARK_VIII = full("mark8", SuitEquipMode.WALK_IN, Map.of(
			ActionSlot.SECONDARY, IronManAbilities.MISSILES,
			ActionSlot.SLOT_6, SuitWeapons.FLARES,
			ActionSlot.SLOT_7, SuitWeapons.HAND_LASERS,
			ActionSlot.SLOT_8, SuitWeapons.SHOULDER_GUNS));
	public static final SuitDefinition MARK_IX = full("mark9", SuitEquipMode.WALK_IN, Map.of(
			ActionSlot.SECONDARY, IronManAbilities.MISSILES,
			ActionSlot.SLOT_6, SuitWeapons.SIDE_THRUSTERS,
			ActionSlot.SLOT_7, SuitWeapons.HAND_LASERS,
			ActionSlot.SLOT_8, SuitWeapons.FLARES));
	public static final SuitDefinition MARK_X = full("mark10", SuitEquipMode.WALK_IN, Map.of(
			ActionSlot.SECONDARY, IronManAbilities.MISSILES,
			ActionSlot.SLOT_6, SuitWeapons.FLANK_REPULSORS,
			ActionSlot.SLOT_7, SuitWeapons.HAND_LASERS,
			ActionSlot.SLOT_8, SuitWeapons.FLARES));
}
