package com.mcumod.phases.outriders.entity;

import com.mcumod.core.entity.ReturningWeapon;
import com.mcumod.phases.outriders.OutriderItems;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Proxima's spear in flight: through everybody in its way, up to the first wall, then back to the hand. */
public class ThrownSpear extends ReturningWeapon {

	public ThrownSpear(EntityType<? extends ThrownSpear> type, Level level) {
		super(type, level);
	}

	public ThrownSpear(ServerLevel level, LivingEntity owner, ItemStack spear) {
		super(OutriderEntities.THROWN_SPEAR, level, owner, spear);
	}

	@Override
	protected Item getDefaultItem() {
		return OutriderItems.SPEAR;
	}

	@Override
	protected int maxOutboundTicks() {
		return 14;
	}

	@Override
	protected boolean glances() {
		return false;
	}

	@Override
	protected boolean pierces() {
		return true;
	}

	/** It is so fast that it could go past the second of two who stand close to each other. */
	@Override
	public void tick() {
		if (!isReturning() && level() instanceof ServerLevel level) {
			Vec3 here = position(), next = here.add(getDeltaMovement());
			List<Entity> way = level.getEntities(this, getBoundingBox().expandTowards(getDeltaMovement()).inflate(0.5), this::canHitEntity).stream()
					.filter(e -> e.getBoundingBox().inflate(0.45).clip(here, next).isPresent() || e.getBoundingBox().inflate(0.45).contains(here)).sorted(Comparator.comparingDouble(e -> e.distanceToSqr(here))).toList();
			for (Entity e : way) if (e instanceof LivingEntity one && one.hasLineOfSight(this)) onHitEntity(new EntityHitResult(e));
		}
		super.tick();
	}

	@Override
	protected void onStrike(ServerLevel level, LivingEntity target) {
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY(0.6), target.getZ(), 14, 0.2, 0.3, 0.2, 0.25);
	}

	@Override
	protected void impactSound(boolean onEntity) {
		playSound(onEntity ? SoundEvents.TRIDENT_HIT : SoundEvents.TRIDENT_HIT_GROUND, 1f, onEntity ? 1.3f : 1.1f);
	}
}
