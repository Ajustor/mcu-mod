package com.mcumod.phases.rival;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.winter.WinterRules;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;

/** Brock Rumlow, for whoever drank a serum: gauntlets with pistons, a charge, and no shield makes him step back. */
public class Crossbones extends Rival {

	private static final int PUNCH = 15, CHARGE = 16, SLAM = 24;

	public Crossbones(EntityType<? extends Crossbones> type, Level world) {
		super(type, world, RivalKind.CROSSBONES);
	}

	@Override
	protected void strike(double away) {
		if (away < 3.2) begin(second && before != BURST && random.nextBoolean() ? BURST : THROW);
		else if (away < 11 && before != WIND_UP) begin(WIND_UP);
		else if (rest < -60) begin(WIND_UP);
	}

	@Override
	protected void fight(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		switch (action()) {
			case WIND_UP, LUNGE -> rush(level, target, CHARGE, blow(8));
			case THROW -> punch(level, target);
			case BURST -> slam(level, target);
			default -> end();
		}
	}

	/** The piston goes off in the end: a guard holds the fist, not the push, and is of no use after it. */
	private void punch(ServerLevel level, LivingEntity target) {
		sight(target, PUNCH);
		if (clock == PUNCH - 8) playSound(SoundEvents.PISTON_CONTRACT, 1f, 0.7f);
		if (clock < PUNCH) return;
		swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		playSound(SoundEvents.PISTON_EXTEND, 1.2f, 0.6f);
		playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.5f, 1.6f);
		level.sendParticles(ParticleTypes.EXPLOSION, getX() + getLookAngle().x * 2, getY() + 1.2, getZ() + getLookAngle().z * 2, 1, 0, 0, 0, 0);
		for (LivingEntity one : Combat.inCone(this, 3.8, 50)) {
			boolean guarded = one.isBlocking();
			if (one.hurtServer(level, damageSources().mobAttack(this), blow(9)) || guarded) Combat.knock(one, one.position().subtract(position()), guarded ? 1.1 : 1.6, 0.4);
			if (guarded) WinterRules.breakGuard(one);
		}
		end();
	}

	private void slam(ServerLevel level, LivingEntity target) {
		sight(target, SLAM);
		if (clock < SLAM) return;
		Combat.shockwave(this, damageSources().mobAttack(this), position(), 5, blow(7), 1.2, one -> { });
		level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.3, getZ(), 8, 1.8, 0.1, 1.8, 0);
		playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.3f, 0.7f);
		end();
	}
}
