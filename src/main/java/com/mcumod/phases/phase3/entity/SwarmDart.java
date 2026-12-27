package com.mcumod.phases.phase3.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.phase1.ability.SuitWeapons;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** One of the darts of the Mark 45: spreads out, then goes for the target it was given and for nobody else. No blast. */
public class SwarmDart extends ThrowableItemProjectile {

	private static final int LIFETIME = 70;
	private static final double SPEED = 1.25;

	private UUID target;
	private float damage, players;

	public SwarmDart(EntityType<? extends SwarmDart> type, Level level) {
		super(type, level);
	}

	public SwarmDart(ServerLevel level, LivingEntity owner, LivingEntity target, float damage, float players) {
		super(Phase3Entities.SWARM_DART, owner, level, new ItemStack(Items.FIREWORK_ROCKET));
		this.target = target.getUUID();
		this.damage = damage;
		this.players = players;
	}

	@Override
	protected Item getDefaultItem() {
		return Items.FIREWORK_ROCKET;
	}

	@Override
	protected double getDefaultGravity() {
		return 0;
	}

	@Override
	public void tick() {
		if (level() instanceof ServerLevel server) {
			if (tickCount > LIFETIME) {
				burst(server);
				return;
			}
			Entity goal = target == null ? null : server.getEntity(target);
			if (goal != null && SuitWeapons.isCovered(goal)) target = null; // flares: straight on from here
			else if (goal != null && goal.isAlive() && tickCount > 5) {
				Vec3 wanted = goal.getBoundingBox().getCenter().subtract(position()).normalize().scale(SPEED);
				setDeltaMovement(getDeltaMovement().lerp(wanted, Math.min(1, 0.2 + tickCount * 0.02)));
				needsSync = true;
			}
		} else {
			level().addParticle(new DustParticleOptions(0xFFC46A, 0.5f), getX(), getY(), getZ(), 0, 0, 0);
			if (tickCount % 2 == 0) level().addParticle(ParticleTypes.SMALL_FLAME, getX(), getY(), getZ(), 0, 0, 0);
		}
		super.tick();
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return super.canHitEntity(entity) && Combat.canHit(getOwner(), entity) && (target == null || entity.getUUID().equals(target));
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (!(level() instanceof ServerLevel server) || isRemoved()) return;
		if (hit instanceof EntityHitResult e && e.getEntity() instanceof LivingEntity living && getOwner() instanceof LivingEntity owner) {
			Combat.burn(living, server, damageSources().thrown(this, owner), living instanceof Player ? damage * players : damage);
		}
		burst(server);
	}

	private void burst(ServerLevel server) {
		server.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 8, 0.1, 0.1, 0.1, 0.25);
		server.sendParticles(ParticleTypes.SMOKE, getX(), getY(), getZ(), 3, 0.05, 0.05, 0.05, 0.02);
		playSound(SoundEvents.FIREWORK_ROCKET_BLAST, 0.5f, 1.6f);
		discard();
	}
}
