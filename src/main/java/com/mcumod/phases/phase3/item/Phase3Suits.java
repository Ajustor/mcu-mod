package com.mcumod.phases.phase3.item;

import com.mcumod.phases.phase3.ability.Mark45Weapons;
import com.mcumod.phases.phase3.ability.Mark85Weapons;
import com.mcumod.phases.phase3.ability.NanoSuit;
import com.mcumod.phases.phase3.ability.Phase3SuitWeapons;
import com.mcumod.phases.phase2.ability.Phase2SuitWeapons;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase1.ability.SuitWeapons;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.core.abilities.ActionSlot;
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

	/** Made by Stark for the kid from Queens. The web-shooters are built in. */
	public static final SuitDefinition SPIDER_MAN = new SuitDefinition("spider_man", SuitEquipMode.MANUAL, EnumSet.allOf(SuitPiece.class), Map.of());

	/** Hank Pym's suit, repaired by Scott Lang: the regulator, and a helmet that talks to ants. */
	public static final SuitDefinition ANT_MAN = new SuitDefinition("ant_man", SuitEquipMode.MANUAL, EnumSet.allOf(SuitPiece.class), Map.of());

	/** Civil War: opens for its wearer like the Mark 43, and studies who it fights. */
	public static final SuitDefinition MARK_46 = new SuitDefinition("mark46", SuitEquipMode.WALK_IN, EnumSet.allOf(SuitPiece.class), Phase1Suits.suit(Map.of(
			ActionSlot.SECONDARY, IronManAbilities.MISSILES,
			ActionSlot.SLOT_6, Phase3SuitWeapons.ANALYSIS,
			ActionSlot.SLOT_7, SuitWeapons.HAND_LASERS)));

	/** Homecoming: the one that fishes people out of trouble. */
	public static final SuitDefinition MARK_47 = new SuitDefinition("mark47", SuitEquipMode.WALK_IN, EnumSet.allOf(SuitPiece.class), Phase1Suits.suit(Map.of(
			ActionSlot.SECONDARY, Phase2SuitWeapons.SHOULDER_MUNITIONS,
			ActionSlot.SLOT_6, Phase2SuitWeapons.INFRARED,
			ActionSlot.SLOT_7, Phase3SuitWeapons.RESCUE)));

	/** Infinity War: nanites kept on the chest. What the second key does depends on the weapon they make ({@link NanoSuit}). */
	public static final SuitDefinition MARK_50 = new SuitDefinition("mark50", SuitEquipMode.NANOTECH, EnumSet.allOf(SuitPiece.class), Phase1Suits.suit(Map.of(
			ActionSlot.SLOT_6, NanoSuit.SWITCH,
			ActionSlot.SLOT_7, NanoSuit.REPAIR,
			ActionSlot.SLOT_8, NanoSuit.BOOST)));

	/** Iron Man 3: "Starboost", made to leave the atmosphere. The only one but the nanites that is airtight. */
	public static final SuitDefinition MARK_39 = new SuitDefinition("mark39", SuitEquipMode.WALK_IN, EnumSet.allOf(SuitPiece.class), Phase1Suits.suit(Map.of(
			ActionSlot.SECONDARY, IronManAbilities.MISSILES,
			ActionSlot.SLOT_6, SuitWeapons.SIDE_THRUSTERS,
			ActionSlot.SLOT_7, SuitWeapons.HAND_LASERS)));

	/** For everybody else: airtight once complete, breathes from the bottles on its back. */
	public static final SuitDefinition SPACE_SUIT = new SuitDefinition("space_suit", SuitEquipMode.MANUAL, EnumSet.allOf(SuitPiece.class), Map.of());

	/** What Star-Lord wears: closes over the face, whatever the rest. In the hero equipment, or on the head. */
	public static final SuitDefinition SPACE_MASK = new SuitDefinition("space_mask", SuitEquipMode.MANUAL, EnumSet.of(SuitPiece.HELMET), Map.of());

	/** Dark glasses that show things, and through which one is heard. */
	public static final SuitDefinition SMART_GLASSES = new SuitDefinition("smart_glasses", SuitEquipMode.MANUAL, EnumSet.of(SuitPiece.HELMET), Map.of());

	/** Gold and horns. Whoever wears it, on the head or in the hero equipment, leaves a double behind: {@link com.mcumod.phases.story.item.Illusion}. */
	public static final SuitDefinition LOKI = new SuitDefinition("loki", SuitEquipMode.MANUAL, EnumSet.of(SuitPiece.HELMET), Map.of());

	/** The antlers of Hela. On the head or in the hero equipment; they wake her sword up ({@link com.mcumod.phases.hela.NecroswordItem}). */
	public static final SuitDefinition HELA = new SuitDefinition("hela", SuitEquipMode.MANUAL, EnumSet.of(SuitPiece.HELMET), Map.of());

	/** The armour of Thanos, cut for a man: no power, only plates. Given to those who beat him ({@link com.mcumod.phases.thanos.ThanosRewards}). */
	public static final SuitDefinition THANOS = new SuitDefinition("thanos", SuitEquipMode.MANUAL, EnumSet.allOf(SuitPiece.class), Map.of());

	/** Age of Ultron, the last one: the Mark 43 without its corners. Fights a crowd, or one enemy with both hands ({@link Mark45Weapons}). */
	public static final SuitDefinition MARK_45 = new SuitDefinition("mark45", SuitEquipMode.WALK_IN, EnumSet.allOf(SuitPiece.class), Phase1Suits.suit(Map.of(
			ActionSlot.SECONDARY, Mark45Weapons.DARTS,
			ActionSlot.SLOT_6, SuitWeapons.FLARES,
			ActionSlot.SLOT_7, Mark45Weapons.BEAM)));

	/** Infinity War: nanites for the kid from Queens, with four legs on the back ({@link com.mcumod.phases.phase3.ability.IronSpider}). No reactor: only its wearer has to be Spider-Man. */
	public static final SuitDefinition IRON_SPIDER = new SuitDefinition("iron_spider", SuitEquipMode.MANUAL, EnumSet.allOf(SuitPiece.class), Map.of());

	/** What Janet wore, and Hope after her: wings, and a stinger on each wrist ({@link com.mcumod.phases.phase3.ability.WaspAbilities}). */
	public static final SuitDefinition WASP = new SuitDefinition("wasp", SuitEquipMode.MANUAL, EnumSet.allOf(SuitPiece.class), Map.of());

	/** Endgame, the last one: nanites like the Mark 50, but it fights with energy ({@link Mark85Weapons}). */
	public static final SuitDefinition MARK_85 = new SuitDefinition("mark85", SuitEquipMode.NANOTECH, EnumSet.allOf(SuitPiece.class), Phase1Suits.suit(Map.of(
			ActionSlot.PRIMARY, Mark85Weapons.BOLTS,
			ActionSlot.SECONDARY, Mark85Weapons.BLADE,
			ActionSlot.SLOT_6, Mark85Weapons.SHIELD,
			ActionSlot.SLOT_7, NanoSuit.REPAIR,
			ActionSlot.SLOT_8, Mark85Weapons.COLLECTOR)));

	public static final List<SuitDefinition> ALL = List.of(BLACK_PANTHER, SPIDER_MAN, ANT_MAN, MARK_39, MARK_46, MARK_47, MARK_50, SPACE_SUIT, SPACE_MASK, SMART_GLASSES, LOKI, MARK_45, IRON_SPIDER, WASP, MARK_85, HELA, THANOS);

	private Phase3Suits() {
	}
}
