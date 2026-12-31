package com.mcumod.core.entity;

import net.minecraft.sounds.SoundEvent;
import com.mcumod.core.abilities.hooks.TrajectorySolver;
import com.mcumod.core.combat.Combat;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A thrown hero weapon that comes back (vibranium shield, Mjolnir). Outbound: a gravity-less projectile that may
 * bounce to new targets or off walls. Then it homes back through walls to its thrower's hand. The thrown stack itself
 * is carried (enchantments, name...), and dropped on the spot if the thrower is gone.
 */
public abstract class ReturningWeapon extends ThrowableItemProjectile {

	private static final EntityDataAccessor<Boolean> RETURNING =
			SynchedEntityData.defineId(ReturningWeapon.class, EntityDataSerializers.BOOLEAN);

	private static final int MAX_RETURN_TICKS = 200;
	private static final double RETURN_SPEED = 1.4;
	private static final double CATCH_RADIUS = 1.6;
	private static final double BOUNCE_RANGE = 9.0;
	private static final int CHASES = 20;

	private final Set<UUID> alreadyHit = new HashSet<>();
	private int flightTicks;
	private int bounces;
	private float damage = 7f;
	/** Added to its strength at each bounce, as a share of it. */
	private float gain;
	/** Called back with enough strength to hit on the way. */
	private boolean cutting;
	/** Whom it goes to by itself, and nobody else until then; null for wherever it was thrown. */
	private LivingEntity quarry;
	private float harder;
	/** Of somebody who has another where that one comes from: never left lying about. */
	private boolean lent;
	/** Who sent it back to its owner, and how hard; null most of the time. */
	private LivingEntity sender;
	private float blow;

	protected ReturningWeapon(EntityType<? extends ReturningWeapon> type, Level level) {
		super(type, level);
	}

	protected ReturningWeapon(EntityType<? extends ReturningWeapon> type, ServerLevel level, LivingEntity owner, ItemStack stack) {
		super(type, owner, level, stack);
		lent = owner instanceof Thrower;
	}

	/** @param bounces extra targets or walls it may hit before coming back */
	public void configure(float damage, int bounces) {
		this.damage = damage;
		this.bounces = bounces;
	}

	/** Bounces to spare, whatever its owner knows. */
	public void atLeast(int bounces) {
		this.bounces = Math.max(this.bounces, bounces);
	}

	public void gainAtEachBounce(float share) {
		gain = share;
	}

	/** Whether it flies off a wall, rather than turning back there. */
	protected boolean glances() {
		return true;
	}

	/** Whether it goes through whoever it hits, and on. */
	protected boolean pierces() {
		return false;
	}

	/** Whether it strikes whoever it has not hit yet on its way back, without being called. */
	protected boolean cutsOnReturn() {
		return false;
	}

	/** What the blow is worth on this target. */
	protected float against(Entity target, float damage) {
		return damage;
	}

	/** Goes to that one by itself, and hits so many times harder. */
	public void seek(LivingEntity target, float harder) {
		quarry = target;
		this.harder = harder;
	}

	/** Turns to it little by little. It is given a while longer to get there. */
	private void chase() {
		if (!quarry.isAlive() || quarry.level() != level() || flightTicks > maxOutboundTicks() + CHASES) {
			quarry = null;
			return;
		}
		Vec3 to = quarry.getBoundingBox().getCenter().subtract(position()).normalize(), velocity = getDeltaMovement();
		double speed = Math.max(1.2, velocity.length());
		redirect(velocity.normalize().lerp(to, 0.4).normalize().scale(speed));
	}

	/** That one is not touched, not even on its way back. */
	public void spare(Entity friend) {
		alreadyHit.add(friend.getUUID());
	}

	protected abstract int maxOutboundTicks();

	protected abstract void onStrike(ServerLevel level, LivingEntity target);

	protected abstract void impactSound(boolean onEntity);

	protected SoundEvent catchSound() {
		return SoundEvents.TRIDENT_RETURN;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(RETURNING, false);
	}

	@Override
	protected double getDefaultGravity() {
		return 0.0;
	}

	public boolean isReturning() {
		return entityData.get(RETURNING);
	}

	@Override
	public void tick() {
		flightTicks++;
		if (!isReturning()) {
			if (quarry != null) chase();
			super.tick();
			if (!level().isClientSide() && !isRemoved() && quarry == null && flightTicks > maxOutboundTicks()) startReturn();
			return;
		}
		Entity owner = getOwner();
		if (!level().isClientSide() && owner instanceof Player player && player.isAlive() && player.level() != level()) {
			catchBy(player); // left through a portal or the Mirror Dimension: the weapon goes along
			return;
		}
		if (level() instanceof ServerLevel server
				&& (owner == null || !owner.isAlive() || owner.level() != level() || flightTicks > MAX_RETURN_TICKS)) {
			if (!lent) spawnAtLocation(server, getItem());
			discard();
			return;
		}
		if (owner == null) return;
		Vec3 target = owner.getEyePosition().subtract(0, 0.5, 0);
		Vec3 velocity = TrajectorySolver.homing(position(), target, RETURN_SPEED);
		setDeltaMovement(velocity);
		if (cutting && level() instanceof ServerLevel server) cut(server, owner, velocity);
		setPos(position().add(velocity));
		updateRotation();
		if (!level().isClientSide() && TrajectorySolver.reached(position(), target, CATCH_RADIUS)) catchBy(owner);
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return !isReturning() && super.canHitEntity(entity) && entity != getOwner() && !alreadyHit.contains(entity.getUUID()) && (quarry == null || quarry == entity)
				&& (!lent || getOwner() instanceof Thrower thrower && thrower.mayStrike(entity));
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		if (!(level() instanceof ServerLevel server)) return;
		Entity target = hit.getEntity();
		alreadyHit.add(target.getUUID());
		float sought = target == quarry ? harder : 1;
		if (target == quarry) {
			quarry.damageCooldownTime = 0; // what stunned them has just hurt them
			quarry = null;
		}
		target.hurtServer(server, damageSources().thrown(this, getOwner()), against(target, damage) * sought);
		target.push(getDeltaMovement().normalize().scale(0.5));
		if (target instanceof LivingEntity living) onStrike(server, living);
		impactSound(true);
		if (!pierces() && !bounceToNextTarget()) startReturn();
	}

	@Override
	protected void onHitBlock(BlockHitResult hit) {
		super.onHitBlock(hit);
		if (level().isClientSide()) return;
		quarry = null;
		impactSound(false);
		if (bounces <= 0 || !glances()) {
			startReturn();
			return;
		}
		if (bounceToNextTarget()) return;
		bounces--;
		damage *= 1 + gain;
		flightTicks = Math.max(0, flightTicks - 6);
		Vec3 normal = Vec3.atLowerCornerOf(hit.getDirection().getUnitVec3i());
		redirect(TrajectorySolver.reflect(getDeltaMovement(), normal));
	}

	/** Ricochet towards the nearest visible enemy that was not hit yet. */
	private boolean bounceToNextTarget() {
		if (bounces <= 0 || !(getOwner() instanceof LivingEntity owner)) return false;
		List<LivingEntity> near = Combat.inRadius(owner, position(), BOUNCE_RANGE);
		for (LivingEntity next : near) {
			if (alreadyHit.contains(next.getUUID()) || !(next instanceof net.minecraft.world.entity.monster.Enemy)
					|| !next.hasLineOfSight(this)) continue;
			bounces--;
			damage *= 1 + gain;
			flightTicks = 0;
			Vec3 to = next.getBoundingBox().getCenter().subtract(position()).normalize();
			redirect(to.scale(Math.max(1.2, getDeltaMovement().length())));
			return true;
		}
		return false;
	}

	private void redirect(Vec3 velocity) {
		setDeltaMovement(velocity);
		needsSync = true;
	}

	/** Called back by its owner: from here, straight to their hand. */
	public void comeBack() {
		startReturn();
	}

	/** The same, but hitting whoever stands on the way, those it has already hit too. */
	public void cutBack(float strength) {
		if (isReturning()) return;
		damage *= strength;
		alreadyHit.clear();
		cutting = true;
		startReturn();
	}

	private void cut(ServerLevel server, Entity owner, Vec3 velocity) {
		for (LivingEntity e : Combat.around(owner, getBoundingBox().expandTowards(velocity).inflate(0.5))) {
			if (!alreadyHit.add(e.getUUID())) continue;
			e.hurtServer(server, damageSources().thrown(this, owner), against(e, damage));
			Combat.knock(e, velocity, 0.6, 0.2);
			onStrike(server, e);
			impactSound(true);
		}
	}

	/** Caught by somebody it was thrown at, and thrown back: whoever threw it feels it in their hand. */
	public void sentBack(LivingEntity by, float blow) {
		if (isReturning()) return;
		sender = by;
		this.blow = blow;
		startReturn();
	}

	private void startReturn() {
		if (isReturning()) return;
		if (cutsOnReturn()) cutting = true;
		entityData.set(RETURNING, true);
		noPhysics = true;
		flightTicks = 0;
	}

	private void catchBy(Entity owner) {
		if (sender != null && level() instanceof ServerLevel server && owner instanceof LivingEntity thrower && Combat.canHit(sender, thrower)) {
			if (thrower.hurtServer(server, damageSources().thrown(this, sender), blow)) Combat.knock(thrower, getDeltaMovement(), 0.8, 0.25);
		}
		ItemStack stack = getItem();
		if (owner instanceof Player player) {
			if (player.getMainHandItem().isEmpty()) {
				player.setItemInHand(InteractionHand.MAIN_HAND, stack);
			} else if (player.getOffhandItem().isEmpty()) {
				player.setItemInHand(InteractionHand.OFF_HAND, stack);
			} else if (!player.getInventory().add(stack)) {
				player.spawnAtLocation((ServerLevel) level(), stack);
			}
			player.level().playSound(null, player.blockPosition(), catchSound(), SoundSource.PLAYERS, 1.0f, catchSound() == SoundEvents.TRIDENT_RETURN ? 1.2f : 1f);
		} else if (owner instanceof Thrower thrower) {
			thrower.caught();
		} else if (level() instanceof ServerLevel server) {
			spawnAtLocation(server, stack);
		}
		discard();
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("returning", isReturning());
		output.putBoolean("lent", lent);
	}

	/** A reloaded weapon always comes back: its bounce state is not saved. */
	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		if (input.getBooleanOr("returning", false)) startReturn();
		lent = input.getBooleanOr("lent", false);
	}
}
