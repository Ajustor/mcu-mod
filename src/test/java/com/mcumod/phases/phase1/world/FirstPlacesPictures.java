package com.mcumod.phases.phase1.world;

import com.mcumod.core.world.Grain;
import com.mcumod.core.world.Ground;
import com.mcumod.core.world.PlacePictures;
import com.mcumod.core.world.Sketch;
import java.io.File;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;

/**
 * Pictures of the crater and of the chapel without the game. Run its main with the classes of the tests:
 * {@code <folder> <jar of the game client> <crater|chapel> <variant> <cover> <seed> <slope> [<x,y,z>:<x,y,z>:<fov>:<name>]...}
 */
final class FirstPlacesPictures {

	private FirstPlacesPictures() {
	}

	public static void main(String[] args) throws Exception {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		boolean crater = args[2].equals("crater");
		long seed = Long.parseLong(args[5]);
		double slope = Double.parseDouble(args[6]);
		Grain hills = new Grain(seed + 7);
		Ground.Heights land = (x, z) -> (int) Math.round(x * slope + (hills.patch(x, z, 22) - 0.5) * 24 * Math.abs(slope));
		Ground ground = Ground.measure(land, Ground.Cover.valueOf(args[4]));
		Sketch s = new Sketch(ground, seed, Rotation.NONE, Mirror.NONE);
		if (crater) CraterPlan.draw(s, CraterPlan.Kind.valueOf(args[3]), Blocks.LODESTONE.defaultBlockState());
		else ChapelPlan.draw(s, ChapelPlan.Kind.valueOf(args[3]), Blocks.SEA_LANTERN.defaultBlockState(), i -> Blocks.CHISELED_DEEPSLATE.defaultBlockState());
		PlacePictures pictures = new PlacePictures(List.of(Path.of(args[1])));
		pictures.lay(s, land);
		for (int i = 7; i < args.length; i++) {
			String[] view = args[i].split(":");
			pictures.picture(new File(args[0], view[3] + ".png"), point(view[0]), point(view[1]), Double.parseDouble(view[2]), 1100, 700);
		}
	}

	private static double[] point(String text) {
		return java.util.Arrays.stream(text.split(",")).mapToDouble(Double::parseDouble).toArray();
	}
}
