package com.mcumod.phases.winter;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityProvider;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.Serum;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillNode.Passive;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.phase1.ability.Phase1Abilities;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * A super-soldier of the winter serum: the body of the path of {@link SoldierAbilities}, and an arm of metal where the first has a shield. Two ways, to be a
 * ghost or a fist. Ids are frozen.
 */
public final class WinterPath {

	static final String PATH = Serum.PATH;
	public static final AbilityId FIST = AbilityId.mcu("winter_fist");
	public static final AbilityId CATCH = AbilityId.mcu("winter_catch");
	public static final AbilityId HURL = AbilityId.mcu("winter_hurl");
	public static final AbilityId VEIL = AbilityId.mcu("winter_smoke");
	public static final AbilityId QUAKE = AbilityId.mcu("winter_quake");
	/** The skills read by name. The first two name the branches; the last of each crowns it. */
	public static final String GHOST = "winter_ghost", FURY = "winter_fury";
	public static final String HARD = "winter_hard_fist", COLD = "winter_cold", LONGER = "winter_thick_smoke", FIRST = "winter_first_blade", WIDER = "winter_wide_quake", UNSTOPPABLE = "winter_unstoppable";
	private static final int PRIORITY = 206;

	private WinterPath() {
	}

	static void register() {
		McuCore.ABILITIES.register(new Arm(FIST, 13, 24) {
			@Override
			protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
				MetalArm.fist(player, level);
				return true;
			}
		});
		McuCore.ABILITIES.register(new Arm(CATCH, 12, 60) {
			@Override
			protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
				MetalArm.open(player);
				return true;
			}
		});
		McuCore.ABILITIES.register(new Arm(HURL, 22, 120) {
			@Override
			protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
				return MetalArm.hurl(player, level);
			}
		});
		McuCore.ABILITIES.register(new Arm(VEIL, 28, 360) {
			@Override
			protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
				Smoke.begin(player, level, WinterRules.smoke(HeroPowers.rank(player, LONGER)));
				return true;
			}
		});
		McuCore.ABILITIES.register(new Arm(QUAKE, 30, 200) {
			@Override
			protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
				MetalArm.quake(player, level);
				return true;
			}
		});
		McuCore.INPUT_ROUTER.register(PRIORITY, (caster, slot) -> caster.handle(Player.class).filter(player -> HeroPowers.has(player, Serum.WINTER))
				.map(player -> onKey(player, slot)).map(id -> new AbilityProvider.Grant(id, AbilitySource.INNATE, 1)));
		skillTree();
	}

	private static AbilityId onKey(Player player, ActionSlot slot) {
		return switch (slot) {
			case PRIMARY -> FIST;
			case SECONDARY -> Phase1Abilities.learnt(player, CATCH);
			case ULTIMATE -> Phase1Abilities.learnt(player, HURL);
			case SLOT_6 -> Phase1Abilities.learnt(player, VEIL) != null ? VEIL : Phase1Abilities.learnt(player, QUAKE);
			default -> null;
		};
	}

	/** Around the body all serums give; after {@link Phase1Abilities}, which plants the rest. */
	public static void skillTree() {
		String body = SoldierAbilities.CHARGE.path();
		plant(SkillNode.ability(FIST, PATH, 0, 0, 0, 1));
		plant(SkillNode.passive(HARD, PATH, 1, 0, 2, 3, Passive.SPECIAL, 1f, FIST.path()));
		plant(SkillNode.ability(CATCH, PATH, 2, 0, 2, 4, HARD));
		plant(new SkillNode(COLD, PATH, 0, 2, 2, 5, 1, List.of(body), null, Passive.SPECIAL, 1f));
		plant(SkillNode.ability(HURL, PATH, 1, 2, 2, 6, "soldier_endurance"));
		SkillTree.branch(Serum.WINTER, PATH, GHOST, 3, VEIL, SkillNode.passive(LONGER, PATH, 2, 3, 14, 3, Passive.SPECIAL, 1f, VEIL.path()), FIRST);
		SkillTree.branch(Serum.WINTER, PATH, FURY, 4, QUAKE, SkillNode.passive(WIDER, PATH, 2, 4, 14, 3, Passive.SPECIAL, 1f, QUAKE.path()), UNSTOPPABLE);
	}

	private static void plant(SkillNode node) {
		SkillTree.register(node.of(Serum.WINTER));
	}

	/** What all this changes to a blow, given or taken. */
	public static float blow(LivingEntity victim, DamageSource source, float damage) {
		if (damage <= 0 || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return damage;
		if (source.getEntity() instanceof ServerPlayer player && victim != player && HeroPowers.has(player, Serum.WINTER)) {
			damage *= WinterRules.given(Rage.share(player));
			Vec3 look = Vec3.directionFromRotation(0, victim.getYHeadRot()), to = player.position().subtract(victim.position());
			boolean behind = WinterRules.isBehind(look.x, look.z, to.x, to.z);
			if (HeroPowers.rank(player, FIRST) > 0 && Smoke.is(player)) damage *= WinterRules.FIRST;
			else if (behind && HeroPowers.rank(player, GHOST) > 0) damage *= WinterRules.BEHIND;
		}
		if (victim instanceof ServerPlayer player && HeroPowers.has(player, Serum.WINTER)) {
			if (source.getEntity() != null) damage *= WinterRules.taken(Rage.share(player));
			else if (HeroPowers.rank(player, COLD) > 0 && (source.is(DamageTypeTags.IS_FREEZING) || source.is(DamageTypeTags.IS_FALL))) damage *= WinterRules.COLD;
		}
		return damage;
	}

	/** Also read by the client: only what it knows too. */
	private abstract static class Arm extends PlayerAbility {

		private final AbilityId id;

		Arm(AbilityId id, float stamina, int cooldown) {
			super(id, PATH, new AbilityCost(ResourceType.STAMINA, stamina, 0f, cooldown));
			this.id = id;
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.has(player, Serum.WINTER) && HeroPowers.rank(player, id.path()) > 0 && !HeroPowers.profile(player).transformed();
		}
	}
}
