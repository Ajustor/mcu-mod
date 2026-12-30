package com.mcumod.phases.phase1.world;

import com.mcumod.core.world.Ground;
import com.mcumod.core.world.Place;
import com.mcumod.core.world.Sketch;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;

/** The rock that fell with vibranium in it, split in two at the end of its furrow: see {@link MeteoritePlan}. */
public record VibraniumMeteoriteFeature() implements Place {

	public static final MapCodec<VibraniumMeteoriteFeature> CODEC = MapCodec.unit(new VibraniumMeteoriteFeature());

	/** What later phases make of the ground around a meteorite. */
	public interface Aftermath {
		/** @param spots good earth right beside the rock, on the land (height 0 of {@link Sketch#rest}), the best places first */
		void change(Sketch sketch, List<BlockPos> spots);
	}

	private static final List<Aftermath> AFTERMATHS = new ArrayList<>();

	public static void around(Aftermath aftermath) {
		AFTERMATHS.add(aftermath);
	}

	@Override
	public MapCodec<VibraniumMeteoriteFeature> codec() {
		return CODEC;
	}

	/** Which of them lies there, by the seed of its place. */
	public static String kind(Sketch sketch) {
		return MeteoritePlan.kind(sketch).name().toLowerCase(Locale.ROOT);
	}

	/** Where feet are in its heart, from the middle of the land. */
	public static int floor(Sketch sketch) {
		return MeteoritePlan.floor(MeteoritePlan.kind(sketch));
	}

	@Override
	public boolean suits(Ground ground) {
		return ground.spread(14) <= 18 && ground.spread(26) <= 30;
	}

	@Override
	public int dry() {
		return 21;
	}

	@Override
	public int depth() {
		return 10;
	}

	@Override
	public void draw(Sketch sketch) {
		List<BlockPos> spots = MeteoritePlan.draw(sketch, MeteoritePlan.kind(sketch), Phase1Blocks.VIBRANIUM_ORE, Phase1Blocks.VIOLET_VEIN);
		for (Aftermath aftermath : AFTERMATHS) aftermath.change(sketch, spots);
	}
}
