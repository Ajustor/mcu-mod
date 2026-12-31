package com.mcumod.phases.rival;

import com.mcumod.core.combat.Combat;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;

/** Erik Stevens, for the Black Panther: the same suit. It keeps every blow, glows, and gives them all back. */
public class Killmonger extends Rival {

	private static final int CLAWS = 11, APART = 5, LEAP = 12, WAVE = 24, GLOW = 0xB45CFF;
	/** Of what he took, how much is enough for a wave, and how much it can hold. */
	private static final float ENOUGH = 36, FULL = 70;
	private float kept;

	public Killmonger(EntityType<? extends Killmonger> type, Level world) {
		super(type, world, RivalKind.KILLMONGER);
	}

	/** What his suit holds, 0 to 1. */
	public float charge() {
		return kept / FULL;
	}

	@Override
	protected int restNow() {
		return second ? 12 : 20;
	}

	@Override
	protected void strike(double away) {
		if (kept >= ENOUGH && away < 6) begin(BURST);
		else if (away < 3.2) begin(THROW);
		else if (away < 11) begin(WIND_UP);
	}

	@Override
	protected void fight(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		switch (action()) {
			case THROW -> claws(level, target);
			case WIND_UP, LUNGE -> rush(level, target, LEAP, blow(6));
			case BURST -> wave(level, target);
			default -> end();
		}
		glow(level);
	}

	@Override
	protected void follow(ServerLevel level, LivingEntity target, boolean seen) {
		super.follow(level, target, seen);
		glow(level);
	}

	/** What shows how much it holds. */
	private void glow(ServerLevel level) {
		if (kept > 6 && tickCount % 3 == 0) level.sendParticles(new DustParticleOptions(GLOW, 0.7f), getX(), getY() + 1.1, getZ(), 1 + (int) (kept / 10), 0.3, 0.5, 0.3, 0);
	}

	private void claws(ServerLevel level, LivingEntity target) {
		int blow = clock - CLAWS;
		if (blow < 0 || blow % APART < 2) aim = target.position();
		face(aim.add(0, 1.2, 0));
		if (blow < 0 || blow % APART != 0) return;
		swing(blow / APART % 2 == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND, SwingAnimation.DEFAULT, true);
		playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 1.3f);
		for (LivingEntity one : Combat.inCone(this, 3.4, 55)) {
			one.damageCooldownTime = 0;
			one.hurtServer(level, damageSources().mobAttack(this), blow(3.5f));
		}
		if (blow / APART + 1 >= (second ? 4 : 3)) end();
	}

	private void wave(ServerLevel level, LivingEntity target) {
		sight(target, WAVE);
		if (clock % 2 == 0) level.sendParticles(new DustParticleOptions(GLOW, 1.4f), getX(), getY() + 1, getZ(), 14, 0.5, 0.7, 0.5, 0);
		if (clock == 1) playSound(SoundEvents.BEACON_POWER_SELECT, 1f, 1.5f);
		if (clock < WAVE) return;
		Combat.shockwave(this, damageSources().mobAttack(this), position(), 5.5, blow(4 + kept / 8), 1.5, one -> { });
		level.sendParticles(ParticleTypes.SONIC_BOOM, getX(), getY() + 1, getZ(), 1, 0, 0, 0, 0);
		level.sendParticles(new DustParticleOptions(GLOW, 1.8f), getX(), getY() + 0.6, getZ(), 120, 2.8, 0.5, 2.8, 0);
		playSound(SoundEvents.WARDEN_SONIC_BOOM, 0.9f, 1.4f);
		kept = 0;
		end();
	}

	/** Every blow is kept; while he lets go of them, only half of it hurts. */
	@Override
	protected void actuallyHurt(ServerLevel level, DamageSource source, float amount) {
		float before = getHealth();
		super.actuallyHurt(level, source, action() == BURST ? amount / 2 : amount);
		if (action() != BURST) kept = Math.min(FULL, kept + Math.max(0, before - getHealth()));
	}
}
