package com.mcumod.phases.phase2.morag;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** A stone of Morag with a sign cut in it, through which its light runs: a row of them shows where it comes from. At the edge of water, mist rises from it. */
public class LightRuneBlock extends LightBlock {

	public LightRuneBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(OPEN, false));
	}

	@Override
	boolean shuts() {
		return false;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(OPEN)) return;
		Direction way = Direction.from2DDataValue(random.nextInt(4));
		BlockPos water = pos.relative(way);
		if (!level.getFluidState(water).is(FluidTags.WATER) || !level.isEmptyBlock(water.above())) return;
		double away = random.nextDouble() * 2.5;
		level.addParticle(ParticleTypes.CLOUD, pos.getX() + 0.5 + way.getStepX() * (0.8 + away) + random.nextGaussian() * 0.8, pos.getY() + 1.05 + random.nextDouble() * 0.2, pos.getZ() + 0.5 + way.getStepZ() * (0.8 + away) + random.nextGaussian() * 0.8,
				way.getStepX() * 0.015, 0.002, way.getStepZ() * 0.015);
	}
}
