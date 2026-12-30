package com.mcumod.phases.phase1.world;

import com.mcumod.core.world.Grain;
import com.mcumod.core.world.Ground;
import com.mcumod.core.world.PlacePictures;
import com.mcumod.core.world.Sketch;
import java.io.File;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.function.BiConsumer;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;

/**
 * Pictures of the meteorite without the game. Run its main with the classes of the tests:
 * {@code <folder> <resources and jars, the first ones first> <variant> <cover> <seed> <slope> [<x,y,z>:<x,y,z>:<fov>:<name>]...}
 */
public final class MeteoritePictures {

	private MeteoritePictures() {
	}

	public static void main(String[] args) throws Exception {
		take(args, (s, kind) -> MeteoritePlan.draw(s, MeteoritePlan.Kind.valueOf(kind), Blocks.EMERALD_ORE, Blocks.PEARLESCENT_FROGLIGHT));
	}

	/** The same for any place that is drawn from its sketch and the name of its variant. */
	public static void take(String[] args, BiConsumer<Sketch, String> draw) throws Exception {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		long seed = Long.parseLong(args[4]);
		double slope = Double.parseDouble(args[5]);
		Grain hills = new Grain(seed + 7);
		Ground.Heights land = (x, z) -> (int) Math.round(x * slope + (hills.patch(x, z, 22) - 0.5) * 24 * Math.abs(slope));
		Sketch s = new Sketch(Ground.measure(land, Ground.Cover.valueOf(args[3])), seed, Rotation.NONE, Mirror.NONE);
		long began = System.nanoTime();
		draw.accept(s, args[2]);
		System.out.println("drawn in " + (System.nanoTime() - began) / 1_000_000 + " ms");
		PlacePictures pictures = new PlacePictures(Arrays.stream(args[1].split(File.pathSeparator)).map(Path::of).toList());
		pictures.lay(s, land);
		for (int i = 6; i < args.length; i++) {
			String[] view = args[i].split(":");
			pictures.picture(new File(args[0], view[3] + ".png"), point(view[0]), point(view[1]), Double.parseDouble(view[2]), 1100, 700);
		}
	}

	private static double[] point(String text) {
		return Arrays.stream(text.split(",")).mapToDouble(Double::parseDouble).toArray();
	}
}
