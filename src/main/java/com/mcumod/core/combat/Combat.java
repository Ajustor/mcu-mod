package com.mcumod.core.combat;

import com.mcumod.phases.combo.ShoulderRide;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.attachment.Sway;
import com.mcumod.core.energy.EnergyDomes;
import com.mcumod.phases.side.Sides;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Target selection shared by every power: beams, cones, shockwaves. */
public final class Combat {

	private static boolean burning;

	private Combat() {
	}

	/** Living, not the attacker, not an ally nor their own pet. */
	public static boolean canHit(Entity attacker, Entity target) {
		if (!(target instanceof LivingEntity living) || target == attacker || !living.isAlive()) return false;
		if (target.isSpectator() || (target instanceof Player p && p.isCreative())) return false;
		if (ShoulderRide.isAboard(target)) return false; // only through whoever carries him
		if (attacker == null) return true;
		if (target instanceof OwnableEntity pet && pet.getOwner() == attacker) return false;
		Sway sway = target.getAttached(McuAttachments.SWAYED);
		if (sway != null && sway.master().equals(attacker.getUUID())) return false;
		// Not only the damage: where players may not fight, they are not pushed, slowed or bound either.
		if (target instanceof Player victim && attacker instanceof Player player && !player.canHarmPlayer(victim)) return false;
		return !attacker.isAlliedTo(target);
	}

	/** Another player, unless of another team or on the opposed side; or their own pet, or a comrade. Not the player themselves. */
	public static boolean isFriend(Player player, Entity other) {
		if (other == player) return false;
		if (other instanceof Player one) return player.isAlliedTo(one) || !Sides.areFoes(player, one) && (player.getTeam() == null || one.getTeam() == null);
		return player.isAlliedTo(other) || other instanceof OwnableEntity pet && pet.getOwner() == player;
	}

	/** Too big to be stunned, blinded or finished off in one go. */
	public static boolean isMassive(LivingEntity target) {
		return !(target instanceof Player) && target.getMaxHealth() >= 150;
	}

	/** End of the line of sight: the first solid block, a dome of energy seen from outside, or {@code range}. */
	public static Vec3 lookEnd(LivingEntity from, double range) {
		return rayEnd(from, from.getLookAngle(), range);
	}

	/** The same towards somewhere else than where they look. */
	public static Vec3 rayEnd(LivingEntity from, Vec3 way, double range) {
		Vec3 eye = from.getEyePosition();
		Vec3 end = eye.add(way.scale(range));
		HitResult hit = from.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, from));
		return EnergyDomes.clip(from.level(), eye, hit.getType() == HitResult.Type.MISS ? end : hit.getLocation());
	}

	/** The same for what goes through walls: only a dome of energy stops it. */
	public static Vec3 lookThrough(LivingEntity from, double range) {
		Vec3 eye = from.getEyePosition();
		return EnergyDomes.clip(from.level(), eye, eye.add(from.getLookAngle().scale(range)));
	}

	/** Everyone touched by a beam from the attacker's eyes to {@code end}, nearest first. */
	public static List<LivingEntity> alongBeam(LivingEntity attacker, Vec3 end, double width) {
		Vec3 eye = attacker.getEyePosition();
		if (attacker.level() instanceof ServerLevel level) EnergyDomes.burnt(level, eye, end);
		List<LivingEntity> out = new ArrayList<>();
		for (LivingEntity e : around(attacker, new AABB(eye, end).inflate(width + 1))) {
			AABB box = e.getBoundingBox().inflate(width);
			if (box.contains(eye) || box.clip(eye, end).isPresent()) out.add(e);
		}
		out.sort(Comparator.comparingDouble(e -> e.distanceToSqr(attacker)));
		return out;
	}

	/** Everyone in a cone in front of the attacker, in line of sight, nearest first. */
	public static List<LivingEntity> inCone(LivingEntity attacker, double range, double halfAngleDegrees) {
		double cos = Math.cos(Math.toRadians(halfAngleDegrees));
		Vec3 look = attacker.getLookAngle();
		List<LivingEntity> out = new ArrayList<>();
		for (LivingEntity e : around(attacker, attacker.getBoundingBox().inflate(range))) {
			Vec3 to = e.getBoundingBox().getCenter().subtract(attacker.getEyePosition());
			double distance = to.length();
			if (distance > range + e.getBbWidth()) continue;
			if (distance > 1.5 && to.scale(1 / distance).dot(look) < cos) continue;
			if (attacker.hasLineOfSight(e)) out.add(e);
		}
		out.sort(Comparator.comparingDouble(e -> e.distanceToSqr(attacker)));
		return out;
	}

	public static List<LivingEntity> inRadius(LivingEntity attacker, Vec3 center, double radius) {
		return around(attacker, AABB.ofSize(center, radius * 2, radius * 2, radius * 2)).stream()
				.filter(e -> e.getBoundingBox().getCenter().distanceTo(center) <= radius + e.getBbWidth())
				.sorted(Comparator.comparingDouble(e -> e.distanceToSqr(center)))
				.toList();
	}

	public static List<LivingEntity> around(Entity attacker, AABB box) {
		Level level = attacker.level();
		return level.getEntitiesOfClass(LivingEntity.class, box, e -> canHit(attacker, e));
	}

	/** Ring shockwave: damage fading with distance, thrown back and up. */
	public static void shockwave(LivingEntity attacker, DamageSource source, Vec3 center, double radius, float damage,
			double push, Consumer<LivingEntity> extra) {
		shockwave(attacker, source, center, radius, damage, push, extra, e -> false);
	}

	public static void shockwave(LivingEntity attacker, DamageSource source, Vec3 center, double radius, float damage,
			double push, Consumer<LivingEntity> extra, Predicate<LivingEntity> spare) {
		for (LivingEntity e : inRadius(attacker, center, radius)) {
			if (spare.test(e)) continue;
			double falloff = 1.0 - 0.6 * Math.min(1.0, Math.sqrt(e.distanceToSqr(center)) / radius);
			e.hurtServer((ServerLevel) attacker.level(), source, (float) (damage * falloff));
			knock(e, e.position().subtract(center), push * falloff, 0.45 * falloff + 0.15);
			extra.accept(e);
		}
	}

	/** Pushes an entity away horizontally along {@code direction}, with a vertical lift. */
	public static void knock(Entity target, Vec3 direction, double push, double lift) {
		Vec3 flat = new Vec3(direction.x, 0, direction.z);
		Vec3 out = flat.lengthSqr() < 1.0e-4 ? Vec3.ZERO : flat.normalize().scale(push);
		target.push(out.x, lift, out.z);
		target.syncVelocity = true; // also tells the player himself, who owns his own movement
	}

	/** Damage of a continuous beam: ignores the usual half second of invulnerability. */
	public static void burn(LivingEntity target, ServerLevel level, DamageSource source, float damage) {
		target.damageCooldownTime = 0;
		boolean before = burning;
		burning = true;
		try {
			target.hurtServer(level, source, damage);
		} finally {
			burning = before;
		}
	}

	/** While {@link #burn} strikes: the source may be that of a blow, but it is not what the player holds that does it. */
	public static boolean isBurning() {
		return burning;
	}
}
