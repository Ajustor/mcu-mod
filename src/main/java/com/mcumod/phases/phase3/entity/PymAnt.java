package com.mcumod.phases.phase3.entity;

import com.mcumod.core.combat.Combat;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** An ant that answers Ant-Man's helmet, grown to the size of a cat. Follows, bites whatever its friend fights, goes home after a while. */
public class PymAnt extends PathfinderMob implements OwnableEntity {

	private static final int LIFETIME = 900;

	private EntityReference<LivingEntity> owner;

	public PymAnt(EntityType<? extends PymAnt> type, Level level) {
		super(type, level);
	}

	public PymAnt(ServerLevel level, Player owner, float damage) {
		this(Phase3Entities.PYM_ANT, level);
		this.owner = EntityReference.of(owner);
		getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(damage);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 10).add(Attributes.MOVEMENT_SPEED, 0.38)
				.add(Attributes.ATTACK_DAMAGE, 3).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.2, true));
	}

	@Override
	public EntityReference<LivingEntity> getOwnerReference() {
		return owner;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		LivingEntity friend = getOwner();
		if (tickCount > LIFETIME || friend == null || !friend.isAlive() || friend.level() != level) {
			leave();
			return;
		}
		if (getTarget() != null && !Combat.canHit(friend, getTarget())) setTarget(null);
		if (getTarget() == null && tickCount % 5 == 0) {
			for (LivingEntity foe : new LivingEntity[]{friend.getLastHurtMob(), friend.getLastHurtByMob()}) {
				if (foe != null && foe.distanceTo(friend) < 24 && Combat.canHit(friend, foe)) setTarget(foe);
			}
		}
		if (getTarget() != null) return;
		double away = distanceTo(friend);
		if (away > 20) snapTo(friend.position(), getYRot(), 0f);
		else if (away > 3.5 && tickCount % 10 == getId() % 10) getNavigation().moveTo(friend, 1.1);
	}

	/** Its friend's blows go past it. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return source.getEntity() != getOwner() && super.hurtServer(level, source, damage);
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	/** Small again, and gone between two stones. */
	public void leave() {
		if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.2, getZ(), 5, 0.2, 0.1, 0.2, 0.01);
		discard();
	}
}
