package com.mcumod.phases.phase3.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase3.ability.AntAbilities;
import com.mcumod.phases.phase3.ability.PymSize;
import com.mcumod.phases.phase3.item.Phase3Items;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/** A throwing disc with a drop of Pym particles: blue to shrink, red to grow. */
public class PymDisc extends ThrowableItemProjectile {

	private static final int TICKS = 200;

	public PymDisc(EntityType<? extends PymDisc> type, Level level) {
		super(type, level);
	}

	public PymDisc(ServerLevel level, LivingEntity owner, boolean red) {
		super(Phase3Entities.PYM_DISC, owner, level, new ItemStack(red ? Phase3Items.RED_DISC : Phase3Items.BLUE_DISC));
	}

	private boolean red() {
		return getItem().is(Phase3Items.RED_DISC);
	}

	private int colour() {
		return red() ? 0xFF3B2E : 0x3FA9FF;
	}

	@Override
	protected Item getDefaultItem() {
		return Phase3Items.BLUE_DISC;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.015;
	}

	@Override
	public void tick() {
		if (level().isClientSide()) level().addParticle(new DustParticleOptions(colour(), 0.7f), getX(), getY() + 0.1, getZ(), 0, 0, 0);
		super.tick();
	}

	/** Those a red disc helps. */
	private boolean friend(Entity entity) {
		return entity instanceof LivingEntity living && living.isAlive() && entity != getOwner() && !entity.isSpectator()
				&& (entity instanceof Animal || !Combat.canHit(getOwner(), entity));
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return super.canHitEntity(entity) && (Combat.canHit(getOwner(), entity) || red() && friend(entity));
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (!(level() instanceof ServerLevel server) || isRemoved()) return;
		Entity target = hit instanceof net.minecraft.world.phys.EntityHitResult e ? e.getEntity() : null;
		if (!red()) {
			if (target instanceof LivingEntity living && !living.is(ConventionalEntityTypeTags.BOSSES)) {
				PymSize.hit(living, 0.25, TICKS);
				if (getOwner() instanceof ServerPlayer owner) living.hurtServer(server, damageSources().thrown(this, owner), 1f);
			}
		} else if (friend(target)) {
			PymSize.hit((LivingEntity) target, 2, TICKS * 2);
		} else if (getOwner() instanceof ServerPlayer owner) {
			// Whatever dust it lands on becomes boulders for an instant.
			Combat.shockwave(owner, damageSources().thrown(this, owner), hit.getLocation(), 3.5, HeroPowers.damage(owner, AntAbilities.PATH, 8f), 1.1, e -> { });
			server.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 3, 0.6, 0.6, 0.6, 0);
			playSound(SoundEvents.MACE_SMASH_GROUND, 1f, 0.8f);
		}
		server.sendParticles(new DustParticleOptions(colour(), 1.3f), getX(), getY() + 0.2, getZ(), 40, 0.5, 0.6, 0.5, 0);
		playSound(red() ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, 0.9f, 1.8f);
		discard();
	}
}
