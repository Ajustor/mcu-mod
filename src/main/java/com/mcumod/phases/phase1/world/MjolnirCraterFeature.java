package com.mcumod.phases.phase1.world;

import com.mcumod.core.world.Ground;
import com.mcumod.core.world.Place;
import com.mcumod.core.world.Sketch;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mojang.serialization.MapCodec;
import java.util.Locale;

/** Mjolnir in its rock, at the bottom of the crater it dug, and the camp of S.H.I.E.L.D. all around: see {@link CraterPlan}. */
public record MjolnirCraterFeature() implements Place {

	public static final MapCodec<MjolnirCraterFeature> CODEC = MapCodec.unit(new MjolnirCraterFeature());

	@Override
	public MapCodec<MjolnirCraterFeature> codec() {
		return CODEC;
	}

	/** Which of them stands there, by the seed of its place. */
	public static String kind(Sketch sketch) {
		return CraterPlan.kind(sketch).name().toLowerCase(Locale.ROOT);
	}

	@Override
	public boolean suits(Ground ground) {
		return ground.spread(17) <= 14 && ground.spread(30) <= 22;
	}

	@Override
	public int dry() {
		return 28;
	}

	@Override
	public int depth() {
		return 8;
	}

	@Override
	public void draw(Sketch sketch) {
		CraterPlan.draw(sketch, CraterPlan.kind(sketch), Phase1Blocks.MJOLNIR_ROCK.defaultBlockState());
	}
}
