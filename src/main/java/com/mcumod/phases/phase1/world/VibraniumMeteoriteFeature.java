package com.mcumod.phases.phase1.world;

import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/** A small half-buried meteorite with a vibranium heart. */
public record VibraniumMeteoriteFeature() implements Feature {

	public static final MapCodec<VibraniumMeteoriteFeature> CODEC = MapCodec.unit(new VibraniumMeteoriteFeature());

	/** What later phases make of the ground around a meteorite. */
	public interface Aftermath {
		void change(WorldGenLevel level, RandomSource random, BlockPos center, int radius);
	}

	private static final List<Aftermath> AFTERMATHS = new ArrayList<>();

	public static void around(Aftermath aftermath) {
		AFTERMATHS.add(aftermath);
	}

	@Override
	public MapCodec<VibraniumMeteoriteFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		if (!level.getFluidState(origin.below()).isEmpty()) return false;
		int radius = 3 + random.nextInt(2);
		BlockPos center = origin.below(1);
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) {
			double d = Math.sqrt(pos.distSqr(center)) + random.nextDouble() * 0.8;
			if (d > radius) continue;
			Block block = d < 1.7 && random.nextFloat() < 0.45f ? Phase1Blocks.VIBRANIUM_ORE
					: random.nextFloat() < 0.15f ? Blocks.CRYING_OBSIDIAN
					: random.nextFloat() < 0.5f ? Blocks.BLACKSTONE : Blocks.SMOOTH_BASALT;
			level.setBlock(pos, block.defaultBlockState(), 2);
		}
		level.setBlock(center, Phase1Blocks.VIBRANIUM_ORE.defaultBlockState(), 2);
		for (Aftermath aftermath : AFTERMATHS) aftermath.change(level, random, center, radius);
		return true;
	}
}
