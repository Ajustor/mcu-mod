package com.mcumod.phases.phase1.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.phase1.ability.HulkAbilities;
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

/** A piece of ground the Hulk throws. No block is missing where it came from, none is hit where it falls. */
public class HulkRock extends ThrowableItemProjectile {

	private static final int LIFETIME = 100;
	private static final double BLAST = 3.5;
	private float damage;

	public HulkRock(EntityType<? extends HulkRock> type, Level level) {
		super(type, level);
	}

	/** @param damage already raised by the skills of its owner */
	public HulkRock(ServerLevel level, LivingEntity owner, float damage) {
		super(Phase1Entities.HULK_ROCK, owner, level, new ItemStack(Items.COBBLESTONE));
		this.damage = damage;
	}

	@Override
	protected Item getDefaultItem() {
		return Items.COBBLESTONE;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.05;
	}

	@Override
	public void tick() {
		if (level() instanceof ServerLevel && tickCount > LIFETIME) {
			discard();
			return;
		}
		super.tick();
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return super.canHitEntity(entity) && Combat.canHit(getOwner(), entity);
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (!(level() instanceof ServerLevel server) || isRemoved()) return;
		if (getOwner() instanceof LivingEntity owner) {
			for (LivingEntity e : Combat.inRadius(owner, position(), BLAST)) {
				Combat.burn(e, server, damageSources().thrown(this, owner), e instanceof Player ? damage * HulkAbilities.PLAYERS : damage);
				Combat.knock(e, e.position().subtract(position()), 0.9, 0.35);
			}
		}
		server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.3, getZ(), 3, 0.8, 0.3, 0.8, 0);
		server.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.2, getZ(), 8, 1, 0.2, 1, 0.01);
		playSound(SoundEvents.DEEPSLATE_BREAK, 1.8f, 0.5f);
		discard();
	}
}
