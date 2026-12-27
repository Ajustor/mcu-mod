package com.mcumod.phases.invasion.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A length of the {@link Leviathan}: nothing to see, only somewhere to hit it. Living, as every power of the mod looks for the living. Never saved. */
public class LeviathanPart extends LivingEntity {

	private Leviathan whole;

	public LeviathanPart(EntityType<? extends LeviathanPart> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	void of(Leviathan whole) {
		this.whole = whole;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (whole == null || !whole.isAlive()) return false;
		// Beams clear the respite of what they touch, to burn at every tick.
		boolean hurt = whole.hurtPart(level, source, amount, damageCooldownTime == 0);
		damageCooldownTime = 20;
		return hurt;
	}

	@Override
	public void tick() {
		noPhysics = true;
		super.tick();
		if (!level().isClientSide() && (whole == null || whole.isRemoved())) discard();
	}

	@Override
	protected boolean considersEntityAsAlly(Entity other) {
		return whole != null ? other == whole || whole.isAlliedTo(other) : Invader.isOne(other);
	}

	@Override
	public void travel(Vec3 input) {
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void pushEntities() {
	}

	@Override
	public void push(double x, double y, double z) {
	}

	@Override
	public boolean isInWall() {
		return false;
	}

	@Override
	public boolean canBeAffected(MobEffectInstance effect) {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public HumanoidArm getMainArm() {
		return HumanoidArm.RIGHT;
	}
}
