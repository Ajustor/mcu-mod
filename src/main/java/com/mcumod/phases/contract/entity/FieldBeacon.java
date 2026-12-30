package com.mcumod.phases.contract.entity;

import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.SideRules;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.entity.Trooper;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** A field transmitter on its tripod: a position to hold. Alive only so that it may be aimed at; nothing but the other side harms it. */
public class FieldBeacon extends LivingEntity {

	private static final EntityDataAccessor<Integer> HOLDER = SynchedEntityData.defineId(FieldBeacon.class, EntityDataSerializers.INT);

	public FieldBeacon(EntityType<? extends FieldBeacon> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		return LivingEntity.createLivingAttributes().add(Attributes.MAX_HEALTH, 300).add(Attributes.KNOCKBACK_RESISTANCE, 1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(HOLDER, Side.FREE.ordinal());
	}

	/** Who holds the position. */
	public Side holder() {
		return Side.values()[Math.clamp(entityData.get(HOLDER), 0, Side.values().length - 1)];
	}

	public void holder(Side side) {
		entityData.set(HOLDER, side.ordinal());
	}

	/** Whether whatever that one does may break it. */
	private boolean isHarmedBy(Entity one) {
		if (one instanceof Trooper trooper) return trooper.side() != holder();
		return one instanceof Player player && SideRules.areFoes(holder(), Sides.side(player));
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !isHarmedBy(source.getEntity())) return false;
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt) level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(0.6), getZ(), 6, 0.25, 0.4, 0.25, 0.1);
		return hurt;
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(0.5), getZ(), 30, 0.3, 0.6, 0.3, 0.03);
	}

	/** It stands where it was put. */
	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity other) {
	}

	/** Nor does a blast move it, whoever it comes from. */
	@Override
	public void push(double x, double y, double z) {
	}

	@Override
	public boolean canBeAffected(MobEffectInstance effect) {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean passenger) {
		return false;
	}

	@Override
	public HumanoidArm getMainArm() {
		return HumanoidArm.RIGHT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.IRON_GOLEM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.BEACON_DEACTIVATE;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		holder(Side.of(input.getStringOr("holder", "")));
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putString("holder", holder().id());
	}
}
