package com.mcumod.phases.phase2.world;

import com.mcumod.core.world.LandSurvey;
import com.mcumod.core.world.PlacePictures;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;

/** Pictures of the places of the second phase without the game: see {@link PlacePictures#take}. */
final class SecondPlacesPictures {

	private SecondPlacesPictures() {
	}

	public static void main(String[] args) throws Exception {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		PlacePictures.take(args, new LandSurvey.Asked("sanctum", "sanctum", new SanctumFeature()), s -> KamarTajPlan.draw(s, KamarTajPlan.Kind.valueOf(args[3]), Blocks.CARTOGRAPHY_TABLE.defaultBlockState()));
	}
}
