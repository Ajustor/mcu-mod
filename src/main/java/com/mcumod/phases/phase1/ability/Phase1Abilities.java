package com.mcumod.phases.phase1.ability;

import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityCaster;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityProvider;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.Serum;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillNode.Passive;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.stark.ward.Legion;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.world.entity.player.Player;

/**
 * Phase 1 abilities, their skill trees, and what each key does by default (when the player assigned nothing to it):
 * Hulk &gt; item in hand &gt; worn suit &gt; innate powers.
 */
public final class Phase1Abilities {

	/** Priority of Phase 1 suit providers. Later phases use higher numbers to override. */
	public static final int SUIT_PRIORITY = 100;
	private static final int INNATE_PRIORITY = 50;
	private static final int HELD_PRIORITY = 200;
	private static final int TRANSFORMED_PRIORITY = 1000;

	private Phase1Abilities() {
	}

	public static void register() {
		var registry = McuCore.ABILITIES;
		IronManAbilities.register(registry);
		SoldierAbilities.register(registry);
		ThorAbilities.register(registry);
		HulkAbilities.register(registry);
		registry.register(new TesseractBlink());

		provide(TRANSFORMED_PRIORITY, AbilitySource.INNATE, slot -> player -> !HulkAbilities.isHulk(player) ? null : switch (slot) {
			case PRIMARY -> HulkAbilities.CLAP;
			case SECONDARY -> HulkAbilities.SMASH;
			case UTILITY -> HulkAbilities.LEAP;
			case ULTIMATE -> HulkAbilities.TRANSFORM;
			case SLOT_5 -> learnt(player, HulkAbilities.ROCK);
			case SLOT_6 -> learnt(player, HulkAbilities.ROAR);
			case SLOT_7 -> learnt(player, HulkAbilities.RAMPAGE) != null ? HulkAbilities.RAMPAGE : learnt(player, HulkAbilities.GAMMA_WAVE);
			default -> null;
		});
		provide(HELD_PRIORITY, AbilitySource.ITEM, slot -> player -> !ThorAbilities.wields(player) ? null : switch (slot) {
			case PRIMARY -> ThorAbilities.STRIKE;
			case UTILITY -> ThorAbilities.FLIGHT;
			case ULTIMATE -> ThorAbilities.STORM;
			case SLOT_7 -> learnt(player, ThorTactics.STORM_CALL) != null ? ThorTactics.STORM_CALL : learnt(player, ThorTactics.WHIRL);
			default -> null;
		});
		provide(HELD_PRIORITY, AbilitySource.ITEM, slot -> player ->
				SoldierAbilities.handHolding(player, Phase1Items.VIBRANIUM_SHIELD) == null ? null : switch (slot) {
					case SECONDARY -> HeroPowers.has(player, Serum.ERSKINE) ? SoldierAbilities.SLAM : null;
					default -> null;
				});
		provide(SUIT_PRIORITY, AbilitySource.SUIT, slot -> player -> suitGrant(player, slot).orElse(null));
		// What a gunner has whatever the suit: crouching, with what that suit has on that place, or with the key that calls back a Mark 42 that is away.
		crouched(SUIT_PRIORITY + 1, AbilitySource.SUIT, slot -> player -> switch (slot) {
			case ULTIMATE -> gunner(player, Artillery.SALVO);
			case SLOT_8 -> isTaken(player, slot) ? gunner(player, Artillery.BARRAGE) : null;
			default -> null;
		});
		provide(INNATE_PRIORITY - 1, AbilitySource.SUIT, slot -> player -> slot == ActionSlot.SLOT_8 && !isTaken(player, slot) ? gunner(player, Artillery.BARRAGE) : null);
		// The same two places for whoever leads their suits: they need not wear one.
		crouched(SUIT_PRIORITY + 1, AbilitySource.INNATE, slot -> player -> switch (slot) {
			case ULTIMATE -> learnt(player, Legion.IRON_LEGION);
			case SLOT_8 -> isTaken(player, slot) ? learnt(player, Legion.REINFORCEMENTS) : null;
			default -> null;
		});
		provide(INNATE_PRIORITY - 1, AbilitySource.INNATE, slot -> player -> slot == ActionSlot.SLOT_8 && !isTaken(player, slot) ? learnt(player, Legion.REINFORCEMENTS) : null);
		provide(INNATE_PRIORITY, AbilitySource.INNATE, slot -> player -> switch (slot) {
			case SECONDARY -> HammerCall.canCall(player) ? ThorAbilities.CALL : null;
			case UTILITY -> HeroPowers.has(player, SoldierAbilities.PATH) ? SoldierAbilities.CHARGE : null;
			case SLOT_5 -> learnt(player, SoldierTactics.RALLY);
			case SLOT_6 -> learnt(player, SoldierTactics.HOLD) != null ? SoldierTactics.HOLD : learnt(player, SoldierTactics.RECALL);
			case ULTIMATE -> HeroPowers.has(player, HulkAbilities.PATH) ? HulkAbilities.TRANSFORM : null;
			default -> null;
		});
		// A weapon thrown, put away or taken in hand changes these from one moment to the next: nothing else goes there meanwhile.
		McuCore.INPUT_ROUTER.claim((caster, slot) -> caster.handle(Player.class).filter(player -> switch (slot) {
			case PRIMARY, UTILITY, ULTIMATE -> HeroPowers.has(player, ThorAbilities.PATH);
			case SECONDARY -> HeroPowers.has(player, ThorAbilities.PATH) || HeroPowers.has(player, Serum.ERSKINE);
			default -> false;
		}).isPresent());
		skillTrees();
	}

	private static void crouched(int priority, AbilitySource source, Function<ActionSlot, Function<Player, AbilityId>> rule) {
		McuCore.INPUT_ROUTER.registerCrouched(priority, (caster, slot) -> caster.handle(Player.class)
				.map(player -> rule.apply(slot).apply(player))
				.map(id -> new AbilityProvider.Grant(id, source, 1)));
	}

	private static void provide(int priority, AbilitySource source, Function<ActionSlot, Function<Player, AbilityId>> rule) {
		McuCore.INPUT_ROUTER.register(priority, (AbilityCaster caster, ActionSlot slot) -> caster.handle(Player.class)
				.map(player -> rule.apply(slot).apply(player))
				.map(id -> new AbilityProvider.Grant(id, source, 1)));
	}

	/** The worn suit, or a Mark 42 that is away, has something else on the key. */
	private static boolean isTaken(Player player, ActionSlot slot) {
		return suitGrant(player, slot).isPresent() || player.getAttachedOrElse(McuAttachments.REMOTE_SUIT, false);
	}

	/** Only puts on a key what the player has bought. */
	public static AbilityId learnt(Player player, AbilityId ability) {
		return HeroPowers.rank(player, ability.path()) > 0 ? ability : null;
	}

	/** Learnt, and the worn suit is able to. */
	private static AbilityId gunner(Player player, AbilityId ability) {
		if (learnt(player, ability) == null) return null;
		boolean able = IronManAbilities.suitOffers(player, IronManAbilities.UNIBEAM) || ability == Artillery.SALVO && Artillery.hasRepulsors(player);
		return able ? ability : null;
	}

	/** What the worn suit pieces put on this key. */
	private static Optional<AbilityId> suitGrant(Player player, ActionSlot slot) {
		for (SuitPiece piece : SuitPiece.values()) {
			Optional<AbilityId> grant = SuitParts.grant(player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)), slot);
			if (grant.isPresent()) return grant;
		}
		return Optional.empty();
	}

	static void skillTrees() {
		String iron = HeroPath.register(new HeroPath(IronManAbilities.PATH, 0xFFE4C078, 35)).id();
		add(SkillNode.ability(IronManAbilities.REPULSOR, iron, 0, 0, 0, 1));
		add(SkillNode.ability(IronManAbilities.FLAMETHROWER, iron, 0, 2, 0, 1));
		add(SkillNode.passive("repulsor_power", iron, 1, 0, 2, 3, Passive.DAMAGE, 0.15f, "repulsor_shot"));
		add(SkillNode.passive("suit_cooling", iron, 0, 1, 2, 3, Passive.HEAT, 0.15f));
		add(SkillNode.ability(IronManAbilities.ROCKET_JUMP, iron, 1, 2, 1, 2, "flamethrower"));
		add(SkillNode.ability(IronManAbilities.MISSILES, iron, 2, 0, 1, 3, "repulsor_power"));
		add(SkillNode.passive("arc_efficiency", iron, 1, 1, 4, 3, Passive.COST, 0.1f, "suit_cooling"));
		add(SkillNode.ability(IronManAbilities.UNIBEAM, iron, 3, 0, 2, 5, "micro_missiles"));
		add(SkillNode.passive("combat_systems", iron, 2, 1, 6, 3, Passive.COOLDOWN, 0.1f, "arc_efficiency"));
		SkillTree.branch(iron, Artillery.GUNNER, 3, Artillery.BARRAGE, SkillNode.passive(Artillery.COOLING, iron, 2, 3, 14, 3, Passive.SPECIAL, 1f, "barrage"), Artillery.PIERCING);
		SkillTree.summit(Artillery.SALVO, Artillery.PIERCING);
		SkillTree.branch(iron, Legion.PROTOCOL, 4, Legion.REINFORCEMENTS, SkillNode.passive(Legion.PLATING, iron, 2, 4, 14, 3, Passive.SPECIAL, 1f, "suit_reinforcements"), Legion.TWINS);
		SkillTree.summit(Legion.IRON_LEGION, Legion.TWINS);

		String soldier = HeroPath.register(new HeroPath(SoldierAbilities.PATH, 0xFF5B86C9)).id();
		// The body is that of any super-soldier; the shield belongs to the one Erskine made. What the other has instead is in SkullPath.
		add(SkillNode.ability(SoldierAbilities.SHIELD_THROW, soldier, 0, 0, 0, 1).of(Serum.ERSKINE));
		SkillTree.gesture(SoldierAbilities.SHIELD_THROW, null);
		add(SkillNode.ability(SoldierAbilities.CHARGE, soldier, 0, 1, 1, 1));
		add(SkillNode.passive(SoldierAbilities.RICOCHET, soldier, 1, 0, 2, 3, Passive.SPECIAL, 1f, "shield_throw_basic").of(Serum.ERSKINE));
		add(SkillNode.passive("soldier_endurance", soldier, 1, 1, 3, 3, Passive.COST, 0.1f, "soldier_charge"));
		add(SkillNode.ability(SoldierAbilities.SLAM, soldier, 2, 0, 2, 4, SoldierAbilities.RICOCHET).of(Serum.ERSKINE));
		add(SkillNode.passive("soldier_strength", soldier, 2, 1, 5, 3, Passive.DAMAGE, 0.15f, "soldier_endurance"));
		add(new SkillNode(SoldierTactics.PARRY, soldier, 0, 2, 2, 5, 1, List.of("soldier_charge"), null, Passive.SPECIAL, 1f).of(Serum.ERSKINE));
		add(SkillNode.ability(SoldierTactics.RALLY, soldier, 1, 2, 2, 6, "soldier_endurance").of(Serum.ERSKINE));
		SkillTree.branch(Serum.ERSKINE, soldier, SoldierTactics.RAMPART, 3, SoldierTactics.HOLD, SkillNode.passive(SoldierTactics.VIGOUR, soldier, 2, 3, 14, 3, Passive.SPECIAL, 1f, "hold_the_line"), SoldierTactics.COURAGE);
		SkillTree.branch(Serum.ERSKINE, soldier, SoldierTactics.SHIELD_MASTER, 4, SoldierTactics.RECALL, SkillNode.passive(SoldierTactics.BOUNCES, soldier, 2, 4, 14, 3, Passive.SPECIAL, 1f, "shield_recall"), SoldierTactics.VOLLEY);

		String thor = HeroPath.register(new HeroPath(ThorAbilities.PATH, 0xFFBFD8FF)).id();
		add(SkillNode.ability(ThorAbilities.THROW, thor, 0, 0, 0, 1));
		SkillTree.gesture(ThorAbilities.THROW, ThorAbilities.CALL);
		add(SkillNode.ability(ThorAbilities.STRIKE, thor, 0, 1, 0, 1));
		add(SkillNode.ability(ThorAbilities.FLIGHT, thor, 1, 0, 1, 2, "mjolnir_throw"));
		add(SkillNode.passive(ThorAbilities.CHAIN, thor, 1, 1, 2, 3, Passive.SPECIAL, 1f, "lightning_strike"));
		add(SkillNode.passive("asgardian_might", thor, 2, 0, 4, 2, Passive.SPECIAL, 1f, "hammer_flight"));
		add(SkillNode.ability(ThorAbilities.STORM, thor, 2, 1, 2, 5, ThorAbilities.CHAIN));
		add(SkillNode.passive("storm_lord", thor, 3, 1, 6, 3, Passive.DAMAGE, 0.15f, "thunderstorm"));
		SkillTree.branch(thor, ThorTactics.GOD, 2, ThorTactics.STORM_CALL, SkillNode.passive(ThorTactics.FURY, thor, 2, 2, 14, 3, Passive.SPECIAL, 1f, "storm_call"), ThorTactics.INSTANT);
		SkillTree.branch(thor, ThorTactics.WARRIOR, 3, ThorTactics.WHIRL, SkillNode.passive(ThorTactics.VIGOUR, thor, 2, 3, 14, 3, Passive.SPECIAL, 1f, "hammer_whirl"), ThorTactics.CUTTING);

		String hulk = HeroPath.register(new HeroPath(HulkAbilities.PATH, 0xFF7CC25A)).id();
		add(SkillNode.ability(HulkAbilities.TRANSFORM, hulk, 0, 0, 0, 1));
		add(SkillNode.ability(HulkAbilities.CLAP, hulk, 0, 1, 0, 1));
		add(SkillNode.ability(HulkAbilities.LEAP, hulk, 1, 0, 1, 1, "hulk_transform"));
		add(SkillNode.ability(HulkAbilities.SMASH, hulk, 1, 1, 2, 4, "thunderclap"));
		add(SkillNode.passive("rage_control", hulk, 2, 0, 3, 3, Passive.COST, 0.12f, "hulk_leap"));
		add(SkillNode.passive("hulk_might", hulk, 2, 1, 5, 3, Passive.DAMAGE, 0.15f, "ground_smash"));
		add(SkillNode.ability(HulkAbilities.ROAR, hulk, 0, 2, 2, 6, "thunderclap"));
		add(SkillNode.ability(HulkAbilities.ROCK, hulk, 1, 2, 2, 5, "ground_smash"));
		SkillTree.branch(hulk, HulkAbilities.RAVAGER, 3, HulkAbilities.RAMPAGE, SkillNode.passive(HulkAbilities.FURY, hulk, 2, 3, 14, 3, Passive.SPECIAL, 1f, "rampage"), HulkAbilities.AFTERSHOCK);
		SkillTree.branch(hulk, HulkAbilities.PROFESSOR, 4, HulkAbilities.GAMMA_WAVE, SkillNode.passive(HulkAbilities.CLEAR_MIND, hulk, 2, 4, 14, 3, Passive.COOLDOWN, 0.08f, "gamma_wave"), HulkAbilities.SELF_CONTROL);
	}

	private static void add(SkillNode node) {
		SkillTree.register(node);
	}
}
