package com.mcumod.phases.phase3.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.EnergyBolt;
import com.mcumod.phases.story.entity.ShootGoal;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * One of a troop. With a rifle, they stop to aim for all to see and shoot at where one was a moment before, and shove away whoever comes too close; with a blade,
 * they press. Both are seen coming, and missed by whoever steps aside.
 */
public abstract class OutworldSoldier extends Outworlder {

	/** How a rifle is used: the aim, the rest after it, and from how far. */
	public record Rifle(Barrel barrel, int sign, int rest, double range, double speed, float damage, int colour) {
	}

	private Goal shoots, strikes;

	protected OutworldSoldier(EntityType<? extends OutworldSoldier> type, Level level) {
		super(type, level);
		if (level.isClientSide()) return;
		targetSelector.addGoal(1, new HurtByTargetGoal(this, OutworldSoldier.class));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false, (one, at) -> one instanceof Player player && Stories.takesPart(player) && wants(one)));
		ready();
	}

	/** What they shoot with; null for a blade. Say {@link #ready} when it changes. */
	protected abstract Rifle rifle();

	/** What a blow with the blade takes, and one with the butt of the rifle. */
	protected abstract float blow(boolean rifle);

	/** Whether somebody is any of their business. */
	protected boolean wants(LivingEntity one) {
		return true;
	}

	/** They fight with what they have in hand now. */
	protected final void ready() {
		if (level().isClientSide()) return;
		if (shoots != null) goalSelector.removeGoal(shoots);
		if (strikes != null) goalSelector.removeGoal(strikes);
		Rifle rifle = rifle();
		shoots = rifle == null ? null : new ShootGoal(this, AIM, rifle.sign, rifle.rest, rifle.speed, rifle.range);
		strikes = new StrikeGoal(this, rifle != null);
		goalSelector.addGoal(2, strikes);
		if (shoots != null) goalSelector.addGoal(3, shoots);
	}

	@Override
	public boolean canAttack(LivingEntity target) {
		return super.canAttack(target) && wants(target);
	}

	@Override
	public Vec3 muzzle() {
		Rifle rifle = rifle();
		return rifle == null ? super.muzzle() : rifle.barrel.end(position(), yBodyRot, yHeadRot, getXRot());
	}

	@Override
	protected void shoot(LivingEntity target, Vec3 at) {
		Rifle rifle = rifle();
		if (rifle == null || !(level() instanceof ServerLevel level)) return;
		Vec3 from = muzzle(), eye = getEyePosition();
		// Close to a wall the barrel goes through it: what comes out of it does not.
		if (level.clip(new ClipContext(eye, from, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) from = eye;
		EnergyBolt.fire(level, this, from, at, 1.5, rifle.damage, 0, rifle.colour);
		playSound(shot(), 1f, 0.8f + random.nextFloat() * 0.15f);
	}

	protected SoundEvent shot() {
		return SoundEvents.BLAZE_SHOOT;
	}

	/** In front of them, in reach: behind their back one is safe. */
	void strike(double reach, boolean rifle) {
		if (!(level() instanceof ServerLevel level)) return;
		playSound(rifle ? SoundEvents.PLAYER_ATTACK_KNOCKBACK : SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.9f);
		Vec3 look = Vec3.directionFromRotation(0, yBodyRot);
		for (LivingEntity one : Combat.around(this, getBoundingBox().inflate(reach, 0.6, reach))) {
			Vec3 to = one.position().subtract(position()).multiply(1, 0, 1);
			if (!StrikeGoal.lands(to.length() - one.getBbWidth() / 2, to.normalize().dot(look), reach)) continue;
			if (one.hurtServer(level, damageSources().mobAttack(this), blow(rifle))) Combat.knock(one, to, rifle ? 0.7 : 0.3, 0.15);
		}
	}
}
