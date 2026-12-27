package com.mcumod.phases.outriders.entity;

import com.mcumod.core.energy.EnergyShot;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.world.phys.Vec3;

/** Proxima Midnight: her spear shoots three bolts at once, goes through whoever is in front of her, or comes down with her from above. */
public class Proxima extends Lieutenant {

	public static final int BOLTS = 95, DIVE = 96, FALL = 97;
	/** The two halves of her thrust, as all who rush have them. */
	public static final int THRUST = WIND_UP;
	public static final int FALLS = 14, BOLTS_LAST = 14;
	public static final int BLUE = 0x8FE0FF;
	private static final EnergyShot.Charge BOLT = new EnergyShot.Charge(1.25, OutriderNumbers.BOLT, 0, BLUE);

	public Proxima(EntityType<? extends Proxima> type, Level level) {
		super(type, level, BossEvent.BossBarColor.BLUE);
	}

	static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, OutriderNumbers.LANCE).add(Attributes.ARMOR, 6).add(Attributes.MOVEMENT_SPEED, 0.33)
				.add(Attributes.ATTACK_DAMAGE, OutriderNumbers.THRUST).add(Attributes.FOLLOW_RANGE, 64).add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	protected String alerts() {
		return "proxima";
	}

	@Override
	protected int light() {
		return BLUE;
	}

	@Override
	protected double healthFor(int players) {
		return OutriderNumbers.health(OutriderNumbers.LANCE, players);
	}

	@Override
	protected int restNow() {
		return second ? 18 : 32;
	}

	/** Between the points of her spear. */
	public Vec3 tip() {
		Vec3 way = getViewVector(1f);
		double yaw = Math.toRadians(yHeadRot);
		return getEyePosition().add(way.scale(1.7)).add(-Math.cos(yaw) * 0.35, -0.35, -Math.sin(yaw) * 0.35);
	}

	@Override
	protected void strike(double away) {
		int next = OutriderNumbers.lance(before == LUNGE ? THRUST : before == FALL ? DIVE : before, away, random.nextDouble());
		begin(next);
		playSound(next == BOLTS ? SoundEvents.BEACON_POWER_SELECT : next == DIVE ? SoundEvents.BREEZE_JUMP : SoundEvents.TRIDENT_RIPTIDE_1.value(), 1.2f, next == BOLTS ? 1.7f : 0.8f);
	}

	@Override
	protected void fight(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		switch (action()) {
			case BOLTS -> bolts(level, target);
			case WIND_UP, LUNGE -> rush(level, target, OutriderNumbers.THRUST_SIGN, OutriderNumbers.THRUST);
			case DIVE, FALL -> dive(level, target);
			case JUMP -> jump(level);
			default -> end();
		}
	}

	private void bolts(ServerLevel level, LivingEntity target) {
		int sign = OutriderNumbers.BOLT_SIGN, volleys = second ? 2 : 1, into = clock % (sign + BOLTS_LAST);
		if (into <= sign - OutriderNumbers.SET) aim = target.getBoundingBox().getCenter();
		if (into <= sign) turnTo(aim);
		Vec3 tip = tip();
		if (into < sign && clock % 2 == 0) level.sendParticles(new DustParticleOptions(BLUE, 0.7f + into * 0.03f), tip.x, tip.y, tip.z, 4, 0.12, 0.12, 0.12, 0);
		if (into == sign) {
			Vec3 way = aim.subtract(tip), across = way.cross(new Vec3(0, 1, 0)).normalize().scale(way.length() * 0.11);
			for (int i = -1; i <= 1; i++) EnergyShot.fire(level, this, tip, aim.add(across.scale(i)), BOLT).volley(1);
			playSound(SoundEvents.TRIDENT_THUNDER.value(), 0.5f, 1.9f);
		}
		if (clock >= volleys * (sign + BOLTS_LAST) - 1) end();
	}

	private void dive(ServerLevel level, LivingEntity target) {
		if (action() == DIVE) {
			if (clock <= OutriderNumbers.DIVE_SIGN - OutriderNumbers.SET) aim = target.position();
			turnTo(aim);
			if (clock % 3 == 0) ring(level, aim, OutriderNumbers.DIVES);
			if (clock < OutriderNumbers.DIVE_SIGN) return;
			if (!mayStand(aim)) {
				end();
				return;
			}
			from = position();
			to = aim;
			act(FALL);
			clock = 0;
			playSound(SoundEvents.TRIDENT_RIPTIDE_2.value(), 1f, 1f);
			return;
		}
		if (clock % 3 == 0) ring(level, to, OutriderNumbers.DIVES);
		fly(level, FALLS, 1.5);
		if (clock < FALLS) return;
		if (clock == FALLS) {
			pound(level, position(), OutriderNumbers.DIVES, OutriderNumbers.DIVE);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.2, getZ(), 50, 1.4, 0.1, 1.4, 0.3);
			playSound(SoundEvents.TRIDENT_HIT_GROUND, 1.6f, 0.7f);
		}
		if (clock > FALLS + 9) end();
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PLAYER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.WITCH_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 1.15f;
	}
}
