package com.mcumod.phases.phase1.world;

import com.mcumod.core.world.Ground;
import com.mcumod.core.world.Place;
import com.mcumod.core.world.Sketch;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mojang.serialization.MapCodec;
import java.util.Locale;
import net.minecraft.core.Direction;

/** The church of Tønsberg, and the Tesseract behind the tree of the world: see {@link ChapelPlan}. */
public record TesseractShrineFeature() implements Place {

	public static final MapCodec<TesseractShrineFeature> CODEC = MapCodec.unit(new TesseractShrineFeature());

	@Override
	public MapCodec<TesseractShrineFeature> codec() {
		return CODEC;
	}

	/** Which of them stands there, by the seed of its place. */
	public static String kind(Sketch sketch) {
		return ChapelPlan.kind(sketch).name().toLowerCase(Locale.ROOT);
	}

	@Override
	public boolean suits(Ground ground) {
		return ground.spread(14) <= 11 && ground.spread(24) <= 18;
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
		ChapelPlan.draw(sketch, ChapelPlan.kind(sketch), Phase1Blocks.TESSERACT.defaultBlockState(), part -> Phase1Blocks.WORLD_TREE.part(part, Direction.SOUTH));
	}
}
