package com.mcumod.phases.phase1.ability;

import com.mcumod.core.McuSounds;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.Renunciation;
import com.mcumod.phases.phase1.entity.HoldTheLine;
import com.mcumod.phases.phase1.entity.ThrownShield;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.story.entity.EnergyBolt;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** What Captain America learns once he knows his shield: the perfect parry, the rally, and his two ways, to protect or to throw. */
public final class SoldierTactics {

	private static final String PATH = SoldierAbilities.PATH;
	public static final String PARRY = "perfect_parry";
	public static final AbilityId RALLY = AbilityId.mcu("rally");
	/** The two ways: the first skill of each has its name. The rest are passives of theirs. */
	public static final String RAMPART = "rampart", SHIELD_MASTER = "shield_master";
	public static final AbilityId HOLD = AbilityId.mcu("hold_the_line");
	public static final AbilityId RECALL = AbilityId.mcu("shield_recall");
	public static final String VIGOUR = "rampart_vigour", COURAGE = "rally_courage", BOUNCES = "more_bounces", VOLLEY = "slam_volley";

	/** The shield is raised for that long at most when the blow lands; and must have been left alone for that long before. */
	private static final int PARRY_TICKS = 8, PARRY_REST = 15;
	private static final int RALLY_TICKS = 160;
	private static final double RALLY_REACH = 10, RAMPART_REACH = 5;
	private static final float GAIN = 0.15f;

	/** When the guard was raised last, and the time before. */
	private record Raised(long now, long before) {
	}

	private static final Map<UUID, Raised> RAISED = new HashMap<>();
	/** A blow being shared: what the one who guards takes is not shared again. */
	private static boolean sharing;

	private SoldierTactics() {
	}

	static void register(AbilityRegistry registry) {
		registry.register(new Rally());
		registry.register(new Hold());
		registry.register(new Recall());
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) ->
				!HoldTheLine.stops(victim, source) && !(victim instanceof ServerPlayer player && parries(player, source, amount)));
		Renunciation.ends(SoldierAbilities.PATH, player -> {
			RAISED.remove(player.getUUID());
			HoldTheLine.lower(player);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> RAISED.clear());
	}

	// ------------------------------------------------------------------------------------------------ guard

	/** The shield goes up. */
	public static void raise(ServerPlayer player) {
		long now = player.level().getGameTime();
		Raised last = RAISED.get(player.getUUID());
		RAISED.put(player.getUUID(), new Raised(now, last == null ? Long.MIN_VALUE / 2 : last.now()));
	}

	/** Raised just before the blow: a shot goes back where it came from, somebody who strikes is stunned. */
	private static boolean parries(ServerPlayer player, DamageSource source, float amount) {
		Raised raised = RAISED.get(player.getUUID());
		if (raised == null || HeroPowers.rank(player, PARRY) == 0 || !player.isUsingItem() || !player.getUseItem().is(Phase1Items.VIBRANIUM_SHIELD)) return false;
		long now = player.level().getGameTime();
		if (now - raised.now() > PARRY_TICKS || raised.now() - raised.before() < PARRY_REST) return false;
		Entity direct = source.getDirectEntity(), from = source.getEntity();
		if (direct == null || source.is(DamageTypeTags.BYPASSES_SHIELD) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		Vec3 at = source.getSourcePosition();
		if (at == null || at.subtract(player.position()).multiply(1, 0, 1).normalize().dot(player.getLookAngle().multiply(1, 0, 1).normalize()) < 0.5) return false;
		ServerLevel level = player.level();
		if (direct instanceof Projectile shot) {
			Vec3 back = from != null && from != player ? from.getBoundingBox().getCenter() : player.getEyePosition().add(player.getLookAngle().scale(20));
			EnergyBolt.fire(level, player, player.getEyePosition().add(player.getLookAngle().scale(0.6)), back, 2.4, Math.clamp(amount * 1.5f, 6f, 30f), 0, EnergyBolt.SHIELD).volley(0.5f);
			shot.discard();
		} else if (from instanceof LivingEntity attacker && Combat.canHit(player, attacker)) {
			if (!Combat.isMassive(attacker)) {
				attacker.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 6, false, false), player);
				attacker.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 50, 3, false, false), player);
			}
			Combat.knock(attacker, attacker.position().subtract(player.position()), 0.9, 0.2);
		}
		Vec3 spark = player.getEyePosition().add(player.getLookAngle().scale(0.9));
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, spark.x, spark.y - 0.2, spark.z, 30, 0.2, 0.3, 0.2, 0.5);
		level.sendParticles(ParticleTypes.CRIT, spark.x, spark.y - 0.2, spark.z, 14, 0.2, 0.3, 0.2, 0.4);
		level.playSound(null, player.blockPosition(), McuSounds.PERFECT_PARRY, SoundSource.PLAYERS, 1.2f, 1f);
		return true;
	}

	/** Half of what is done to somebody next to a rampart goes to the one who guards: against their shield, if it comes from ahead. */
	public static float shared(LivingEntity victim, ServerLevel level, DamageSource source, float damage) {
		if (sharing || damage <= 0 || source.getEntity() == null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || victim.damageCooldownTime > 10) return damage;
		for (ServerPlayer guard : level.players()) {
			if (guard == victim || guard == source.getEntity() || guard.distanceTo(victim) > RAMPART_REACH || !ShieldGuard.isUp(guard)) continue;
			if (HeroPowers.rank(guard, RAMPART) == 0 || !Combat.isFriend(guard, victim) || victim.isInvulnerableTo(level, source)) continue;
			sharing = true;
			try {
				guard.hurtServer(level, source, damage / 2);
			} finally {
				sharing = false;
			}
			return damage / 2;
		}
		return damage;
	}

	// ------------------------------------------------------------------------------------------------ the shield thrown

	/** Everything the player has learnt about throwing. */
	static void arm(ThrownShield thrown, ServerPlayer player, int more) {
		thrown.configure(HeroPowers.damage(player, PATH, 7f), HeroPowers.rank(player, SoldierAbilities.RICOCHET) + HeroPowers.rank(player, BOUNCES) + more);
		if (HeroPowers.rank(player, SHIELD_MASTER) > 0) thrown.gainAtEachBounce(GAIN);
	}

	/** Off the ground, from the slam: to the nearest enemy, then two others. */
	static void relaunch(ServerPlayer player, ServerLevel level) {
		if (HeroPowers.rank(player, VOLLEY) == 0) return;
		InteractionHand hand = SoldierAbilities.handHolding(player, Phase1Items.VIBRANIUM_SHIELD);
		LivingEntity first = Combat.inRadius(player, player.position(), 12).stream().filter(e -> e instanceof Enemy && player.hasLineOfSight(e)).findFirst().orElse(null);
		if (hand == null || first == null) return;
		ThrownShield thrown = new ThrownShield(level, player, player.getItemInHand(hand).copy());
		arm(thrown, player, 0);
		thrown.atLeast(2);
		Vec3 to = first.getBoundingBox().getCenter().subtract(thrown.position());
		thrown.shoot(to.x, to.y, to.z, 1.6f, 0f);
		player.setItemInHand(hand, ItemStack.EMPTY);
		level.addFreshEntity(thrown);
	}

	/** The one this player threw, still on its way out. */
	private static ThrownShield thrown(Player player) {
		List<ThrownShield> out = player.level().getEntitiesOfClass(ThrownShield.class, player.getBoundingBox().inflate(64), shield -> shield.getOwner() == player && !shield.isReturning());
		return out.isEmpty() ? null : out.getFirst();
	}

	private static final class Recall extends PlayerAbility {
		Recall() {
			super(RECALL, PATH, SoldierAbilities.stamina(10f, 30));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.rank(player, RECALL.path()) > 0 && thrown(player) != null;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			ThrownShield shield = thrown(player);
			if (shield == null) return false;
			shield.cutBack(1.25f);
			return true;
		}
	}

	// ------------------------------------------------------------------------------------------------ the others

	private static final class Rally extends PlayerAbility {
		Rally() {
			super(RALLY, PATH, SoldierAbilities.stamina(30f, 400));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.rank(player, RALLY.path()) > 0;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			boolean courage = HeroPowers.rank(player, COURAGE) > 0;
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(RALLY_REACH), e -> e.isAlive() && (e == player || Combat.isFriend(player, e)))) {
				if (courage) for (MobEffectInstance effect : List.copyOf(e.getActiveEffects())) {
					if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) e.removeEffect(effect.getEffect());
				}
				e.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, RALLY_TICKS, 0), player);
				e.addEffect(new MobEffectInstance(MobEffects.SPEED, RALLY_TICKS, 0), player);
				level.sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY() + 1, e.getZ(), 10, 0.3, 0.6, 0.3, 0.03);
			}
			return true;
		}
	}

	/** A wall of light in front of him, that his friends shoot through and the others do not. */
	private static final class Hold extends PlayerAbility {
		Hold() {
			super(HOLD, PATH, SoldierAbilities.stamina(35f, 360));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.rank(player, HOLD.path()) > 0;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			return level.addFreshEntity(new HoldTheLine(level, player));
		}
	}
}
