package com.mcumod.phases.phase2.world;

import com.mcumod.core.world.Ground;
import com.mcumod.core.world.Place;
import com.mcumod.core.world.Sketch;
import com.mojang.serialization.MapCodec;
import java.util.Locale;

/** The bunker where HYDRA studies Loki's scepter: see {@link HydraBasePlan}. */
public record HydraBaseFeature() implements Place {

	public static final MapCodec<HydraBaseFeature> CODEC = MapCodec.unit(new HydraBaseFeature());

	@Override
	public MapCodec<HydraBaseFeature> codec() {
		return CODEC;
	}

	/** Which of them stands there, by the seed of its place. */
	public static String kind(Sketch sketch) {
		return HydraBasePlan.kind(sketch).name().toLowerCase(Locale.ROOT);
	}

	@Override
	public boolean suits(Ground ground) {
		return ground.spread(16) <= 13 && ground.spread(26) <= 22;
	}

	@Override
	public int dry() {
		return 21;
	}

	@Override
	public int depth() {
		// Its yard may be six lower than its middle.
		return -HydraBasePlan.CELLARS + 5;
	}

	@Override
	public void draw(Sketch sketch) {
		HydraBasePlan.draw(sketch, HydraBasePlan.kind(sketch), HydraBasePlan.Parts.real());
	}
}
