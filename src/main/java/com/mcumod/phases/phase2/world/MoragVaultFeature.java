package com.mcumod.phases.phase2.world;

import com.mcumod.core.world.Ground;
import com.mcumod.core.world.Place;
import com.mcumod.core.world.Sketch;
import com.mcumod.phases.phase2.morag.MoragBlocks;
import com.mojang.serialization.MapCodec;
import java.util.Locale;

/** The vault of Morag, where the Orb waits behind its field of light: see {@link MoragPlan}. */
public record MoragVaultFeature() implements Place {

	public static final MapCodec<MoragVaultFeature> CODEC = MapCodec.unit(new MoragVaultFeature());

	@Override
	public MapCodec<MoragVaultFeature> codec() {
		return CODEC;
	}

	/** Which of them stands there, by the seed of its place. */
	public static String kind(Sketch sketch) {
		return MoragPlan.kind(sketch).name().toLowerCase(Locale.ROOT);
	}

	@Override
	public boolean suits(Ground ground) {
		return ground.spread(20) <= 14 && ground.spread(30) <= 22;
	}

	@Override
	public boolean wet() {
		return true;
	}

	@Override
	public int dry() {
		return 0;
	}

	@Override
	public int depth() {
		return 6;
	}

	@Override
	public void draw(Sketch sketch) {
		MoragPlan.draw(sketch, MoragPlan.kind(sketch), MoragBlocks.FIELD.defaultBlockState(), MoragBlocks.RUNE.defaultBlockState());
	}
}
