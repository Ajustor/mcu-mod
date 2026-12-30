package com.mcumod.phases.phase2.world;

import com.mcumod.core.world.LandSurvey;
import com.mcumod.core.world.PlacePictures;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;

/** Pictures of the places of the second phase without the game: see {@link PlacePictures#take}. */
final class SecondPlacesPictures {

	private SecondPlacesPictures() {
	}

	public static void main(String[] args) throws Exception {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		if (args[2].equals("sanctum")) PlacePictures.take(args, new LandSurvey.Asked("sanctum", "sanctum", new SanctumFeature()), s -> KamarTajPlan.draw(s, KamarTajPlan.Kind.valueOf(args[3]), Blocks.CARTOGRAPHY_TABLE.defaultBlockState()));
		else PlacePictures.take(args, new LandSurvey.Asked("morag_vault", "morag_vault", new MoragVaultFeature()), s -> MoragPlan.draw(s, MoragPlan.Kind.valueOf(args[3]), Blocks.STAINED_GLASS.pick(DyeColor.CYAN).defaultBlockState(), Blocks.CHISELED_DEEPSLATE.defaultBlockState()));
	}
}
