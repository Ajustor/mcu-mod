package com.mcumod.phases.phase1.entity;

import com.mcumod.core.combat.Combat;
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

/** The single, unguided shots of the suits: rocket, wrist missile, grenade, bunker buster. Never damages blocks. */
public class HeavyMissile extends ThrowableItemProjectile {

	/**
	 * @param players share of the damage dealt to players
	 * @param walls   ticks it can spend inside blocks, 0 to go off on the first one
	 */
	public enum Kind {
		ROCKET(Items.FIREWORK_ROCKET, 14f, 0.5f, 3.0, 0),
		WRIST(Items.FIREWORK_ROCKET, 22f, 0.3f, 2.5, 0),
		GRENADE(Items.FIRE_CHARGE, 10f, 0.25f, 3.0, 0),
		BUSTER(Items.FIREWORK_ROCKET, 26f, 0.25f, 3.0, 5),
		/** Of the War Machine. */
		EX_WIFE(Items.FIREWORK_ROCKET, 34f, 0.2f, 3.5, 6),
		/** The same, the day it does not work. */
		DUD(Items.IRON_NUGGET, 1f, 1f, 0, 0);

		private final Item look;
		public final float damage;
		private final float players;
		private final double blast;
		private final int walls;

		Kind(Item look, float damage, float players, double blast, int walls) {
			this.look = look;
			this.damage = damage;
			this.players = players;
			this.blast = blast;
			this.walls = walls;
		}
	}

	private static final int LIFETIME = 60;

	private Kind kind = Kind.ROCKET;
	private float damage;
	private int buried;

	public HeavyMissile(EntityType<? extends HeavyMissile> type, Level level) {
		super(type, level);
	}

	/** @param damage already raised by the skills of its owner */
	public HeavyMissile(ServerLevel level, LivingEntity owner, Kind kind, float damage) {
		super(Phase1Entities.HEAVY_MISSILE, owner, level, new ItemStack(kind.look));
		this.kind = kind;
		this.damage = damage;
	}

	@Override
	protected Item getDefaultItem() {
		return Items.FIREWORK_ROCKET;
	}

	/** The item is what both sides know of it. */
	@Override
	protected double getDefaultGravity() {
		return getItem().is(Items.FIRE_CHARGE) || getItem().is(Items.IRON_NUGGET) ? 0.05 : 0.0;
	}

	@Override
	public void tick() {
		if (level() instanceof ServerLevel server) {
			if (tickCount > LIFETIME) {
				explode(server);
				return;
			}
			if (kind.walls > 0) {
				bore(server);
				return;
			}
		} else {
			if (tickCount > 1) { // not in the shooter's eyes
				level().addParticle(ParticleTypes.SMOKE, getX(), getY(), getZ(), 0, 0, 0);
				level().addParticle(ParticleTypes.SMALL_FLAME, getX(), getY(), getZ(), 0, 0, 0);
			}
		}
		super.tick();
	}

	/** Straight through walls, a few blocks of them, until it finds somebody. */
	private void bore(ServerLevel server) {
		Vec3 step = getDeltaMovement();
		boolean inside = !server.noCollision(this, getBoundingBox());
		if (inside) {
			server.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY(), getZ(), 3, 0.2, 0.2, 0.2, 0.01);
			if (++buried > kind.walls) {
				explode(server);
				return;
			}
		}
		boolean met = getOwner() != null && !Combat.around(getOwner(), getBoundingBox().expandTowards(step).inflate(0.3)).isEmpty();
		setPos(position().add(step));
		needsSync = true;
		server.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 2, 0.05, 0.05, 0.05, 0);
		if (met) explode(server);
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return super.canHitEntity(entity) && Combat.canHit(getOwner(), entity);
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (level() instanceof ServerLevel server && !isRemoved()) explode(server);
	}

	private void explode(ServerLevel server) {
		if (kind == Kind.DUD) {
			server.sendParticles(ParticleTypes.SMOKE, getX(), getY(), getZ(), 6, 0.1, 0.1, 0.1, 0.01);
			playSound(SoundEvents.ANVIL_LAND, 0.4f, 1.9f);
			discard();
			return;
		}
		if (getOwner() instanceof LivingEntity owner) {
			for (LivingEntity e : Combat.inRadius(owner, position(), kind.blast)) {
				Combat.burn(e, server, damageSources().thrown(this, owner), e instanceof Player ? damage * kind.players : damage);
				Combat.knock(e, e.position().subtract(position()), 0.5, 0.25);
			}
		}
		server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 4, kind.blast * 0.3, 0.3, kind.blast * 0.3, 0);
		playSound(SoundEvents.GENERIC_EXPLODE.value(), 1f, 1.2f);
		discard();
	}
}
