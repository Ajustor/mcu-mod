package com.mcumod.phases.phase2.ability;

import com.mcumod.phases.phase2.synth.Infinite;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase2.synth.NeuralLink;
import com.mcumod.core.attachment.GearContents;
import com.mcumod.phases.phase1.ability.Phase1Abilities;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityCombo;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityProvider;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillNode.Passive;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase1.ability.TesseractBlink;
import com.mcumod.phases.phase2.astral.Astral;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.GauntletAbilities;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.synth.SynthAbilities;
import com.mcumod.phases.phase2.synth.SynthPaths;
import com.mcumod.phases.phase2.synth.VisionStone;
import com.mcumod.phases.stark.ward.Lent;
import java.util.List;
import java.util.function.BiFunction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

/** Phase 2 abilities, default keys, combos and skill trees. */
public final class Phase2Abilities {

	private static final int HELD_PRIORITY = 210;
	private static final int INNATE_PRIORITY = 40;
	/** The powers of a synthetic body: over what is held or worn, under the stones and what is in the hand of a sorcerer. */
	private static final int SYNTHETIC_PRIORITY = 205;
	private static final int COMBO_WINDOW = 60;

	private Phase2Abilities() {
	}

	public static void register() {
		var registry = McuCore.ABILITIES;
		MysticAbilities.register(registry);
		AgentAbilities.register(registry);
		StoneAbilities.register(registry);
		registry.register(new SpacePortal());
		registry.register(new SpacePortal.Places());
		GauntletAbilities.register(registry);
		SynthAbilities.register(registry);
		registry.register(new Astral.Form());
		registry.register(new SuitCall());
		Hulkbuster.register(registry);
		Phase2SuitWeapons.register(registry);

		// The mandala is held for a while before the bolt: its window is longer.
		McuCore.COMBOS.register(new AbilityCombo(List.of(MysticAbilities.MANDALA, MysticAbilities.BOLT), 100, MysticAbilities.NOVA));
		McuCore.COMBOS.register(new AbilityCombo(List.of(MysticAbilities.WHIP, MysticAbilities.WHIP, MysticAbilities.BOLT),
				COMBO_WINDOW, MysticAbilities.BANDS));
		McuCore.COMBOS.register(new AbilityCombo(List.of(MysticAbilities.PORTAL, MysticAbilities.BOLT), 100, MysticTactics.BEHIND));

		provide(HELD_PRIORITY, AbilitySource.RELIC, (player, slot) -> {
			AbilityId worn = GauntletAbilities.of(player, slot);
			if (worn != null) return worn;
			if (slot == ActionSlot.PRIMARY && holds(player, Phase2Items.LOKI_SCEPTER)) return StoneAbilities.SCEPTER_BOLT;
			if (slot == ActionSlot.SECONDARY) {
				if (InfinityStone.POWER.inHand(player)) return StoneAbilities.POWER_BLAST;
				if (InfinityStone.REALITY.inHand(player)) return StoneAbilities.REALITY_WARP;
				if (InfinityStone.MIND.inHand(player)) return StoneAbilities.MIND_SWAY;
				if (InfinityStone.TIME.inHand(player)) return StoneAbilities.TIME_FREEZE;
				if (InfinityStone.SPACE.inHand(player)) return SpacePortal.ID;
				if (InfinityStone.SOUL.inHand(player)) return StoneAbilities.SOUL_SIGHT;
			}
			if (slot == ActionSlot.UTILITY && InfinityStone.SPACE.inHand(player)) return TesseractBlink.ID;
			if (slot == ActionSlot.SLOT_6 && InfinityStone.SPACE.inHand(player)) return SpacePortal.PLACES;
			if (slot == ActionSlot.ULTIMATE && holds(player, Phase2Items.EYE_OF_AGAMOTTO)) return MysticAbilities.TIME_STOP;
			return null;
		});
		// Whatever else they hold: whoever a suit closed on can always leave it.
		provide(HELD_PRIORITY + 20, AbilitySource.SUIT, (player, slot) -> slot == ActionSlot.SLOT_5 && Lent.wears(player) ? SuitCall.ID : null);
		provide(SYNTHETIC_PRIORITY, AbilitySource.INNATE, SynthAbilities::of);
		for (int i = 0; i < 3; i++) {
			int at = i;
			provide(SYNTHETIC_PRIORITY - 1 - i, AbilitySource.INNATE, (player, slot) -> slot == ActionSlot.SLOT_8 && at < SynthPaths.besides(player).size() ? SynthPaths.besides(player).get(at) : null);
		}
		// Before what a stone in his hand does there: it is that one he wants to take in.
		crouched(HELD_PRIORITY + 1, AbilitySource.INNATE, (player, slot) -> slot == ActionSlot.UTILITY && VisionStone.turns(player) ? VisionStone.SOCKET : null);
		crouched(SYNTHETIC_PRIORITY + 1, AbilitySource.INNATE, (player, slot) -> slot == ActionSlot.SLOT_6 && (NeuralLink.isWorn(player) || SyntheticBody.is(player)) && !Hulkbuster.wearsAll(player, Phase2Suits.HULKBUSTER) && player.getAttachedOrElse(McuAttachments.UNDER_SUIT, GearContents.EMPTY).equals(GearContents.EMPTY) ? NeuralLink.TRANSFER : null);
		crouched(SYNTHETIC_PRIORITY + 1, AbilitySource.INNATE, SynthPaths::crouched);
		crouched(HELD_PRIORITY + 1, AbilitySource.INNATE, Infinite::crouched);
		// Both come from Veronica, on one key: a module for its wearer, crouching a cage for the others.
		crouched(Phase1Abilities.SUIT_PRIORITY + 1, AbilitySource.SUIT, (player, slot) -> slot == ActionSlot.SLOT_6
				&& Hulkbuster.wearsAll(player, Phase2Suits.HULKBUSTER) ? Hulkbuster.CAGE : null);
		// The sling ring in hand turns the main keys into spells, whatever else the player is.
		provide(HELD_PRIORITY, AbilitySource.RELIC, (player, slot) -> holds(player, Phase2Items.SLING_RING) ? spell(player, slot) : null);
		provide(HELD_PRIORITY, AbilitySource.ITEM, (player, slot) -> {
			if (slot == ActionSlot.PRIMARY && holds(player, Phase2Items.WIDOW_BITE)) return AgentAbilities.BITE;
			if (slot == ActionSlot.PRIMARY && holds(player, Phase2Items.ICER)) return Phase1Abilities.learnt(player, AgentTactics.ICER);
			if (slot == ActionSlot.UTILITY && holds(player, Phase2Items.GRAPPLE_GUN)) return AgentAbilities.GRAPPLE;
			return null;
		});
		provide(INNATE_PRIORITY, AbilitySource.INNATE, (player, slot) -> slot == ActionSlot.SLOT_5
				&& HeroPowers.has(player, IronManAbilities.PATH) ? SuitCall.ID : null);
		// Below whatever suit is worn meanwhile: what it has there comes first.
		provide(INNATE_PRIORITY, AbilitySource.INNATE, (player, slot) -> slot == ActionSlot.SLOT_8
				&& player.getAttachedOrElse(McuAttachments.REMOTE_SUIT, false) ? Phase2SuitWeapons.REMOTE : null);
		provide(INNATE_PRIORITY - 1, AbilitySource.INNATE, Phase2Abilities::spell);
		provide(INNATE_PRIORITY - 2, AbilitySource.INNATE, (player, slot) -> {
			if (!HeroPowers.has(player, AgentAbilities.PATH)) return null;
			return switch (slot) {
				case SLOT_5 -> MysticAbilities.carries(player, Phase2Items.ICER) && !holds(player, Phase2Items.ICER) ? Phase1Abilities.learnt(player, AgentTactics.ICER) : null;
				case SLOT_6 -> AgentAbilities.STEALTH; // first: what every agent has must not move when another skill is learnt
				case SLOT_7 -> Phase1Abilities.learnt(player, AgentTactics.SMOKE);
				case SLOT_8 -> Phase1Abilities.learnt(player, AgentTactics.EXECUTION) != null ? AgentTactics.EXECUTION : Phase1Abilities.learnt(player, AgentTactics.TURRET);
				default -> null;
			};
		});
		// Tools go from the hand to the bag and back: the keys they answer to wait for them.
		McuCore.INPUT_ROUTER.claim((caster, slot) -> caster.handle(Player.class).filter(player -> HeroPowers.has(player, AgentAbilities.PATH) && switch (slot) {
			case PRIMARY -> MysticAbilities.carries(player, Phase2Items.WIDOW_BITE) || hasIcer(player);
			case UTILITY -> MysticAbilities.carries(player, Phase2Items.GRAPPLE_GUN);
			case SLOT_5 -> hasIcer(player);
			default -> false;
		}).isPresent());
		provide(INNATE_PRIORITY - 3, AbilitySource.INNATE, (player, slot) -> slot == ActionSlot.SLOT_7
				&& HeroPowers.has(player, MysticAbilities.PATH) ? Astral.ID : null);
		// Worn gear, on the places nothing else uses: the skill screen puts it wherever one likes.
		provide(INNATE_PRIORITY - 3, AbilitySource.RELIC, (player, slot) -> switch (slot) {
			case PRIMARY -> HeroPowers.has(player, AgentAbilities.PATH) && Gear.wears(player, Phase2Items.WIDOW_BITE) ? AgentAbilities.BITE : null;
			case UTILITY -> HeroPowers.has(player, AgentAbilities.PATH) && Gear.wears(player, Phase2Items.GRAPPLE_GUN) ? AgentAbilities.GRAPPLE : null;
			case SLOT_8 -> HeroPowers.has(player, MysticAbilities.PATH) && Gear.wears(player, Phase2Items.EYE_OF_AGAMOTTO) ? MysticAbilities.TIME_STOP : null;
			default -> null;
		});
		// The same key as the Eye: crouching when it is worn, or when another power has that place.
		crouched(Phase1Abilities.SUIT_PRIORITY + 1, AbilitySource.INNATE, (player, slot) -> slot == ActionSlot.SLOT_8 ? chosenWay(player) : null);
		provide(INNATE_PRIORITY - 4, AbilitySource.INNATE, (player, slot) -> slot == ActionSlot.SLOT_8 ? chosenWay(player) : null);
		skillTrees();
	}

	private static boolean hasIcer(Player player) {
		return Phase1Abilities.learnt(player, AgentTactics.ICER) != null && MysticAbilities.carries(player, Phase2Items.ICER);
	}

	private static AbilityId chosenWay(Player player) {
		return Phase1Abilities.learnt(player, MysticTactics.IMAGES) != null ? MysticTactics.IMAGES : Phase1Abilities.learnt(player, MysticTactics.RETURN);
	}

	private static AbilityId spell(Player player, ActionSlot slot) {
		if (!HeroPowers.has(player, MysticAbilities.PATH)) return null;
		return switch (slot) {
			case PRIMARY -> MysticAbilities.BOLT;
			case SECONDARY -> MysticAbilities.MANDALA;
			case UTILITY -> MysticAbilities.PORTAL;
			case ULTIMATE -> MysticAbilities.MIRROR;
			case SLOT_5 -> MysticAbilities.WHIP;
			case SLOT_6 -> MysticAbilities.MARK;
			default -> null;
		};
	}

	private static boolean holds(Player player, Item... items) {
		for (Item item : items) if (SoldierAbilities.handHolding(player, item) != null) return true;
		return false;
	}

	private static void crouched(int priority, AbilitySource source, BiFunction<Player, ActionSlot, AbilityId> rule) {
		McuCore.INPUT_ROUTER.registerCrouched(priority, (caster, slot) -> caster.handle(Player.class)
				.map(player -> rule.apply(player, slot)).map(id -> new AbilityProvider.Grant(id, source, 1)));
	}

	private static void provide(int priority, AbilitySource source, BiFunction<Player, ActionSlot, AbilityId> rule) {
		McuCore.INPUT_ROUTER.register(priority, (caster, slot) -> caster.handle(Player.class)
				.map(player -> rule.apply(player, slot)).map(id -> new AbilityProvider.Grant(id, source, 1)));
	}

	private static void skillTrees() {
		SkillTree.register(SkillNode.ability(SuitCall.ID, IronManAbilities.PATH, 2, 2, 0, 1));
		SkillTree.register(SkillNode.ability(Hulkbuster.JACKHAMMER, IronManAbilities.PATH, 3, 2, 2, 5, "suit_call"));

		String mystic = HeroPath.register(new HeroPath(MysticAbilities.PATH, 0xFFFF9A3D)).id();
		// One branch a line: combat, defence, travel, then the mind.
		SkillTree.register(SkillNode.ability(MysticAbilities.BOLT, mystic, 0, 0, 0, 1));
		SkillTree.register(SkillNode.ability(MysticAbilities.MANDALA, mystic, 0, 1, 0, 1));
		SkillTree.register(SkillNode.ability(MysticAbilities.PORTAL, mystic, 0, 2, 0, 1));
		SkillTree.register(SkillNode.ability(MysticAbilities.WHIP, mystic, 1, 0, 1, 2, "eldritch_bolt"));
		SkillTree.register(SkillNode.passive("inner_focus", mystic, 1, 1, 2, 3, Passive.COST, 0.1f, "mandala_shield"));
		SkillTree.register(SkillNode.ability(MysticAbilities.MARK, mystic, 1, 2, 1, 2, "sling_portal"));
		SkillTree.register(SkillNode.passive(MysticAbilities.COMBOS, mystic, 2, 0, 3, 2, Passive.SPECIAL, 1f, "eldritch_whip"));
		SkillTree.register(SkillNode.passive("quick_gestures", mystic, 2, 1, 5, 3, Passive.COOLDOWN, 0.1f, "inner_focus"));
		SkillTree.register(SkillNode.ability(MysticAbilities.MIRROR, mystic, 2, 2, 2, 4, "sling_mark"));
		SkillTree.register(SkillNode.ability(Astral.ID, mystic, 3, 3, 1, Astral.LEVEL, "mirror_dimension"));
		SkillTree.register(new SkillNode(PortalPlaces.COORDINATES, mystic, 3, 2, 2, 6, 1, java.util.List.of("mirror_dimension"), null, Passive.SPECIAL, 1f));
		SkillTree.register(SkillNode.passive("eldritch_mastery", mystic, 3, 0, 6, 3, Passive.DAMAGE, 0.15f, MysticAbilities.COMBOS));
		SkillTree.branch(mystic, MysticTactics.MASTER, 4, MysticTactics.IMAGES, SkillNode.passive(MysticTactics.GESTURES, mystic, 2, 4, 14, 3, Passive.SPECIAL, 1f, "mirror_images"), MysticTactics.BEHIND.path());
		SkillTree.branch(mystic, MysticTactics.GUARDIAN, 5, MysticTactics.RETURN, SkillNode.passive(MysticTactics.STEADY, mystic, 2, 5, 14, 3, Passive.SPECIAL, 1f, "return_portal"), MysticTactics.PRISON);

		String agent = HeroPath.register(new HeroPath(AgentAbilities.PATH, 0xFF9AA7B5)).id();
		SkillTree.register(SkillNode.ability(AgentAbilities.BITE, agent, 0, 0, 0, 1));
		SkillTree.register(SkillNode.ability(AgentAbilities.GRAPPLE, agent, 0, 1, 0, 1));
		SkillTree.register(SkillNode.ability(AgentAbilities.STEALTH, agent, 1, 0, 1, 1, "widow_bite"));
		SkillTree.register(SkillNode.passive("field_training", agent, 1, 1, 2, 3, Passive.COST, 0.12f, "grapple"));
		SkillTree.register(SkillNode.passive(AgentAbilities.AMBUSH, agent, 2, 0, 3, 3, Passive.SPECIAL, 1f, "stealth"));
		SkillTree.register(SkillNode.passive("combat_training", agent, 2, 1, 4, 3, Passive.DAMAGE, 0.15f, "field_training"));
		SkillTree.register(SkillNode.ability(AgentTactics.SMOKE, agent, 0, 2, 2, 4, "grapple"));
		SkillTree.register(SkillNode.ability(AgentTactics.ICER, agent, 1, 2, 2, 5, "field_training"));
		SkillTree.branch(agent, AgentTactics.BLACK_WIDOW, 3, AgentTactics.EXECUTION, SkillNode.passive(AgentTactics.CHAIN, agent, 2, 3, 14, 3, Passive.SPECIAL, 1f, "execution"), AgentTactics.SHADOW);
		SkillTree.branch(agent, AgentTactics.TACTICIAN, 4, AgentTactics.TURRET, SkillNode.passive(AgentTactics.LONG_MARK, agent, 2, 4, 14, 3, Passive.SPECIAL, 1f, "turret"), AgentTactics.SUPPORT);
	}
}
