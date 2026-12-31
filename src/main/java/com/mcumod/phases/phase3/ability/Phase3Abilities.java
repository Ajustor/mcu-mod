package com.mcumod.phases.phase3.ability;

import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase3.bifrost.Bifrost;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityProvider;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillNode.Passive;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.phase1.ability.Phase1Abilities;
import com.mcumod.phases.phase3.item.Phase3Suits;
import java.util.function.BiFunction;
import java.util.stream.Stream;
import net.minecraft.world.entity.player.Player;

/** Phase 3 abilities, default keys and skill trees. */
public final class Phase3Abilities {

	/** Below the powers of the earlier heroes, for players who are several at once. */
	private static final int INNATE_PRIORITY = 30, SPIDER_PRIORITY = 29;

	private Phase3Abilities() {
	}

	public static void register() {
		PantherAbilities.register(McuCore.ABILITIES);
		provide(Phase1Abilities.SUIT_PRIORITY, AbilitySource.SUIT, (player, slot) -> PantherAbilities.suited(player) ? panther(player, slot) : null);
		provide(INNATE_PRIORITY, AbilitySource.INNATE, (player, slot) -> HeroPowers.has(player, PantherAbilities.PATH)
				&& slot != ActionSlot.PRIMARY && slot != ActionSlot.SECONDARY ? panther(player, slot) : null);
		SpiderAbilities.register(McuCore.ABILITIES);
		provide(Phase1Abilities.SUIT_PRIORITY, AbilitySource.SUIT, (player, slot) -> HeroPowers.has(player, SpiderAbilities.PATH) && SpiderAbilities.suited(player) ? spiderSuit(player, slot) : null);
		provide(SPIDER_PRIORITY, AbilitySource.INNATE, (player, slot) -> SpiderAbilities.armed(player)
				|| HeroPowers.has(player, SpiderAbilities.PATH) && slot == ActionSlot.ULTIMATE ? spider(player, slot) : null);
		AntAbilities.register(McuCore.ABILITIES);
		Phase3SuitWeapons.register(McuCore.ABILITIES);
		Mark45Weapons.register(McuCore.ABILITIES);
		com.mcumod.phases.warmachine.WarMachine.register(McuCore.ABILITIES);
		NanoSuit.register(McuCore.ABILITIES);
		Mark85Weapons.register(McuCore.ABILITIES);
		NanoGauntlet.register(McuCore.ABILITIES);
		// Crouching, with the shield of the same forearm; the hand once made, with the stone in use, which has that key then: the same one makes and unmakes it.
		McuCore.INPUT_ROUTER.registerCrouched(HELD_PRIORITY, (caster, slot) -> caster.handle(Player.class)
				.filter(player -> !NanoGauntlet.chest(player).isEmpty() && slot == (NanoGauntlet.worn(player).isEmpty() ? ActionSlot.SLOT_6 : ActionSlot.UTILITY))
				.map(player -> new AbilityProvider.Grant(NanoGauntlet.ID, AbilitySource.SUIT, 1)));
		provide(Phase1Abilities.SUIT_PRIORITY + 1, AbilitySource.SUIT, (player, slot) -> slot == ActionSlot.SECONDARY && NanoSuit.armed(player) ? NanoSuit.Weapon.of(player).id
				: slot == ActionSlot.SLOT_7 && !NanoSuit.worn(player).isEmpty() ? NanoSuit.REPAIR : null);
		provide(Phase1Abilities.SUIT_PRIORITY, AbilitySource.SUIT, (player, slot) -> AntAbilities.able(player) ? AntAbilities.suited(player) ? ant(player, slot) : wasp(player, slot) : null);
		McuCore.INPUT_ROUTER.takeTurns(Stream.of(SpiderGadgets.Gadget.values()).map(gadget -> gadget.id).toList());
		McuCore.INPUT_ROUTER.takeTurns(Stream.of(NanoSuit.Weapon.values()).map(weapon -> weapon.id).toList());
		Bifrost.register();
		// Above the sling ring: whoever holds the axe up wants the bridge. Not learnt yet, one calls Heimdall like any bearer of the powers of Thor.
		provide(HELD_PRIORITY, AbilitySource.ITEM, (player, slot) -> slot == ActionSlot.SLOT_6 && Bifrost.able(player) ? Bifrost.ID : null);
		provide(INNATE_PRIORITY, AbilitySource.INNATE, (player, slot) -> slot == ActionSlot.SLOT_6 && Bifrost.calls(player) ? Bifrost.CALL : null);
		skillTrees();
	}

	private static final int HELD_PRIORITY = 220;

	private static AbilityId panther(Player player, ActionSlot slot) {
		return switch (slot) {
			case PRIMARY -> PantherAbilities.CLAWS;
			case SECONDARY -> PantherAbilities.BURST;
			case UTILITY -> PantherAbilities.POUNCE;
			case ULTIMATE -> PantherAbilities.SIGHT;
			case SLOT_5 -> Phase1Abilities.learnt(player, PantherTactics.ROYAL_GUARD);
			case SLOT_6 -> Phase1Abilities.learnt(player, PantherTactics.HUNT);
			default -> null;
		};
	}

	private static AbilityId spider(Player player, ActionSlot slot) {
		return switch (slot) {
			case PRIMARY -> SpiderAbilities.SHOT;
			case SECONDARY -> SpiderAbilities.PULL;
			case UTILITY -> SpiderAbilities.SWING;
			case ULTIMATE -> SpiderAbilities.SENSE;
			case SLOT_5 -> Phase1Abilities.learnt(player, SpiderTactics.TRAP);
			default -> null;
		};
	}

	/** The suits also carry gadgets, one to use and the other to choose which: the first is of use without the second. The legs are those of the Iron Spider alone. */
	private static AbilityId spiderSuit(Player player, ActionSlot slot) {
		return switch (slot) {
			case SLOT_6 -> SpiderGadgets.Gadget.of(player).id;
			case SLOT_7 -> SpiderGadgets.SWITCH;
			case SLOT_8 -> SpiderAbilities.wears(player, Phase3Suits.IRON_SPIDER) ? IronSpider.LEGS : null;
			default -> spider(player, slot);
		};
	}

	private static AbilityId wasp(Player player, ActionSlot slot) {
		return switch (slot) {
			case PRIMARY -> AntAbilities.SHRINK;
			case SECONDARY -> AntAbilities.DISC;
			case UTILITY -> WaspAbilities.STING;
			case ULTIMATE -> WaspAbilities.DIVE;
			default -> pym(player, slot);
		};
	}

	/** What both suits do. */
	private static AbilityId pym(Player player, ActionSlot slot) {
		return switch (slot) {
			case SLOT_5 -> Phase1Abilities.learnt(player, AntTactics.PROJECTION);
			case SLOT_6 -> Phase1Abilities.learnt(player, AntTactics.PASS);
			default -> null;
		};
	}

	private static AbilityId ant(Player player, ActionSlot slot) {
		return switch (slot) {
			case PRIMARY -> AntAbilities.SHRINK;
			case SECONDARY -> AntAbilities.DISC;
			case UTILITY -> AntAbilities.GIANT;
			case ULTIMATE -> AntAbilities.ANTS;
			default -> pym(player, slot);
		};
	}

	private static void provide(int priority, AbilitySource source, BiFunction<Player, ActionSlot, AbilityId> rule) {
		McuCore.INPUT_ROUTER.register(priority, (caster, slot) -> caster.handle(Player.class)
				.map(player -> rule.apply(player, slot)).map(id -> new AbilityProvider.Grant(id, source, 1)));
	}

	private static void skillTrees() {
		SkillTree.register(SkillNode.ability(Bifrost.ID, ThorAbilities.PATH, 3, 0, 2, 5, "asgardian_might"));
		String panther = HeroPath.register(new HeroPath(PantherAbilities.PATH, 0xFFA98BFF)).id();
		SkillTree.register(SkillNode.ability(PantherAbilities.CLAWS, panther, 0, 0, 0, 1));
		SkillTree.register(SkillNode.ability(PantherAbilities.BURST, panther, 0, 1, 0, 1));
		SkillTree.register(SkillNode.ability(PantherAbilities.POUNCE, panther, 1, 0, 1, 1, "panther_claws"));
		SkillTree.register(SkillNode.passive(PantherAbilities.WEAVE, panther, 1, 1, 2, 3, Passive.SPECIAL, 1f, "kinetic_burst"));
		SkillTree.register(SkillNode.ability(PantherAbilities.SIGHT, panther, 2, 0, 1, 3, "panther_pounce"));
		SkillTree.register(SkillNode.passive("panther_strength", panther, 2, 1, 4, 3, Passive.DAMAGE, 0.15f, PantherAbilities.WEAVE));
		SkillTree.register(SkillNode.passive("panther_grace", panther, 3, 0, 4, 3, Passive.COST, 0.12f, "panther_sight"));
		SkillTree.branch(panther, PantherTactics.KING, 2, PantherTactics.ROYAL_GUARD, SkillNode.passive(PantherTactics.KEEPING, panther, 2, 2, 14, 3, Passive.SPECIAL, 1f, "royal_guard"), PantherTactics.SHELTER);
		SkillTree.branch(panther, PantherTactics.HUNTER, 3, PantherTactics.HUNT, SkillNode.passive(PantherTactics.DEEP, panther, 2, 3, 14, 3, Passive.SPECIAL, 1f, "panther_hunt"), PantherTactics.SECOND);

		String spider = HeroPath.register(new HeroPath(SpiderAbilities.PATH, 0xFFE8384A)).id();
		SkillTree.register(SkillNode.ability(SpiderAbilities.SHOT, spider, 0, 0, 0, 1));
		SkillTree.register(SkillNode.ability(SpiderAbilities.SWING, spider, 0, 1, 0, 1));
		SkillTree.register(SkillNode.ability(SpiderAbilities.PULL, spider, 1, 0, 1, 1, "web_shot"));
		SkillTree.register(SkillNode.passive(SpiderAbilities.FLUID, spider, 1, 1, 2, 3, Passive.SPECIAL, 1f, "web_swing"));
		SkillTree.register(SkillNode.ability(SpiderAbilities.SENSE, spider, 2, 0, 1, 3, "web_pull"));
		SkillTree.register(SkillNode.passive("spider_strength", spider, 2, 1, 4, 3, Passive.DAMAGE, 0.15f, SpiderAbilities.FLUID));
		SkillTree.register(SkillNode.passive("spider_agility", spider, 3, 0, 4, 3, Passive.COST, 0.12f, "spider_sense"));
		SkillTree.branch(spider, SpiderTactics.ACROBAT, 2, SpiderTactics.KICK, SkillNode.passive(SpiderTactics.NIMBLE, spider, 2, 2, 14, 3, Passive.SPECIAL, 1f, "swing_kick"), SpiderTactics.KEEN);
		SkillTree.gesture(SpiderTactics.KICK, null);
		SkillTree.branch(spider, SpiderTactics.WEAVER, 3, SpiderTactics.TRAP, SkillNode.passive(SpiderTactics.MORE, spider, 2, 3, 14, 3, Passive.SPECIAL, 1f, "web_trap"), SpiderTactics.TANGLED);

		String ant = HeroPath.register(new HeroPath(AntAbilities.PATH, 0xFFE0502E)).id();
		SkillTree.register(SkillNode.ability(AntAbilities.SHRINK, ant, 0, 0, 0, 1));
		SkillTree.register(SkillNode.ability(AntAbilities.DISC, ant, 0, 1, 0, 1));
		SkillTree.register(SkillNode.ability(AntAbilities.GIANT, ant, 1, 0, 1, 2, "shrink"));
		SkillTree.register(SkillNode.ability(AntAbilities.ANTS, ant, 1, 1, 1, 1, "pym_disc"));
		SkillTree.register(SkillNode.passive(AntAbilities.ENDURANCE, ant, 2, 0, 2, 3, Passive.SPECIAL, 1f, "giant"));
		SkillTree.register(SkillNode.passive(AntAbilities.COLONY, ant, 2, 1, 2, 2, Passive.SPECIAL, 1f, "ant_swarm"));
		SkillTree.register(SkillNode.passive("ant_strength", ant, 3, 0, 4, 3, Passive.DAMAGE, 0.15f, AntAbilities.ENDURANCE));
		SkillTree.register(SkillNode.passive("pym_regulator", ant, 3, 1, 4, 3, Passive.COST, 0.12f, AntAbilities.COLONY));
		SkillTree.branch(ant, AntTactics.COLOSSUS, 2, AntTactics.PROJECTION, SkillNode.passive(AntTactics.HEAVY, ant, 2, 2, 14, 3, Passive.SPECIAL, 1f, "pym_projection"), AntTactics.SUDDEN);
		SkillTree.branch(ant, AntTactics.TINY, 3, AntTactics.PASS, SkillNode.passive(AntTactics.QUICK, ant, 2, 3, 14, 3, Passive.SPECIAL, 1f, "pass_through"), AntTactics.FREE);
	}
}
