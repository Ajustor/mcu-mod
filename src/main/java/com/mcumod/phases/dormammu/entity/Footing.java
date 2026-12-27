package com.mcumod.phases.dormammu.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/** Where the ground is, for what runs along it: on both sides, so that what is drawn is what strikes. */
public final class Footing {

	private static final int REACH = 4;

	private Footing() {
	}

	/** Height of the ground nearest to {@code y} there, {@code NaN} if there is none within reach. */
	public static double at(Level level, double x, double y, double z) {
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		int from = (int) Math.floor(y + 0.01);
		for (int step = 0; step <= REACH * 2; step++) {
			int feet = from + (step % 2 == 0 ? -step / 2 : (step + 1) / 2);
			at.set(Math.floor(x), feet - 1, Math.floor(z));
			var below = level.getBlockState(at);
			if (below.getCollisionShape(level, at).isEmpty()) continue;
			double top = at.getY() + below.getCollisionShape(level, at).max(Direction.Axis.Y);
			at.setY(feet);
			if (feet - top > 0.01 || level.getBlockState(at).getCollisionShape(level, at).isEmpty()) return top;
		}
		return Double.NaN;
	}
}
