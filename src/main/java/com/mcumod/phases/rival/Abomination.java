package com.mcumod.phases.rival;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.phase1.entity.HulkRock;
import java.util.List;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Emil Blonsky, for Hulk: as strong, slower, and he throws whatever he finds. The land stays as it is. */
public class Abomination extends Rival {

	private static final int FIST = 18, SMASH = 26, CHARGE = 20, ROCK = 24;
	private static final double SPEED = 1.35;

	public Abomination(EntityType<? extends Abomination> type, Level world) {
		super(type, world, RivalKind.ABOMINATION);
	}

	@Override
	protected int restNow() {
		return second ? 22 : 34;
	}

	@Override
	protected void strike(double away) {
		if (away < 4.8) begin(before != BURST && random.nextInt(3) == 0 ? BURST : THROW);
		else if (away > 8 && before != VOLLEY) begin(VOLLEY);
		else begin(WIND_UP);
	}

	@Override
	protected void fight(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		switch (action()) {
			case THROW -> fist(level, target);
			case BURST -> smash(level, target);
			case VOLLEY -> rock(level, target);
			case WIND_UP, LUNGE -> rush(level, target, CHARGE, blow(10));
			default -> end();
		}
	}

	private void fist(ServerLevel level, LivingEntity target) {
		sight(target, FIST);
		if (clock < FIST) return;
		swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		playSound(SoundEvents.IRON_GOLEM_ATTACK, 1.3f, 0.5f);
		strike(level, 5.2, 55, 10, 1.5);
		end();
	}

	private void smash(ServerLevel level, LivingEntity target) {
		sight(target, SMASH);
		if (clock < SMASH) return;
		Combat.shockwave(this, damageSources().mobAttack(this), position(), second ? 7 : 6, blow(9), 1.1, one -> { });
		BlockState ground = getBlockStateOn();
		if (!ground.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.2, getZ(), 90, 2.6, 0.2, 2.6, 0.2);
		playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.6f, 0.5f);
		end();
	}

	/** Thrown so that it falls where somebody stands. */
	private void rock(ServerLevel level, LivingEntity target) {
		sight(target, ROCK);
		if (clock < ROCK) return;
		swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		HulkRock rock = new HulkRock(level, this, blow(8) * 1.6f);
		Vec3 to = aim.add(0, 0.8, 0).subtract(rock.position());
		double time = Math.max(6, to.horizontalDistance() / SPEED);
		Vec3 pace = new Vec3(to.x / time, to.y / time + 0.05 * time / 2, to.z / time);
		rock.shoot(pace.x, pace.y, pace.z, (float) pace.length(), 0);
		level.addFreshEntity(rock);
		playSound(SoundEvents.SNOW_GOLEM_SHOOT, 1.2f, 0.4f);
		if (!second || clock > ROCK) end();
		else clock = ROCK - 12; // two in a row, then
		if (second && action() == VOLLEY && random.nextBoolean()) end();
	}
}
