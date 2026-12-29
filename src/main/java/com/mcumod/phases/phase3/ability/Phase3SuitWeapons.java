package com.mcumod.phases.phase3.ability;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.phase1.ability.HeroHealth;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SuitTraits;
import com.mcumod.phases.phase1.ability.SuitWeapons;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Equipment of the Marks 46 and 47. Same rules as {@link SuitWeapons}: it comes with the suit. */
public final class Phase3SuitWeapons {

	public static final AbilityId ANALYSIS = AbilityId.mcu("combat_analysis");
	public static final AbilityId RESCUE = AbilityId.mcu("rescue_thrusters");

	public static final double ANALYSIS_RANGE = 32, RESCUE_RANGE = 24;
	public static final int ANALYSIS_TICKS = 200;
	private static final float DEALT = 1.35f, DEALT_PLAYERS = 1.15f, TAKEN = 0.65f, TAKEN_PLAYERS = 0.85f;
	private static final double HELD_AT = 5, THROW = 1.9;

	/** Who each wearer has under study, and until when. Server only. */
	private record Study(UUID enemy, long until) {
	}

	private static final Map<UUID, Study> STUDIES = new HashMap<>();
	/** What the thrusters carry, by wearer. */
	private static final Map<UUID, LivingEntity> CARRIED = new HashMap<>();

	private Phase3SuitWeapons() {
	}

	static void register(AbilityRegistry registry) {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			STUDIES.clear();
			CARRIED.clear();
		});
		HeroHealth.add("mark46", 22);
		HeroHealth.add("mark39", 22);
		HeroHealth.add("mark47", 24);
		SuitTraits.add("mark46", SuitTraits.flight(0.07f, 0.55f, true, 0.06));
		SuitTraits.add("mark39", SuitTraits.flight(0.13f, 0.4f, true, 0.06)); // the fastest of all
		SuitTraits.add("mark47", SuitTraits.flight(0.075f, 0.5f, true, 0.06));
		registry.register(new Analysis());
		registry.register(new Rescue());
	}

	/** Who one is looking at, walls included in what stops the eye. */
	public static LivingEntity aimed(Player player, double range) {
		return Combat.alongBeam(player, Combat.lookEnd(player, range), 0.7).stream()
				.filter(e -> e != player).min(java.util.Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
	}

	/** A blow between a wearer and the enemy they had studied. */
	public static float studied(LivingEntity victim, DamageSource source, float damage) {
		if (STUDIES.isEmpty() || !(source.getEntity() instanceof LivingEntity attacker)) return damage;
		boolean players = victim instanceof Player && attacker instanceof Player;
		if (studies(attacker, victim)) damage *= players ? DEALT_PLAYERS : DEALT;
		if (studies(victim, attacker)) damage *= players ? TAKEN_PLAYERS : TAKEN;
		return damage;
	}

	private static boolean studies(LivingEntity wearer, LivingEntity enemy) {
		Study study = STUDIES.get(wearer.getUUID());
		return study != null && study.enemy.equals(enemy.getUUID()) && wearer.level().getGameTime() < study.until
				&& wearer instanceof Player player && IronManAbilities.suitOffers(player, ANALYSIS);
	}

	/** Mark 46: F.R.I.D.A.Y. learns how someone fights. For ten seconds the wearer hits them harder and is hurt less by them. */
	private static final class Analysis extends PlayerAbility {
		Analysis() {
			super(ANALYSIS, IronManAbilities.PATH, SuitWeapons.arc(80f, 0f, 400));
		}

		@Override
		protected boolean canUse(Player player) {
			return IronManAbilities.suitOffers(player, ANALYSIS);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			LivingEntity enemy = aimed(player, ANALYSIS_RANGE);
			if (enemy == null) {
				player.sendOverlayMessage(Component.translatable("message.mcu.no_target"));
				return false;
			}
			long now = level.getGameTime();
			STUDIES.values().removeIf(s -> s.until < now);
			STUDIES.put(player.getUUID(), new Study(enemy.getUUID(), now + ANALYSIS_TICKS));
			enemy.addEffect(new MobEffectInstance(MobEffects.GLOWING, ANALYSIS_TICKS, 0, false, false), player);
			player.sendOverlayMessage(Component.translatable("message.mcu.studied", enemy.getDisplayName()));
			return true;
		}
	}

	/**
	 * Mark 47: thrusters fly to whoever one looks at. Held, they carry an enemy around; released, they throw it that
	 * way. A friend only gets a soft landing.
	 */
	private static final class Rescue extends PlayerAbility.Channeled {
		Rescue() {
			super(RESCUE, IronManAbilities.PATH, SuitWeapons.arc(60f, 6f, 120), SuitWeapons.arc(2f, 0.2f, 0), 0);
		}

		@Override
		protected boolean canUse(Player player) {
			return IronManAbilities.suitOffers(player, RESCUE);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			LivingEntity friend = friend(player);
			if (friend != null) {
				friend.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 120, 0, false, true), player);
				friend.resetFallDistance();
				return true;
			}
			LivingEntity enemy = aimed(player, RESCUE_RANGE);
			if (enemy == null || enemy.getBbWidth() > 3) {
				player.sendOverlayMessage(Component.translatable("message.mcu.no_target"));
				return false;
			}
			CARRIED.put(player.getUUID(), enemy);
			return true;
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			LivingEntity enemy = CARRIED.get(player.getUUID());
			if (enemy == null || !enemy.isAlive() || enemy.level() != level || enemy.distanceTo(player) > RESCUE_RANGE * 1.5) return false;
			Vec3 place = player.getEyePosition().add(player.getLookAngle().scale(HELD_AT)).add(0, 0.5, 0);
			Vec3 pull = place.subtract(enemy.position()).scale(0.3);
			push(enemy, pull.length() > 1.2 ? pull.normalize().scale(1.2) : pull);
			enemy.resetFallDistance();
			return true;
		}

		@Override
		public void channelEnd(AbilityContext ctx, int elapsed) {
			ServerPlayer player = ctx.caster().handle(ServerPlayer.class).orElse(null);
			LivingEntity enemy = player == null ? null : CARRIED.remove(player.getUUID());
			if (enemy == null || !enemy.isAlive() || enemy.level() != player.level()) return;
			push(enemy, player.getLookAngle().scale(THROW).add(0, 0.25, 0));
			enemy.hurtServer(player.level(), player.damageSources().playerAttack(player), SuitWeapons.damage(player, enemy, 8f, 0.6f));
		}

		private static void push(LivingEntity target, Vec3 motion) {
			target.setDeltaMovement(motion);
			target.syncVelocity = true;
		}
	}

	/** Someone on one's side under the crosshair: another player one cannot hit, or one who is falling, or a pet. */
	private static LivingEntity friend(ServerPlayer player) {
		Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
		List<LivingEntity> around = player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(RESCUE_RANGE),
				e -> e != player && e.isAlive() && isFriend(player, e) && player.hasLineOfSight(e));
		return around.stream().filter(e -> {
			Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
			return to.normalize().dot(look) > Math.cos(Math.max(0.08, 0.9 / Math.max(1, to.length())));
		}).min(java.util.Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
	}

	private static boolean isFriend(Player player, Entity other) {
		if (other instanceof net.minecraft.world.entity.OwnableEntity pet && pet.getOwner() == player) return true;
		return other instanceof Player falling && (!Combat.canHit(player, other) || !falling.onGround() && falling.fallDistance > 2);
	}
}
