package com.mcumod.phases.chaos;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase2.stone.MindControl;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Somebody, or something, lifted off the ground without a hand on it, then thrown. Server only. */
final class Grasp {

	private static final Map<UUID, Entity> HELD = new HashMap<>();
	private static final List<Flight> FLIGHTS = new ArrayList<>();

	/** Thrown, and not down yet. */
	private record Flight(Entity thrown, ServerPlayer by, long since, float damage) {
	}

	private Grasp() {
	}

	static void clear() {
		HELD.clear();
		FLIGHTS.clear();
	}

	static Entity of(Player player) {
		return HELD.get(player.getUUID());
	}

	/** The first creature one looks at, or else a thing that lies about, or a charge about to go off. */
	static Entity aimed(ServerPlayer player, double range) {
		Vec3 end = Combat.lookEnd(player, range), eye = player.getEyePosition();
		for (LivingEntity one : Combat.alongBeam(player, end, 0.5)) if (mayLift(one)) return one;
		return player.level().getEntities(player, new AABB(eye, end).inflate(1.2), one -> one.isAlive() && (one instanceof ItemEntity || one instanceof PrimedTnt)).stream()
				.filter(one -> one.getBoundingBox().inflate(0.6).clip(eye, end).isPresent()).min(Comparator.comparingDouble(one -> one.distanceToSqr(player))).orElse(null);
	}

	/** Neither a giant, nor a mind too old for it, nor whoever somebody else has hold of. */
	private static boolean mayLift(LivingEntity one) {
		return one.getBbWidth() <= 3 && !one.isPassenger() && !one.isVehicle() && !Combat.isMassive(one) && !one.is(MindControl.STRONG_MINDS) && !HELD.containsValue(one);
	}

	static boolean take(ServerPlayer player, Entity what) {
		if (what == null) return false;
		HELD.put(player.getUUID(), what);
		return true;
	}

	/** One tick of it. @return whether it still is */
	static boolean carry(ServerPlayer player, ServerLevel level, int tick) {
		Entity held = HELD.get(player.getUUID());
		int rank = HeroPowers.rank(player, ChaosPath.HEAVY);
		if (held == null || !held.isAlive() || held.level() != level || held.distanceTo(player) > ChaosRules.reach(rank) * 1.5 || tick > ChaosRules.holds(rank, held instanceof Player)) {
			HELD.remove(player.getUUID()); // too long or too far: it falls where it is
			return false;
		}
		Vec3 at = player.getEyePosition().add(player.getLookAngle().scale(ChaosRules.BEFORE + held.getBbWidth() / 2)).add(0, 0.25 * Math.sin(tick * 0.15) - held.getBbHeight() / 2, 0);
		Vec3 pull = at.subtract(held.position()).scale(0.35);
		push(held, pull.length() > 1.2 ? pull.normalize().scale(1.2) : pull);
		held.resetFallDistance();
		if (tick % ChaosFx.AGAIN == 1) ChaosFx.show(level, ChaosFx.Kind.HOLD, player, held, player.position(), held.position(), held.getBbHeight());
		return true;
	}

	static void drop(UUID player) {
		HELD.remove(player);
	}

	/** Let go: it flies where they look. */
	static void hurl(ServerPlayer player) {
		Entity held = HELD.remove(player.getUUID());
		if (held == null || !held.isAlive() || held.level() != player.level() || held.distanceTo(player) > ChaosRules.reach(3) * 1.5) return;
		push(held, player.getLookAngle().scale(ChaosRules.THROW).add(0, 0.12, 0));
		float damage = HeroPowers.damage(player, ChaosPath.PATH, held instanceof LivingEntity ? ChaosRules.THROWN : ChaosRules.OBJECT);
		ChaosPath.stir(player, ChaosRules.STIRS_THROW);
		player.level().playSound(null, held.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 0.8f, 0.7f);
		// The game of a player moves them: what they run into is not known here.
		if (held instanceof Player victim) Combat.burn(victim, player.level(), player.damageSources().indirectMagic(player, player), ChaosRules.against(damage, true));
		FLIGHTS.removeIf(flight -> flight.thrown == held);
		FLIGHTS.add(new Flight(held, player, player.level().getGameTime(), damage));
	}

	static void tick() {
		for (Iterator<Flight> all = FLIGHTS.iterator(); all.hasNext(); ) {
			Flight one = all.next();
			long age = one.thrown.level().getGameTime() - one.since;
			if (!one.thrown.isAlive() || one.by.isRemoved() || age > ChaosRules.FLIES || one.thrown.level() != one.by.level()) {
				all.remove();
				continue;
			}
			if (age < 2) continue;
			ServerLevel level = one.by.level();
			LivingEntity met = Combat.around(one.by, one.thrown.getBoundingBox().inflate(0.45)).stream().filter(e -> e != one.thrown).findFirst().orElse(null);
			boolean stopped = one.thrown.horizontalCollision || one.thrown.verticalCollision || one.thrown.onGround();
			if (met == null && !stopped) continue;
			all.remove();
			Vec3 way = one.thrown.getDeltaMovement();
			ChaosFx.show(level, ChaosFx.Kind.IMPACT, null, null, one.thrown.getBoundingBox().getCenter(), one.thrown.position(), 1.4);
			level.playSound(null, one.thrown.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1f, 0.6f);
			if (one.thrown instanceof LivingEntity victim && !(victim instanceof Player)) strike(one.by, level, victim, one.damage);
			if (met != null) {
				strike(one.by, level, met, one.thrown instanceof LivingEntity ? one.damage * 0.75f : one.damage);
				Combat.knock(met, way, 0.7, 0.25);
			}
		}
	}

	private static void strike(ServerPlayer by, ServerLevel level, LivingEntity victim, float damage) {
		Combat.burn(victim, level, by.damageSources().indirectMagic(by, by), ChaosRules.against(damage, victim instanceof Player));
	}

	private static void push(Entity target, Vec3 motion) {
		target.setDeltaMovement(motion);
		target.syncVelocity = true;
	}
}
