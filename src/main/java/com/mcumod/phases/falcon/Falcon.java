package com.mcumod.phases.falcon;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityProvider;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CastResult;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillNode.Passive;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.core.abilities.ServerPlayerCaster;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** The path of the Falcon: whoever wears the wings has it, for good, and nothing of it works without them. Ids are frozen. */
public final class Falcon {

	public static final String PATH = "falcon";
	public static final int COLOR = 0xFFC8434A;

	public static final AbilityId GUNS = AbilityId.mcu("falcon_guns");
	public static final AbilityId REDWING = AbilityId.mcu("redwing");
	public static final AbilityId SHIELD = AbilityId.mcu("wing_shield");
	public static final AbilityId RAM = AbilityId.mcu("wing_ram");
	public static final AbilityId JAM = AbilityId.mcu("redwing_jam");

	/** Known from the start: jump twice. */
	public static final String FLIGHT = "falcon_flight";
	public static final String MIGHT = "falcon_might", ENGINES = "falcon_engines", EYES = "redwing_eyes";
	/** The two ways: the first skill of each has its name. */
	public static final String WINGER = "falcon_winger", PILOT = "drone_pilot";
	public static final String HARD = "hard_wings", CATCH = "wing_catch";
	public static final String RANGE = "wide_jam", SECOND = "second_redwing";

	private static final int WORN = 60, BARE = 0;
	private static final float PLAYERS = 0.5f;

	/** What is left for the engines. */
	public static final ResourceType RESERVE = ResourceType.register(new ResourceType("falcon_reserve", 100f, 0f, true, false));

	private Falcon() {
	}

	static void register() {
		McuCore.ABILITIES.register(new FalconGuns.Guns());
		McuCore.ABILITIES.register(new RedwingPowers.Send());
		McuCore.ABILITIES.register(new RedwingPowers.Jam());
		McuCore.ABILITIES.register(new WingShield.Shield());
		McuCore.ABILITIES.register(new WingRam.Ram());
		provide(WORN, true);
		provide(BARE, false);
		skills();
	}

	private static void provide(int priority, boolean worn) {
		McuCore.INPUT_ROUTER.register(priority, (caster, slot) -> caster.handle(Player.class)
				.filter(player -> FalconFlight.wears(player) == worn && HeroPowers.has(player, PATH))
				.map(player -> key(player, slot)).map(id -> new AbilityProvider.Grant(id, AbilitySource.INNATE, 1)));
	}

	private static AbilityId key(Player player, ActionSlot slot) {
		return switch (slot) {
			case PRIMARY -> GUNS;
			case SECONDARY -> learnt(player, REDWING);
			case ULTIMATE -> learnt(player, RAM) != null ? RAM : learnt(player, JAM);
			case SLOT_6 -> learnt(player, SHIELD);
			default -> null;
		};
	}

	private static AbilityId learnt(Player player, AbilityId ability) {
		return HeroPowers.rank(player, ability.path()) > 0 ? ability : null;
	}

	static void skills() {
		String path = HeroPath.register(new HeroPath(PATH, COLOR)).id();
		SkillTree.register(SkillNode.ability(GUNS, path, 0, 0, 0, 1));
		SkillTree.register(SkillNode.passive(MIGHT, path, 1, 0, 3, 3, Passive.DAMAGE, 0.15f, GUNS.path()));
		SkillTree.register(new SkillNode(FLIGHT, path, 0, 1, 0, 1, 1, java.util.List.of(), null, Passive.SPECIAL, 1f));
		SkillTree.register(SkillNode.passive(ENGINES, path, 1, 1, 2, 3, Passive.SPECIAL, 0.15f, FLIGHT));
		SkillTree.register(SkillNode.ability(REDWING, path, 0, 2, 1, 1));
		SkillTree.register(SkillNode.passive(EYES, path, 1, 2, 4, 3, Passive.SPECIAL, 1f, REDWING.path()));
		SkillTree.register(SkillNode.ability(SHIELD, path, 2, 1, 2, 4, FLIGHT));
		SkillTree.branch(path, WINGER, 3, RAM, SkillNode.passive(HARD, path, 2, 3, 14, 3, Passive.SPECIAL, 0.15f, RAM.path()), CATCH);
		SkillTree.branch(path, PILOT, 4, JAM, SkillNode.passive(RANGE, path, 2, 4, 14, 3, Passive.SPECIAL, 2f, JAM.path()), SECOND);
	}

	/** Theirs, on, and nobody else rules their body. Both sides. */
	public static boolean isReady(Player player) {
		return FalconFlight.wears(player) && HeroPowers.has(player, PATH) && player.isAlive() && !player.isSpectator();
	}

	/** To that one: half as much to a player. */
	static float damage(Player player, Entity target, float base) {
		return HeroPowers.damage(player, PATH, base) * (target instanceof Player ? PLAYERS : 1f);
	}

	static void say(ServerPlayer player, String what) {
		player.sendOverlayMessage(Component.translatable("message.mcu.falcon." + what));
	}

	/** Says why one of their keys does nothing. */
	public static void explain(ServerPlayer player, ActionSlot slot, CastResult result) {
		if (result != CastResult.PREREQUISITE_FAILED || !HeroPowers.has(player, PATH)) return;
		AbilityId asked = McuCore.INPUT_ROUTER.resolve(new ServerPlayerCaster(player), slot).map(AbilityProvider.Grant::ability)
				.filter(id -> McuCore.ABILITIES.get(id).filter(ability -> PATH.equals(ability.path())).isPresent()).orElse(null);
		if (asked == null) return;
		if (!FalconFlight.wears(player)) say(player, "off");
		else if (asked.equals(SHIELD)) say(player, "spread");
		else if (asked.equals(RAM)) say(player, "ground");
		else if (asked.equals(JAM)) say(player, "no_drone");
	}

	/** One of their powers: the wings do it, so it costs nothing but time. */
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
