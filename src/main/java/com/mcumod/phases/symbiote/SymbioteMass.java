package com.mcumod.phases.symbiote;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A symbiote without anybody: it lies still until somebody comes near who has none, then jumps on them. Only fire hurts it. */
public class SymbioteMass extends Mob {

	/** From how far it feels somebody come. */
	public static final double SEES = 5;
	private static final double TOUCHES = 1.4;
	private int rest;

	public SymbioteMass(EntityType<? extends SymbioteMass> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 10).add(Attributes.KNOCKBACK_RESISTANCE, 1);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		if (rest > 0) rest--;
		ServerPlayer host = level.getNearestPlayer(getX(), getY(), getZ(), SEES, one -> one instanceof Player p && !p.isSpectator() && !p.isCreative() && !Symbiote.lives(p)) instanceof ServerPlayer one ? one : null;
		if (host == null) return;
		if (distanceTo(host) < TOUCHES && Symbiote.join(host)) {
			level.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.3, getZ(), 14, 0.3, 0.3, 0.3, 0.02);
			discard();
			return;
		}
		if (rest > 0 || !onGround() || !hasLineOfSight(host)) return;
		Vec3 to = host.position().subtract(position());
		setDeltaMovement(to.x * 0.2, 0.36, to.z * 0.2);
		rest = 16;
		playSound(SoundEvents.SLIME_JUMP, 0.8f, 0.5f);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) && super.hurtServer(level, source, amount);
	}
}
