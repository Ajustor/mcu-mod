package com.mcumod.phases.octopus;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityProvider;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CastResult;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillNode.Passive;
import com.mcumod.core.progression.SkillTree;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * The path of Doctor Octopus: whoever wears the arms has it, for good, and nothing of it works without them on and some energy in them. What
 * each key does, what there is to learn. How the arms do it is up to {@link OctopusPowers}. Ids are frozen.
 */
public final class Octopus {

	public static final String PATH = "octopus";
	/** Brass gone green. */
	public static final int COLOR = 0xFFA3AD5E;

	public static final AbilityId STRIKE = AbilityId.mcu("claw_strike");
	public static final AbilityId GRAB = AbilityId.mcu("claw_grab");
	/** On no key: the game of whoever wears them jumps twice, see {@link #lift}. The key it had is for {@link #STOW}. */
	public static final AbilityId LIFT = AbilityId.mcu("arms_lift");
	public static final AbilityId STOW = AbilityId.mcu("arms_stow");
	public static final AbilityId GUARD = AbilityId.mcu("arms_guard");
	public static final AbilityId FREE = AbilityId.mcu("free_arms");
	public static final AbilityId EMBRACE = AbilityId.mcu("steel_embrace");

	/** What the arms do by themselves: known from the start. */
	public static final String WARD = "claw_ward", DIG = "claw_dig";
	/** Three ranks, each four blocks more. */
	public static final String LONG = "long_arms";
	public static final String MIGHT = "octopus_might", BATTERY = "octopus_battery";
	/** The two ways: the first skill of each has its name. */
	public static final String ENGINEER = "octopus_engineer", STEEL = "steel_grip";
	public static final String OVERTIME = "arms_overtime", MENDER = "mending_arms";
	public static final String VICE = "steel_vice", MACE = "living_mace";

	/** Under what is held or worn, above what is in the blood; without the arms, under everything. */
	private static final int WORN = 60, BARE = 0;
	/** Fewer damage for whoever would rather build. */
	private static final double ENGINEER_BLOWS = 0.85;
	/** Of all they do to a player. */
	private static final float PLAYERS = 0.5f;

	/** What is left in the arms, for the gauge only: it follows {@link OctopusCharge}, never the other way. */
	public static final ResourceType CHARGE = ResourceType.register(new ResourceType("octopus_charge", 100f, 0f, false, false));

	private Octopus() {
	}

	static void register() {
		AbilityRegistry registry = McuCore.ABILITIES;
		registry.register(new ClawStrikes.Strike());
		registry.register(new ClawGrab.Grab());
		registry.register(new ArmsLift.Lift());
		registry.register(new OctopusPowers.Stow());
		registry.register(new ClawWard.Guard());
		registry.register(new Engineer.FreeArms());
		registry.register(new SteelGrip.Embrace());
		provide(WORN, true);
		provide(BARE, false);
		HeroPowers.temper(PATH, player -> HeroPowers.rank(player, ENGINEER) > 0 ? ENGINEER_BLOWS : 1);
		skills();
	}

	/** Not worn, the keys still show what they would do. */
	private static void provide(int priority, boolean worn) {
		McuCore.INPUT_ROUTER.register(priority, (caster, slot) -> caster.handle(Player.class)
				.filter(player -> OctopusArms.wears(player) == worn && HeroPowers.has(player, PATH))
				.map(player -> key(player, slot))
				.map(id -> new AbilityProvider.Grant(id, AbilitySource.INNATE, 1)));
	}

	private static AbilityId key(Player player, ActionSlot slot) {
		return switch (slot) {
			case PRIMARY -> STRIKE;
			case SECONDARY -> learnt(player, GRAB);
			case UTILITY -> STOW;
			case ULTIMATE -> learnt(player, FREE) != null ? FREE : learnt(player, EMBRACE);
			case SLOT_6 -> learnt(player, GUARD);
			default -> null;
		};
	}

	private static AbilityId learnt(Player player, AbilityId ability) {
		return HeroPowers.rank(player, ability.path()) > 0 ? ability : null;
	}

	static void skills() {
		String path = HeroPath.register(new HeroPath(PATH, COLOR)).id();
		SkillTree.register(SkillNode.ability(STRIKE, path, 0, 0, 0, 1));
		SkillTree.register(SkillNode.ability(GRAB, path, 1, 0, 1, 1, STRIKE.path()));
		SkillTree.register(SkillNode.passive(MIGHT, path, 2, 0, 5, 3, Passive.DAMAGE, 0.15f, GRAB.path()));
		SkillTree.register(SkillNode.ability(LIFT, path, 0, 1, 0, 1));
		SkillTree.gesture(LIFT, STOW);
		SkillTree.register(SkillNode.passive(LONG, path, 1, 1, 4, LiftRules.RANKS, Passive.SPECIAL, LiftRules.PER_RANK, LIFT.path()));
		SkillTree.register(innate(DIG, path, 2, 1));
		SkillTree.register(innate(WARD, path, 0, 2));
		SkillTree.register(SkillNode.ability(GUARD, path, 1, 2, 2, 4, WARD));
		SkillTree.register(SkillNode.passive(BATTERY, path, 2, 2, 3, 3, Passive.COST, 0.12f, GUARD.path()));
		SkillTree.branch(path, ENGINEER, 3, FREE, SkillNode.passive(OVERTIME, path, 2, 3, 14, 3, Passive.SPECIAL, 1f, FREE.path()), MENDER);
		SkillTree.branch(path, STEEL, 4, EMBRACE, SkillNode.passive(VICE, path, 2, 4, 14, 3, Passive.SPECIAL, 1f, EMBRACE.path()), MACE);
	}

	private static SkillNode innate(String id, String path, int column, int row) {
		return new SkillNode(id, path, column, row, 0, 1, 1, java.util.List.of(), null, Passive.SPECIAL, 1f);
	}

	// ------------------------------------------------------------------------------------------------ both sides

	/** Theirs, on, with some energy, and nobody holds them: the arms obey. */
	public static boolean isReady(Player player) {
		return OctopusArms.isPowered(player) && HeroPowers.has(player, PATH) && player.isAlive() && !player.isSpectator();
	}

	/** Blocks over the ground the arms can carry them. */
	public static int highest(Player player) {
		return LiftRules.highest(HeroPowers.rank(player, LONG));
	}

	/** To that one: half as much to a player. */
	static float damage(Player player, net.minecraft.world.entity.Entity target, float base) {
		return HeroPowers.damage(player, PATH, base) * (target instanceof Player ? PLAYERS : 1f);
	}

	/** Whether jumping twice is for the arms: up there they put their wearer down, whoever may fly without them flies as ever. */
	public static boolean isLift(Player player) {
		return OctopusArms.wears(player) && !player.isPassenger() && (ArmsLift.isLifted(player) || !player.getAbilities().mayfly);
	}

	/** They have jumped twice. */
	public static void lift(ServerPlayer player) {
		if (!isLift(player) || !HeroPowers.has(player, PATH)) return;
		CastResult result = McuCore.PIPELINE.cast(LIFT, new AbilityContext(new ServerPlayerCaster(player), ActionSlot.SLOT_8, AbilitySource.INNATE, 1));
		if (result == CastResult.PREREQUISITE_FAILED && !OctopusArms.isPowered(player)) say(player, "empty");
	}

	/** Says why one of their keys does nothing. */
	public static void explain(ServerPlayer player, ActionSlot slot, CastResult result) {
		if (result != CastResult.PREREQUISITE_FAILED || !HeroPowers.has(player, PATH)) return;
		boolean ours = McuCore.INPUT_ROUTER.resolve(new ServerPlayerCaster(player), slot).flatMap(grant -> McuCore.ABILITIES.get(grant.ability())).filter(ability -> PATH.equals(ability.path())).isPresent();
		if (!ours) return;
		String why = !OctopusArms.wears(player) ? "off" : !OctopusArms.isPowered(player) ? "empty" : null;
		if (why != null) say(player, why);
	}

	static void say(ServerPlayer player, String what) {
		player.sendOverlayMessage(Component.translatable("message.mcu.octopus." + what));
	}

	/** One of their powers: paid by the battery on the back, so it costs nothing here but time. */
	abstract static class Power extends PlayerAbility {
		Power(AbilityId id, int cooldown) {
			super(id, PATH, AbilityCost.free(cooldown));
		}

		@Override
		protected boolean canUse(Player player) {
			return isReady(player);
		}
	}
}
