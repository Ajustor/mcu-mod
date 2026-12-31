package com.mcumod.phases.phase1.ability;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.Renunciation;
import com.mcumod.phases.phase1.entity.ThrownMjolnir;
import com.mcumod.phases.phase1.item.ThorWeaponItem;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The two ways of Thor: the sky, or the hammer. */
public final class ThorTactics {

	/** The first skill of each way has its name. The rest are passives of theirs. */
	public static final String GOD = "thunder_god", WARRIOR = "asgard_warrior";
	public static final AbilityId STORM_CALL = AbilityId.mcu("storm_call");
	public static final AbilityId WHIRL = AbilityId.mcu("hammer_whirl");
	public static final String FURY = "thunder_fury", INSTANT = "instant_storm", VIGOUR = "warrior_vigour", CUTTING = "cutting_return";

	public static final double WHIRL_REACH = 3.6;
	private static final float SOFT_BLOWS = 0.85f, LIGHTNING = 0.06f, CHARGE = 0.08f;
	private static final int MOST = 5, CHARGE_TICKS = 120;
	/** The first bolt leaves time to see it coming. */
	private static final int SIGN = 10, EVERY = 12, BOLTS = 3;
	private static final Identifier ID = McuMod.id("warrior_vigour");

	private record Charge(int blows, long last) {
	}

	private record Call(UUID player, ServerLevel level, ThorWeaponItem.Might might, Vec3 at, long since) {
	}

	private static final Map<UUID, Charge> CHARGES = new HashMap<>();
	private static final List<Call> CALLS = new ArrayList<>();
	/** Lightning is dealt in the name of the player, like a blow: it is not one. */
	private static boolean lightning;

	private ThorTactics() {
	}

	static void register(AbilityRegistry registry) {
		registry.register(new StormCall());
		registry.register(new Whirl());
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			ServerPlayer player = hammering(source);
			if (player != null && victim != player && taken > 0) charge(player, victim);
		});
		Renunciation.ends(ThorAbilities.PATH, player -> {
			CHARGES.remove(player.getUUID());
			CALLS.removeIf(call -> call.player().equals(player.getUUID()));
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> CALLS.removeIf(ThorTactics::fall));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			CHARGES.clear();
			CALLS.clear();
		});
	}

	/** Batched. */
	static void update(ServerPlayer player) {
		int vigour = HeroPowers.rank(player, VIGOUR);
		HeroStats.set(player, Attributes.MAX_HEALTH, ID, vigour > 0, vigour, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.KNOCKBACK_RESISTANCE, ID, vigour > 0, 0.1 * vigour, Operation.ADD_VALUE);
	}

	// ------------------------------------------------------------------------------------------------ lightning

	/** Whatever strikes meanwhile is lightning, no hammer. */
	static void lightning(Runnable strikes) {
		boolean before = lightning;
		lightning = true;
		try {
			strikes.run();
		} finally {
			lightning = before;
		}
	}

	static float lightning(Player player) {
		return 1 + LIGHTNING * HeroPowers.rank(player, FURY);
	}

	/** How far one aims it. */
	static double range(Player player, double range) {
		return HeroPowers.rank(player, WARRIOR) > 0 ? range * 0.7 : range;
	}

	/** How far it jumps. */
	static double jump(Player player, double reach) {
		return HeroPowers.rank(player, GOD) > 0 ? reach * 2 : range(player, reach);
	}

	/** One tick of a storm that was called; true once it is over. */
	private static boolean fall(Call call) {
		ServerLevel level = call.level();
		if (!(level.getEntity(call.player()) instanceof ServerPlayer player) || !player.isAlive()) return true;
		int age = (int) (level.getGameTime() - call.since());
		Vec3 at = call.at();
		if (age % 2 == 0) {
			for (int i = 0; i < 8; i++) {
				double angle = Math.PI / 4 * i + age * 0.12;
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x + Math.cos(angle) * 3, at.y + 0.2, at.z + Math.sin(angle) * 3, 1, 0, 0, 0, 0);
			}
		}
		if (age < SIGN || (age - SIGN) % EVERY != 0) return false;
		ThorAbilities.bolt(player, level, call.might(), at, 3, call.might().bolt() * 0.9f, e -> false);
		return age >= SIGN + (BOLTS - 1) * EVERY;
	}

	private static final class StormCall extends PlayerAbility {
		StormCall() {
			super(STORM_CALL, ThorAbilities.PATH, ThorAbilities.stamina(45f, 240));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.rank(player, STORM_CALL.path()) > 0 && ThorAbilities.wields(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Vec3 end = Combat.lookEnd(player, ThorAbilities.STRIKE_RANGE);
			List<LivingEntity> aimed = Combat.alongBeam(player, end, 0.6);
			CALLS.add(new Call(player.getUUID(), level, ThorAbilities.might(player), aimed.isEmpty() ? end : aimed.getFirst().position(), level.getGameTime()));
			return true;
		}
	}

	// ------------------------------------------------------------------------------------------------ the hammer

	/** Whose hammer strikes that blow, in hand or thrown; null if it is anything else. */
	private static ServerPlayer hammering(DamageSource source) {
		if (lightning || !(source.getEntity() instanceof ServerPlayer player)) return null;
		if (source.getDirectEntity() instanceof ThrownMjolnir) return player;
		boolean blow = source.getDirectEntity() == player && source.is(DamageTypes.PLAYER_ATTACK);
		return blow && player.getMainHandItem().getItem() instanceof ThorWeaponItem weapon && weapon.obeys(player) ? player : null;
	}

	/** What a blow of the hammer is worth, for the way its owner has chosen. */
	public static float blow(DamageSource source, float damage) {
		ServerPlayer player = hammering(source);
		if (player == null) return damage;
		if (HeroPowers.rank(player, GOD) > 0) return damage * SOFT_BLOWS;
		return damage * (1 + CHARGE * charges(player));
	}

	private static int charges(ServerPlayer player) {
		Charge charge = CHARGES.get(player.getUUID());
		return charge == null || player.level().getGameTime() - charge.last() > CHARGE_TICKS || HeroPowers.rank(player, WARRIOR) == 0 ? 0 : charge.blows();
	}

	/** Several struck at once are one blow. */
	private static void charge(ServerPlayer player, LivingEntity victim) {
		if (HeroPowers.rank(player, WARRIOR) == 0) return;
		ServerLevel level = player.level();
		Charge before = CHARGES.get(player.getUUID());
		if (before != null && before.last() == level.getGameTime()) return;
		int blows = Math.min(MOST, charges(player) + 1);
		CHARGES.put(player.getUUID(), new Charge(blows, level.getGameTime()));
		Vec3 at = victim.getBoundingBox().getCenter();
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 4 * blows, 0.3, 0.4, 0.3, 0.1 + 0.05 * blows);
		level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6f, 0.6f + 0.2f * blows);
	}

	/** Hold: the hammer turns around its owner, who may walk meanwhile. */
	private static final class Whirl extends PlayerAbility.Channeled {
		private static final int EVERY = 5;

		Whirl() {
			super(WHIRL, ThorAbilities.PATH, ThorAbilities.stamina(15f, 120), ThorAbilities.stamina(1f, 0), 0, 100);
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.rank(player, WHIRL.path()) > 0 && ThorAbilities.wields(player);
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			if (tick % EVERY != 1) return true;
			ThorWeaponItem.Might might = ThorAbilities.might(player);
			for (LivingEntity e : Combat.inRadius(player, player.position().add(0, 1, 0), WHIRL_REACH)) {
				Combat.burn(e, level, player.damageSources().playerAttack(player), HeroPowers.damage(player, ThorAbilities.PATH, might.thrown() * 0.4f) * (e instanceof Player ? 0.5f : 1f));
				Combat.knock(e, e.position().subtract(player.position()), 0.3, 0.05);
			}
			return true;
		}
	}
}
