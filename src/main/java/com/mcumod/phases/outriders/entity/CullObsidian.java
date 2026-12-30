package com.mcumod.phases.outriders.entity;

import com.mcumod.core.combat.Combat;
import java.util.List;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Cull Obsidian: twice as tall as anybody. He strikes the ground, sweeps in front of him, and hurls his hammer at the end of its chain. */
public class CullObsidian extends Lieutenant {

	public static final int SLAM = 90, HURL = 91, SWEEP = 92;
	public static final int SLAM_LASTS = 24, SWEEP_LASTS = 16, HURL_LASTS = 2 * OutriderNumbers.CHAIN_OUT + 12;
	private static final int EMBER = 0xFF8A3D;

	/** His blow is for somebody above him: he jumps to them first. */
	private boolean up;

	public CullObsidian(EntityType<? extends CullObsidian> type, Level level) {
		super(type, level, BossEvent.BossBarColor.YELLOW);
	}

	static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, OutriderNumbers.GIANT).add(Attributes.ARMOR, 9).add(Attributes.MOVEMENT_SPEED, 0.27)
				.add(Attributes.ATTACK_DAMAGE, OutriderNumbers.SWEEP).add(Attributes.FOLLOW_RANGE, 64).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.STEP_HEIGHT, 1.6);
	}

	@Override
	protected String alerts() {
		return "cull_obsidian";
	}

	@Override
	protected int light() {
		return EMBER;
	}

	@Override
	protected double healthFor(int players) {
		return OutriderNumbers.health(OutriderNumbers.GIANT, players);
	}

	@Override
	protected int restNow() {
		return second ? 26 : 40;
	}

	/** Where the chain begins. */
	public Vec3 grip() {
		double yaw = Math.toRadians(yBodyRot);
		return position().add(-Math.sin(yaw) * 1.1 - Math.cos(yaw) * 0.9, getBbHeight() * 0.5, Math.cos(yaw) * 1.1 - Math.sin(yaw) * 0.9);
	}

	@Override
	protected void strike(double away) {
		double over = getTarget() == null ? 0 : getTarget().getY() - getY();
		up = OutriderNumbers.jumps(away, over);
		int next = OutriderNumbers.giant(before, away, over, random.nextDouble());
		begin(next);
		playSound(next == SLAM ? SoundEvents.RAVAGER_ROAR : SoundEvents.HOGLIN_ANGRY, 1.4f, next == HURL ? 0.5f : 0.6f);
	}

	@Override
	protected void fight(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		switch (action()) {
			case SLAM -> {
				if (up) rise(level, target);
				else slam(level, target);
			}
			case SWEEP -> sweep(level, target);
			case HURL -> hurl(level, target);
			case JUMP -> jump(level);
			default -> end();
		}
	}

	/** Where the head of the hammer comes down. */
	private Vec3 ahead() {
		Vec3 way = Vec3.directionFromRotation(0, getYRot());
		return position().add(way.x * 2.4, 0, way.z * 2.4);
	}

	/** The same sign and the same blow, up there: the ring is drawn around where they were when he jumps. */
	private void rise(ServerLevel level, LivingEntity target) {
		int sign = OutriderNumbers.SLAM_SIGN;
		if (clock <= sign - OutriderNumbers.SET) aim = target.position();
		turnTo(aim);
		if (clock % 4 == 0) ring(level, aim, OutriderNumbers.SLAMS);
		if (clock < sign) return;
		if (mayStand(aim)) super.leap(level, aim);
		else end();
	}

	@Override
	protected void leap(ServerLevel level, Vec3 to) {
		up = false;
		super.leap(level, to);
	}

	@Override
	protected void jump(ServerLevel level) {
		if (up && clock == JUMPS) {
			fly(level, JUMPS, 0.6);
			blow(level, OutriderNumbers.SLAMS, OutriderNumbers.SLAM);
			up = false;
			end();
		} else super.jump(level);
	}

	private void slam(ServerLevel level, LivingEntity target) {
		int sign = OutriderNumbers.SLAM_SIGN;
		if (clock < sign - OutriderNumbers.SET) turnTo(target.position());
		if (clock < sign && clock % 4 == 0) ring(level, ahead(), OutriderNumbers.SLAMS);
		if (clock == sign) blow(level, OutriderNumbers.SLAMS, OutriderNumbers.SLAM);
		// When he is angry, the ground answers a second time, farther.
		if (second && clock > sign && clock < sign + 16 && clock % 4 == 0) ring(level, ahead(), OutriderNumbers.SLAMS + 2.5);
		if (second && clock == sign + 16) blow(level, OutriderNumbers.SLAMS + 2.5, OutriderNumbers.SLAM * 0.7f);
		if (clock >= sign + SLAM_LASTS) end();
	}

	private void blow(ServerLevel level, double radius, float damage) {
		Vec3 at = ahead();
		pound(level, at, radius, damage);
		BlockState under = level.getBlockState(getOnPos());
		if (!under.isAir()) for (int i = 0; i < 26; i++) {
			double angle = Math.PI * i / 13;
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), at.x + Math.cos(angle) * radius * 0.7, at.y + 0.2, at.z + Math.sin(angle) * radius * 0.7, 5, 0.5, 0.2, 0.5, 0.2);
		}
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.2, at.z, 16, radius / 3, 0.1, radius / 3, 0.02);
		playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.6f, 0.6f);
	}

	private void sweep(ServerLevel level, LivingEntity target) {
		int sign = OutriderNumbers.SWEEP_SIGN;
		if (clock < sign - OutriderNumbers.SET) turnTo(target.position());
		if (clock == sign) {
			playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.5f);
			Vec3 way = Vec3.directionFromRotation(0, getYRot());
			for (LivingEntity e : Horde.foes(this, getBoundingBox().inflate(OutriderNumbers.SWEEPS, 0.5, OutriderNumbers.SWEEPS))) {
				Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
				if (to.length() > OutriderNumbers.SWEEPS || to.lengthSqr() > 1 && to.normalize().dot(way) < 0.1) continue;
				if (Horde.hurt(level, this, e, OutriderNumbers.SWEEP)) Combat.knock(e, to, 1.0, 0.3);
			}
		}
		if (clock >= sign + SWEEP_LASTS) end();
	}

	private void hurl(ServerLevel level, LivingEntity target) {
		int sign = OutriderNumbers.HAMMER_SIGN;
		if (clock <= sign - OutriderNumbers.SET) aim = target.getBoundingBox().getCenter();
		if (clock <= sign) turnTo(aim);
		if (clock < sign && clock % 4 == 0) {
			Vec3 from = grip(), way = aim.subtract(from).normalize();
			for (int i = 2; i < OutriderNumbers.CHAIN; i += 2) {
				Vec3 at = from.add(way.scale(i));
				level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(EMBER, 1.1f), true, true, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0);
			}
			playSound(SoundEvents.CHAIN_STEP, 1.4f, 0.5f + clock * 0.02f);
		}
		if (clock == sign) {
			ChainHammer.hurl(level, this, aim);
			playSound(SoundEvents.TRIDENT_THROW.value(), 1.4f, 0.5f);
		}
		if (clock == sign + HURL_LASTS - 8) playSound(SoundEvents.CHAIN_PLACE, 1.4f, 0.5f);
		if (clock >= sign + HURL_LASTS) end();
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.HOGLIN_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.HOGLIN_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.55f;
	}
}
