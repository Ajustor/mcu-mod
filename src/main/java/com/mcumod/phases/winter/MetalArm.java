package com.mcumod.phases.winter;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.energy.EnergyShot;
import com.mcumod.core.entity.ReturningWeapon;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.Serum;
import com.mcumod.phases.story.entity.EnergyBolt;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;

/** The arm of metal: seen by all, and what it does. */
public final class MetalArm {

	private static final double CLOSE = 2.4;
	private static final int SPARK = 0xFFD9A0;

	private MetalArm() {
	}

	/** Known of anybody, on both sides. */
	public static boolean shows(Entity one) {
		return one.getAttachedOrElse(WinterAttachments.ARM, false);
	}

	static void tick(ServerPlayer player) {
		Boolean arm = HeroPowers.has(player, Serum.WINTER) ? true : null;
		if (!Objects.equals(arm, player.getAttached(WinterAttachments.ARM))) {
			if (arm == null) player.removeAttached(WinterAttachments.ARM);
			else player.setAttached(WinterAttachments.ARM, true);
		}
		if (!isOpen(player)) return;
		ServerLevel level = player.level();
		for (Projectile one : level.getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(CLOSE), p -> p.isAlive() && comes(player, p))) {
			if (one instanceof ReturningWeapon weapon) {
				if (weapon.isReturning()) continue;
				weapon.sentBack(player, WinterRules.sentBack(8));
			} else {
				Entity owner = one.getOwner();
				double speed = Math.max(1.2, one.getDeltaMovement().length());
				one.deflect(ProjectileDeflection.AIM_DEFLECT, player, EntityReference.of((Entity) player), true, speed);
				if (owner != null) one.setDeltaMovement(owner.getBoundingBox().getCenter().subtract(one.position()).normalize().scale(speed));
				one.needsSync = true;
			}
			caught(player, level);
		}
	}

	static void open(ServerPlayer player) {
		player.setAttached(WinterAttachments.OPEN, player.level().getGameTime() + WinterRules.CATCH);
	}

	/** Whether the hand is up. On both sides. */
	public static boolean isOpen(Player player) {
		Long until = player.getAttached(WinterAttachments.OPEN);
		if (until == null) return false;
		if (player.level().getGameTime() < until) return true;
		if (player instanceof ServerPlayer) player.removeAttached(WinterAttachments.OPEN);
		return false;
	}

	/** From somebody else, and from ahead. */
	private static boolean comes(ServerPlayer player, Projectile one) {
		if (one.getOwner() == player || one.getDeltaMovement().lengthSqr() < 0.01) return false;
		return isAhead(player, one.position()) && (one.getOwner() == null || Combat.canHit(player, one.getOwner()));
	}

	private static boolean isAhead(Player player, Vec3 from) {
		return from.subtract(player.position()).multiply(1, 0, 1).normalize().dot(Vec3.directionFromRotation(0, player.getYRot())) > 0;
	}

	/** Too fast to be seen coming: it is in the hand all the same, and goes back as it came. */
	static boolean stops(ServerPlayer player, DamageSource source, float amount) {
		if (!isOpen(player) || !(source.getDirectEntity() instanceof Projectile one) || one.getOwner() == player) return false;
		Vec3 from = source.getSourcePosition();
		if (from == null || !isAhead(player, source.getEntity() == null ? from : source.getEntity().position())) return false;
		ServerLevel level = player.level();
		if (one instanceof ReturningWeapon weapon) {
			weapon.sentBack(player, WinterRules.sentBack(amount));
		} else if (source.getEntity() instanceof LivingEntity owner && Combat.canHit(player, owner)) {
			Vec3 hand = player.getEyePosition().add(player.getLookAngle().scale(0.6)).add(0, -0.3, 0);
			EnergyBolt.fire(level, player, hand, owner.getBoundingBox().getCenter(), 2.4, WinterRules.sentBack(amount), 0, one instanceof EnergyShot shot ? shot.colour() : SPARK).volley(WinterRules.PLAYERS);
			one.discard();
		}
		caught(player, level);
		return true;
	}

	private static void caught(ServerPlayer player, ServerLevel level) {
		Vec3 at = player.getEyePosition().add(player.getLookAngle().scale(0.8)).add(0, -0.3, 0);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 12, 0.15, 0.15, 0.15, 0.2);
		level.playSound(null, player.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5f, 1.8f);
		Rage.rises(player, WinterRules.CAUGHT);
	}

	// ------------------------------------------------------------------------------------------------ blows

	private static float against(float damage, LivingEntity one) {
		return one instanceof Player ? damage * WinterRules.PLAYERS : damage;
	}

	private static float worth(ServerPlayer player, float base, LivingEntity one) {
		return against(HeroPowers.damage(player, WinterPath.PATH, base), one);
	}

	/** Full of rage, for whoever knows how: everybody ahead, and no armour holds. */
	static void fist(ServerPlayer player, ServerLevel level) {
		player.swing(InteractionHand.OFF_HAND, SwingAnimation.DEFAULT, true);
		List<LivingEntity> ahead = Combat.inCone(player, WinterRules.FIST_REACH, 40);
		boolean unstoppable = HeroPowers.rank(player, WinterPath.UNSTOPPABLE) > 0 && Rage.share(player) >= 1;
		if (!unstoppable && ahead.size() > 1) ahead = ahead.stream().sorted(java.util.Comparator.comparingDouble(player::distanceToSqr)).limit(1).toList();
		float base = WinterRules.FIST * (1 + 0.1f * HeroPowers.rank(player, WinterPath.HARD));
		for (LivingEntity one : ahead) {
			boolean broken = WinterRules.breakGuard(one);
			DamageSource source = unstoppable ? player.damageSources().indirectMagic(player, player) : player.damageSources().playerAttack(player);
			one.damageCooldownTime = 0;
			if (one.hurtServer(level, source, worth(player, base, one))) Combat.knock(one, player.getLookAngle(), 1.1, 0.3);
			Vec3 at = one.getBoundingBox().getCenter();
			level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 12, 0.25, 0.3, 0.25, 0.3);
			if (broken) level.playSound(null, one.blockPosition(), SoundEvents.SHIELD_BREAK.value(), SoundSource.PLAYERS, 1f, 0.8f);
		}
		level.playSound(null, player.blockPosition(), ahead.isEmpty() ? SoundEvents.PLAYER_ATTACK_SWEEP : SoundEvents.IRON_GOLEM_ATTACK, SoundSource.PLAYERS, 0.9f, 1.1f);
	}

	/** By the collar, and away. Those who weigh too much only feel it. */
	static boolean hurl(ServerPlayer player, ServerLevel level) {
		LivingEntity one = Combat.inCone(player, WinterRules.FIST_REACH, 40).stream().min(java.util.Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
		if (one == null) return false;
		player.swing(InteractionHand.OFF_HAND, SwingAnimation.DEFAULT, true);
		one.damageCooldownTime = 0;
		one.hurtServer(level, player.damageSources().playerAttack(player), worth(player, WinterRules.HURL, one));
		if (!Combat.isMassive(one)) {
			Combat.knock(one, player.getLookAngle(), 2.1, 0.55);
			// Whoever stands behind is knocked down by them.
			Vec3 way = player.getLookAngle().multiply(1, 0, 1).normalize();
			for (LivingEntity other : Combat.around(player, one.getBoundingBox().expandTowards(way.scale(5)).inflate(0.5))) {
				if (other == one) continue;
				other.hurtServer(level, player.damageSources().playerAttack(player), worth(player, WinterRules.HURL / 2, other));
				Combat.knock(other, way, 0.9, 0.35);
			}
		}
		level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1f, 0.7f);
		return true;
	}

	/** The fist into the ground. */
	static void quake(ServerPlayer player, ServerLevel level) {
		double reach = WinterRules.quakeReach(HeroPowers.rank(player, WinterPath.WIDER));
		float base = WinterRules.quake(Rage.share(player));
		for (LivingEntity one : Combat.inRadius(player, player.position(), reach)) {
			one.damageCooldownTime = 0;
			one.hurtServer(level, player.damageSources().playerAttack(player), worth(player, base, one));
			Combat.knock(one, one.position().subtract(player.position()), 1, 0.45);
		}
		level.sendParticles(ParticleTypes.EXPLOSION, player.getX(), player.getY() + 0.2, player.getZ(), 6, reach / 3, 0.1, reach / 3, 0);
		level.sendParticles(ParticleTypes.POOF, player.getX(), player.getY() + 0.1, player.getZ(), 40, reach / 2, 0.05, reach / 2, 0.05);
		level.playSound(null, player.blockPosition(), SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1f, 0.9f);
	}

	/** Whoever is in the way of the charge: the knife. */
	public static void slash(ServerPlayer player, ServerLevel level, LivingEntity victim) {
		victim.hurtServer(level, player.damageSources().playerAttack(player), worth(player, WinterRules.KNIFE * (1 + 0.6f * Rage.share(player)), victim));
		Vec3 at = victim.getBoundingBox().getCenter();
		level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		level.playSound(null, victim.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.9f, 1.4f);
	}
}
