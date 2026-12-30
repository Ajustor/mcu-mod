package com.mcumod.phases.phase1.world;

import com.mcumod.core.world.LandSurvey;
import com.mcumod.core.world.PlacePictures;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;

/** Pictures of the crater and of the chapel without the game: see {@link PlacePictures#take}. */
final class FirstPlacesPictures {

	private FirstPlacesPictures() {
	}

	public static void main(String[] args) throws Exception {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		if (args[2].equals("crater")) PlacePictures.take(args, new LandSurvey.Asked("mjolnir_crater", "mjolnir_crater", new MjolnirCraterFeature()), s -> CraterPlan.draw(s, CraterPlan.Kind.valueOf(args[3]), Blocks.LODESTONE.defaultBlockState()));
		else PlacePictures.take(args, new LandSurvey.Asked("tesseract_shrine", "tesseract_shrine", new TesseractShrineFeature()), s -> ChapelPlan.draw(s, ChapelPlan.Kind.valueOf(args[3]), Blocks.SEA_LANTERN.defaultBlockState(), i -> Blocks.CHISELED_DEEPSLATE.defaultBlockState()));
	}
}
