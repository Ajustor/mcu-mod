package com.mcumod.phases.phase1.entity;

import com.mcumod.core.combat.Combat;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Shoulder micro-missile (Mark III): climbs for an instant, then homes on its target. Never damages blocks. */
public class MicroMissile extends ThrowableItemProjectile {

	private static final int LIFETIME = 60;
	private static final double SPEED = 1.1;
	private static final double BLAST_RADIUS = 2.0;
	/** The whole salvo homes on a lone player: at full strength it would kill them outright. A quarter leaves half their hearts. */
	private static final float AGAINST_PLAYERS = 0.25f;

	private UUID target;
	private float damage = 5f, players = AGAINST_PLAYERS;
	/** Goes past everybody else. */
	private boolean sure;

	public MicroMissile(EntityType<? extends MicroMissile> type, Level level) {
		super(type, level);
	}

	public MicroMissile(ServerLevel level, LivingEntity owner, Entity target, float damage) {
		super(Phase1Entities.MICRO_MISSILE, owner, level, new ItemStack(Items.FIREWORK_ROCKET));
		this.target = target == null ? null : target.getUUID();
		this.damage = damage;
	}

	/** One of a barrage: it hits whom it was locked on, not whoever stands in its way. @param players share of its damage left against a player */
	public MicroMissile locked(float players) {
		sure = true;
		this.players = players;
		return this;
	}

	/** Flares: it goes straight on from here. */
	public void loseTarget(Entity hidden) {
		if (hidden.getUUID().equals(target)) target = null;
	}

	@Override
	protected Item getDefaultItem() {
		return Items.FIREWORK_ROCKET;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.0;
	}

	@Override
	public void tick() {
		if (level() instanceof ServerLevel server) {
			if (tickCount > LIFETIME) {
				explode(server);
				return;
			}
			Entity goal = target == null ? null : server.getEntity(target);
			if (goal != null && goal.isAlive() && tickCount > 4) {
				Vec3 wanted = goal.getBoundingBox().getCenter().subtract(position()).normalize().scale(SPEED);
				setDeltaMovement(getDeltaMovement().lerp(wanted, 0.35));
				needsSync = true;
			}
		} else {
			level().addParticle(ParticleTypes.SMOKE, getX(), getY(), getZ(), 0, 0, 0);
			level().addParticle(ParticleTypes.SMALL_FLAME, getX(), getY(), getZ(), 0, 0, 0);
		}
		super.tick();
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		if (sure && target != null && !entity.getUUID().equals(target) && level() instanceof ServerLevel server && server.getEntity(target) instanceof LivingEntity goal && goal.isAlive()) return false;
		return super.canHitEntity(entity) && Combat.canHit(getOwner(), entity);
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (level() instanceof ServerLevel server && !isRemoved()) explode(server);
	}

	private void explode(ServerLevel server) {
		if (getOwner() instanceof LivingEntity owner) {
			for (LivingEntity e : Combat.inRadius(owner, position(), BLAST_RADIUS)) {
				Combat.burn(e, server, damageSources().thrown(this, owner), e instanceof Player ? damage * players : damage);
			}
		}
		server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
		playSound(SoundEvents.FIREWORK_ROCKET_BLAST, 1.2f, 0.7f);
		discard();
	}
}
