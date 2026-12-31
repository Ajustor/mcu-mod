package com.mcumod.phases.skull;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityProvider;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.energy.EnergyShot;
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

/**
 * A super-soldier of the flawed serum: the body of the path of {@link SoldierAbilities}, and the pistol of the Red Skull where the
 * other has a shield. Two ways, to command or to be the weapon. Ids are frozen.
 */
public final class SkullPath {

	static final String PATH = Serum.PATH;

	public static final AbilityId VOLLEY = AbilityId.mcu("skull_volley");
	public static final AbilityId MARKS = AbilityId.mcu("skull_marks");
	public static final AbilityId BEAM = AbilityId.mcu("skull_beam");
	public static final AbilityId ORDER = AbilityId.mcu("skull_order");
	public static final AbilityId OVERFLOW = AbilityId.mcu("skull_overflow");
	/** The skills read by name. The first two name the branches; the last of each crowns it. */
	public static final String COMMANDER = "skull_commander", LIVING_WEAPON = "skull_living_weapon";
	public static final String STEADY = "skull_steady_hand", BURNT = "skull_burnt", VOICE = "skull_voice", SPOILS = "skull_spoils", RESERVE = "skull_reserve", CONDUIT = "skull_conduit";

	/** His pistol in one hand or the other: the main keys are its own. Without it, only the charge is left, on the key it always had. */
	private static final int HELD_PRIORITY = 205;

	private SkullPath() {
	}

	static void register() {
		McuCore.ABILITIES.register(new Arm(VOLLEY, 16, 24) {
			@Override
			protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
				TesseractArms.volley(player, level);
				return true;
			}
		});
		McuCore.ABILITIES.register(new Arm(MARKS, 35, 140) {
			@Override
			protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
				TesseractArms.mark(player, level);
				return true;
			}
		});
		McuCore.ABILITIES.register(new Beam());
		McuCore.ABILITIES.register(new Arm(ORDER, 30, 400) {
			@Override
			protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
				Commander.order(player, level);
				return true;
			}
		});
		McuCore.ABILITIES.register(new Arm(OVERFLOW, 30, 160) {
			@Override
			protected boolean canUse(Player player) {
				return super.canUse(player) && LivingWeapon.held(player).count() > 0;
			}

			@Override
			protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
				LivingWeapon.overflow(player);
				return true;
			}
		});
		McuCore.INPUT_ROUTER.register(HELD_PRIORITY, (caster, slot) -> caster.handle(Player.class).filter(SkullPath::isArmed)
				.map(player -> onKey(player, slot)).map(id -> new AbilityProvider.Grant(id, AbilitySource.ITEM, 1)));
		McuCore.INPUT_ROUTER.claim((caster, slot) -> slot != ActionSlot.UTILITY && slot != ActionSlot.SLOT_5
				&& caster.handle(Player.class).filter(player -> HeroPowers.has(player, Serum.FLAWED)).isPresent()); // the pistol comes and goes
		skillTree();
	}

	private static boolean isArmed(Player player) {
		return TesseractArms.isArmed(player) && HeroPowers.has(player, Serum.FLAWED);
	}

	private static AbilityId onKey(Player player, ActionSlot slot) {
		return switch (slot) {
			case PRIMARY -> VOLLEY;
			case SECONDARY -> Phase1Abilities.learnt(player, MARKS);
			case ULTIMATE -> Phase1Abilities.learnt(player, BEAM);
			case SLOT_6 -> Phase1Abilities.learnt(player, ORDER) != null ? ORDER : Phase1Abilities.learnt(player, OVERFLOW);
			default -> null;
		};
	}

	/** Around the body both serums give, where the other has a shield; after {@link Phase1Abilities}, which plants the rest. */
	public static void skillTree() {
		String body = SoldierAbilities.CHARGE.path();
		plant(SkillNode.ability(VOLLEY, PATH, 0, 0, 0, 1));
		plant(SkillNode.passive(STEADY, PATH, 1, 0, 2, 3, Passive.SPECIAL, 1f, VOLLEY.path()));
		plant(SkillNode.ability(MARKS, PATH, 2, 0, 2, 4, STEADY));
		plant(new SkillNode(BURNT, PATH, 0, 2, 2, 5, 1, List.of(body), null, Passive.SPECIAL, 1f));
		plant(SkillNode.ability(BEAM, PATH, 1, 2, 2, 6, "soldier_endurance"));
		SkillTree.branch(Serum.FLAWED, PATH, COMMANDER, 3, ORDER, SkillNode.passive(VOICE, PATH, 2, 3, 14, 3, Passive.SPECIAL, 1f, ORDER.path()), SPOILS);
		SkillTree.branch(Serum.FLAWED, PATH, LIVING_WEAPON, 4, OVERFLOW, SkillNode.passive(RESERVE, PATH, 2, 4, 14, 3, Passive.SPECIAL, 1f, OVERFLOW.path()), CONDUIT);
	}

	private static void plant(SkillNode node) {
		SkillTree.register(node.of(Serum.FLAWED));
	}

	/** What all this changes to a blow, given or taken. */
	public static float blow(LivingEntity victim, ServerLevel level, DamageSource source, float damage) {
		if (damage <= 0 || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return damage;
		damage = Commander.led(victim, level, source, LivingWeapon.charged(source, damage));
		return victim instanceof ServerPlayer player && isEnergy(source) && HeroPowers.rank(player, BURNT) > 0 ? damage * SkullPathRules.BURNT : damage;
	}

	private static boolean isEnergy(DamageSource source) {
		return source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypeTags.IS_LIGHTNING) || source.getDirectEntity() instanceof EnergyShot;
	}

	private static AbilityCost stamina(float amount, int cooldown) {
		return new AbilityCost(ResourceType.STAMINA, amount, 0f, cooldown);
	}

	private static boolean mayUse(Player player, AbilityId id) {
		return isArmed(player) && HeroPowers.rank(player, id.path()) > 0 && !HeroPowers.profile(player).transformed();
	}

	/** Also read by the client: only what it knows too. */
	private abstract static class Arm extends PlayerAbility {
		private final AbilityId id;

		Arm(AbilityId id, float stamina, int cooldown) {
			super(id, PATH, stamina(stamina, cooldown));
			this.id = id;
		}

		@Override
		protected boolean canUse(Player player) {
			return mayUse(player, id);
		}
	}

	/** Held three seconds at most. */
	private static final class Beam extends PlayerAbility.Channeled {
		Beam() {
			super(BEAM, PATH, stamina(18, 200), stamina(1, 0), SkullPathRules.BEAM_COMES, SkullPathRules.BEAM_COMES + SkullPathRules.BEAM_LASTS);
		}

		@Override
		protected boolean canUse(Player player) {
			return mayUse(player, BEAM);
		}

		@Override
		protected float expense(Player player) {
			return LivingWeapon.pierces(player) ? 0.5f : 1f;
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			TesseractArms.ray(player, level, tick);
			return true;
		}

		@Override
		public void channelEnd(AbilityContext ctx, int elapsed) {
			ctx.caster().handle(ServerPlayer.class).ifPresent(player -> player.removeAttached(SkullAttachments.RAY));
		}
	}
}
