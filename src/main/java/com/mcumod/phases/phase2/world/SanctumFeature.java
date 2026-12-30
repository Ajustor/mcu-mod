package com.mcumod.phases.phase2.world;

import com.mcumod.core.world.Ground;
import com.mcumod.core.world.Place;
import com.mcumod.core.world.Sketch;
import com.mcumod.village.McuVillagers;
import com.mojang.serialization.MapCodec;
import java.util.Arrays;
import java.util.Locale;

/** A Sanctum of Kamar-Taj, its court, its library and its relics: see {@link KamarTajPlan}. */
public record SanctumFeature() implements Place {

	public static final MapCodec<SanctumFeature> CODEC = MapCodec.unit(new SanctumFeature());
	/** What the stair to its gate can climb, up or down. */
	private static final int CLIMB = 15;

	@Override
	public MapCodec<SanctumFeature> codec() {
		return CODEC;
	}

	/** Which of them stands there, by the seed of its place. */
	public static String kind(Sketch sketch) {
		return KamarTajPlan.kind(sketch).name().toLowerCase(Locale.ROOT);
	}

	@Override
	public boolean suits(Ground ground) {
		int middle = ground.level(12);
		return Arrays.stream(ground.heights()).allMatch(high -> Math.abs(high - middle) <= CLIMB + 3) && ground.spread(16) <= CLIMB;
	}

	@Override
	public int dry() {
		return 14;
	}

	@Override
	public int depth() {
		return 6;
	}

	@Override
	public void draw(Sketch sketch) {
		KamarTajPlan.draw(sketch, KamarTajPlan.kind(sketch), McuVillagers.MYSTIC_MASTER.block().defaultBlockState());
	}
}
