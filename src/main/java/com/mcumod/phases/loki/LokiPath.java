package com.mcumod.phases.loki;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityProvider;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillNode.Passive;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.phase1.ability.Phase1Abilities;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.story.item.StoryItems;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The path of Loki: green magic and doubles. Two ways, the trick or the throne. Ids are frozen. */
public final class LokiPath {

	public static final String PATH = "loki";
	/** His emerald: colder than the Hulk, nothing of the amber of the mystic arts. Then the gold that edges it. */
	public static final int EMERALD = 0x12B76A, GOLD = 0xE8C15A;

	public static final AbilityId BOLT = AbilityId.mcu("green_bolt");
	public static final AbilityId DOUBLE = AbilityId.mcu("walking_double");
	public static final AbilityId VANISH = AbilityId.mcu("vanish");
	public static final AbilityId EXCHANGE = AbilityId.mcu("trade_places");
	public static final AbilityId BLADES = AbilityId.mcu("throne_blades");
	/** The skills read by name. The first two name the branches; the last of each crowns it. */
	public static final String TRICKSTER = "trickster", CONQUEROR = "conqueror";
	public static final String DAGGERS = "twin_daggers", LASTING = "lasting_lies", SECOND = "second_self",
			DAZZLE = "dazzling_doubles", FACE = "borrowed_face", FORGE = "sharpened_blades", BENT = "bent_will";

	/** With his dagger in the hand the main keys are his, whatever else one is; otherwise after every other power. */
	private static final int HELD_PRIORITY = 210, INNATE_PRIORITY = 34;

	private LokiPath() {
	}

	static void register() {
		McuCore.ABILITIES.register(new Bolt());
		McuCore.ABILITIES.register(new Double());
		McuCore.ABILITIES.register(new Hide());
		McuCore.ABILITIES.register(new Exchange());
		McuCore.ABILITIES.register(new Blades());
		HeroPowers.temper(PATH, player -> HeroPowers.rank(player, TRICKSTER) > 0 ? LokiPathRules.TRICKSTER : 1);
		McuCore.INPUT_ROUTER.register(HELD_PRIORITY, (caster, slot) -> caster.handle(Player.class).filter(player -> player.isHolding(StoryItems.LOKI_DAGGER))
				.map(player -> onKey(player, slot)).map(id -> new AbilityProvider.Grant(id, AbilitySource.RELIC, 1)));
		McuCore.INPUT_ROUTER.register(INNATE_PRIORITY, (caster, slot) -> caster.handle(Player.class)
				.map(player -> onKey(player, slot)).map(id -> new AbilityProvider.Grant(id, AbilitySource.INNATE, 1)));
		skillTree();
	}

	private static AbilityId onKey(Player player, ActionSlot slot) {
		if (!HeroPowers.has(player, PATH)) return null;
		return switch (slot) {
			case PRIMARY -> BOLT;
			case SECONDARY -> DOUBLE;
			case UTILITY -> Phase1Abilities.learnt(player, VANISH);
			case ULTIMATE -> Phase1Abilities.learnt(player, EXCHANGE) != null ? EXCHANGE : Phase1Abilities.learnt(player, BLADES);
			default -> null;
		};
	}

	/** Magic above, doubles in the middle, what is not seen below; then the two ways. */
	static void skillTree() {
		String loki = HeroPath.register(new HeroPath(PATH, 0xFF000000 | EMERALD)).id();
		SkillTree.register(SkillNode.ability(BOLT, loki, 0, 0, 0, 1));
		SkillTree.register(SkillNode.ability(DOUBLE, loki, 0, 1, 0, 1));
		SkillTree.register(new SkillNode(DAGGERS, loki, 1, 0, 0, 1, 1, List.of(BOLT.path()), null, Passive.SPECIAL, 1f));
		SkillTree.register(SkillNode.ability(VANISH, loki, 0, 2, 1, 2, DOUBLE.path()));
		SkillTree.register(SkillNode.passive("emerald_power", loki, 2, 0, 4, 3, Passive.DAMAGE, 0.15f, DAGGERS));
		SkillTree.register(SkillNode.passive(LASTING, loki, 1, 1, 3, 3, Passive.SPECIAL, 1f, DOUBLE.path()));
		SkillTree.register(new SkillNode(SECOND, loki, 2, 1, 2, 6, 1, List.of(LASTING), null, Passive.SPECIAL, 1f));
		SkillTree.register(SkillNode.passive("easy_tricks", loki, 1, 2, 3, 3, Passive.COST, 0.1f, VANISH.path()));
		SkillTree.branch(loki, TRICKSTER, 3, EXCHANGE, SkillNode.passive(DAZZLE, loki, 2, 3, 14, 3, Passive.SPECIAL, 1f, EXCHANGE.path()), FACE);
		SkillTree.branch(loki, CONQUEROR, 4, BLADES, SkillNode.passive(FORGE, loki, 2, 4, 14, 3, Passive.SPECIAL, 1f, BLADES.path()), BENT);
	}

	private static AbilityCost mana(float amount, int cooldown) {
		return new AbilityCost(ResourceType.MYSTIC_MANA, amount, 0f, cooldown);
	}

	private abstract static class Trick extends PlayerAbility {
		private final AbilityId id;

		Trick(AbilityId id, AbilityCost cost) {
			super(id, PATH, cost);
			this.id = id;
		}

		/** Also read by the client: only what it knows too. */
		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.has(player, PATH) && HeroPowers.rank(player, id.path()) > 0 && !HeroPowers.profile(player).transformed();
		}
	}

	/** Straight ahead, and gone in a blink. Worse for whoever has eyes for a double. */
	private static final class Bolt extends Trick {
		Bolt() {
			super(BOLT, mana(11f, 8));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Vanish.end(player);
			Vec3 end = Combat.lookEnd(player, LokiPathRules.BOLT_RANGE);
			LivingEntity hit = Combat.alongBeam(player, end, 0.45).stream().findFirst().orElse(null);
			if (hit != null) end = hit.getBoundingBox().getCenter();
			LokiFx.show(level, LokiFx.Kind.BOLT, player, player.getEyePosition(), end, 1, 0);
			level.playSound(null, player.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 0.5f, 1.9f);
			if (hit == null) return true;
			float damage = LokiPathRules.bolt(HeroPowers.damage(player, PATH, LokiPathRules.BOLT), isFooled(player, hit), HeroPowers.rank(player, CONQUEROR) > 0, hit instanceof Player);
			Combat.burn(hit, level, player.damageSources().indirectMagic(player, player), damage);
			Combat.knock(hit, player.getLookAngle(), 0.3, 0.08);
			BentWill.struck(player, hit);
			return true;
		}

		private static boolean isFooled(ServerPlayer player, LivingEntity victim) {
			for (WalkingDouble one : WalkingDouble.of(player)) {
				if (victim instanceof Mob mob && mob.getTarget() == one) return true;
				Vec3 way = one.getEyePosition().subtract(victim.getEyePosition());
				if (way.length() < LokiPathRules.LURES && LokiPathRules.looksAt(way.normalize().dot(victim.getViewVector(1f))) && victim.hasLineOfSight(one)) return true;
			}
			return false;
		}
	}

	private static final class Double extends Trick {
		Double() {
			super(DOUBLE, mana(45f, 120));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			int lasts = LokiPathRules.lasts(LokiPathRules.DOUBLE_LASTS, HeroPowers.rank(player, LASTING), HeroPowers.rank(player, CONQUEROR) > 0);
			if (WalkingDouble.send(level, player, lasts, LokiPathRules.doubles(HeroPowers.rank(player, SECOND) > 0)) == null) return false;
			level.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.8f, 1.1f);
			return true;
		}
	}

	/** Gone from sight; or, crouching, somebody else: whoever one looks at. */
	private static final class Hide extends Trick {
		Hide() {
			super(VANISH, mana(50f, 300));
		}

		@Override
		protected boolean canUse(Player player) {
			return super.canUse(player) && !AgentAbilities.isHidden(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			int rank = HeroPowers.rank(player, LASTING);
			Mob from = player.isShiftKeyDown() && HeroPowers.rank(player, FACE) > 0 ? BorrowedFace.aimed(player) : null;
			if (from != null) BorrowedFace.take(player, level, from, LokiPathRules.lasts(LokiPathRules.BORROWED, rank, false));
			else Vanish.begin(player, level, LokiPathRules.lasts(LokiPathRules.VANISHED, rank, false));
			return true;
		}
	}

	private static final class Exchange extends Trick {
		Exchange() {
			super(EXCHANGE, mana(40f, 160));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			return Trickery.exchange(player, level);
		}
	}

	private static final class Blades extends Trick {
		Blades() {
			super(BLADES, mana(110f, 360));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Vanish.end(player);
			ThroneBlades.call(player, level);
			return true;
		}
	}
}
