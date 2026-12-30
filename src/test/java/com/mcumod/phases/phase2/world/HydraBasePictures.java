package com.mcumod.phases.phase2.world;

import com.mcumod.core.world.LandSurvey;
import com.mcumod.core.world.PlacePictures;

/** Pictures of the bunker without the game: see {@link PlacePictures#take}. */
public final class HydraBasePictures {

	private HydraBasePictures() {
	}

	public static void main(String[] args) throws Exception {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		PlacePictures.take(args, new LandSurvey.Asked("hydra_base", "hydra_base", new HydraBaseFeature()), s -> HydraBasePlan.draw(s, HydraBasePlan.Kind.valueOf(args[3]), HydraBasePlanTest.parts()));
	}
}
