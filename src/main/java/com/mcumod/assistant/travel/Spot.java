package com.mcumod.assistant.travel;

/**
 * A place one may be taken to.
 *
 * @param world  {@code minecraft:overworld}
 * @param height whether {@code y} means anything: some maps only know the rest
 */
public record Spot(String name, String world, int x, int y, int z, boolean height) {
	public double from(double x, double z) {
		return Math.hypot(this.x + 0.5 - x, this.z + 0.5 - z);
	}
}
