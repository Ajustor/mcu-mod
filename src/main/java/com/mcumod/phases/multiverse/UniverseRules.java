package com.mcumod.phases.multiverse;

import com.mcumod.McuMod;
import net.minecraft.resources.Identifier;

/** How the worlds of the other universes are called, and what they grow from. Pure. The names are on the disk: frozen. */
public final class UniverseRules {

	/** Ours, the first one, included. */
	public static final int COUNT = 3;
	private static final String PREFIX = "universe_";

	private UniverseRules() {
	}

	/** The universe a world belongs to: 0 for ours. */
	public static int of(Identifier world) {
		String path = world.getPath();
		if (!world.getNamespace().equals(McuMod.MOD_ID) || !path.startsWith(PREFIX)) return 0;
		String[] parts = path.substring(PREFIX.length()).split("/", 3);
		if (parts.length < 3 || parts[0].length() != 1) return 0;
		int n = parts[0].charAt(0) - '0';
		return n > 0 && n < COUNT ? n : 0;
	}

	/** That universe if there is one, or else ours. */
	public static int orOurs(int universe) {
		return universe > 0 && universe < COUNT ? universe : 0;
	}

	/** What the same world is called in ours. */
	public static Identifier base(Identifier world) {
		if (of(world) == 0) return world;
		String[] parts = world.getPath().split("/", 3);
		return Identifier.fromNamespaceAndPath(parts[1], parts[2]);
	}

	/** The same world in that universe. */
	public static Identifier in(Identifier world, int universe) {
		Identifier base = base(world);
		return universe == 0 ? base : Identifier.fromNamespaceAndPath(McuMod.MOD_ID, PREFIX + universe + "/" + base.getNamespace() + "/" + base.getPath());
	}

	/** SplitMix64: seeds next to each other grow nothing alike. */
	public static long seed(long ours, int universe) {
		if (universe == 0) return ours;
		long z = ours + universe * 0x9E3779B97F4A7C15L;
		z = (z ^ z >>> 30) * 0xBF58476D1CE4E5B9L;
		z = (z ^ z >>> 27) * 0x94D049BB133111EBL;
		return z ^ z >>> 31;
	}
}
