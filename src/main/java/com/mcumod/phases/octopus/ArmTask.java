package com.mcumod.phases.octopus;

/**
 * What an arm is told, once it is known where that is. In blocks, in the world. No Minecraft types.
 *
 * @param nx    which way the surface looks, for a claw that is planted; nothing for anything else
 * @param since when it was told: told again, it begins again
 */
public record ArmTask(ArmMode mode, double x, double y, double z, float nx, float ny, float nz, long since) {

	public static final ArmTask NONE = new ArmTask(ArmMode.REST, 0, 0, 0, 0, 0, 0, 0);

	/** The very same order: what it is about may have moved meanwhile. */
	boolean goesOn(ArmTask after) {
		return mode == after.mode && since == after.since;
	}
}
