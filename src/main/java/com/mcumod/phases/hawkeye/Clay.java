package com.mcumod.phases.hawkeye;

import com.mcumod.phases.story.Stories;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;

/** A target Hawkeye throws in the air. Only what is shot at it breaks it; it hurts nobody, and counts for whoever shot. */
public class Clay extends ThrowableItemProjectile {

	/** What the missions call it. */
	public static final String ID = "mcu:clay_target";
	private static final int LIFE = 160;

	public Clay(EntityType<? extends Clay> type, Level level) {
		super(type, level);
	}

	Clay(ServerLevel level, double x, double y, double z) {
		super(HawkeyeModule.CLAY, x, y, z, level, new ItemStack(Items.TARGET));
	}

	/** One more, up and away from there. */
	public static void launch(ServerLevel level, Entity from) {
		Clay one = new Clay(level, from.getX(), from.getEyeY() + 0.4, from.getZ());
		double way = level.getRandom().nextDouble() * Math.PI * 2;
		one.shoot(Math.cos(way) * 0.3, 1, Math.sin(way) * 0.3, 0.72f, 0);
		level.addFreshEntity(one);
		level.playSound(null, from.blockPosition(), SoundEvents.CROSSBOW_SHOOT, from.getSoundSource(), 0.8f, 0.7f);
	}

	@Override
	protected Item getDefaultItem() {
		return Items.TARGET;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.018;
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide() && tickCount > LIFE) discard();
	}

	@Override
	public boolean isPickable() {
		return !isRemoved();
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return false;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (isRemoved() || !(source.getDirectEntity() instanceof Projectile)) return false;
		if (source.getEntity() instanceof ServerPlayer archer) Stories.used(archer, ID);
		shatter(level);
		return true;
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (level() instanceof ServerLevel level && !isRemoved()) shatter(level);
	}

	private void shatter(ServerLevel level) {
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.TARGET.defaultBlockState()), getX(), getY(), getZ(), 24, 0.2, 0.2, 0.2, 0.1);
		playSound(SoundEvents.DECORATED_POT_SHATTER, 1f, 1.3f);
		discard();
	}
}
