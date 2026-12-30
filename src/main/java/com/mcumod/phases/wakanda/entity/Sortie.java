package com.mcumod.phases.wakanda.entity;

import com.mcumod.core.energy.EnergySphere;
import com.mcumod.phases.wakanda.WakandaPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** How far the guards of a hidden city go from it. Its dome is no wall to them: they cross it anywhere, and fight in the open. */
public final class Sortie {

	/** Blocks out of the dome. */
	public static final double FAR = 28;

	private Sortie() {
	}

	/** Whether a guard may be there, or be after somebody who is; the same whether the dome stands or not. */
	public static boolean reaches(BlockPos city, Vec3 at) {
		return new EnergySphere(new Vec3(city.getX() + 0.5, city.getY() - WakandaPlan.SUNK, city.getZ() + 0.5), WakandaPlan.RADIUS).beyond(at) <= FAR;
	}
}
