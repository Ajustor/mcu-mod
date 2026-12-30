package com.mcumod.phases.stark.station;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** The twelve blocks of a pod station, 2 by 2 and 3 high, counted from the corner of the world they begin at. The one that has everything is in front, to the left of whoever stands there and looks out. */
public final class PodCells {

	public static final int WIDE = 2, TALL = 3;

	private PodCells() {
	}

	/** Which of the four at the bottom has everything, 0 or 1. Turned with the front, for its models to turn with it. */
	public static int mainX(Direction front) {
		return front == Direction.EAST || front == Direction.SOUTH ? 1 : 0;
	}

	public static int mainZ(Direction front) {
		return front == Direction.SOUTH || front == Direction.WEST ? 1 : 0;
	}

	/** The first corner, from the block that has everything. */
	public static BlockPos corner(BlockPos main, Direction front) {
		return main.offset(-mainX(front), 0, -mainZ(front));
	}

	/** From there, or from any of them if that is where it is. */
	public static BlockPos main(BlockPos pos, int x, int y, int z, Direction front) {
		return pos.offset(mainX(front) - x, -y, mainZ(front) - z);
	}

	/** All of them, from the bottom up. */
	public static List<BlockPos> all(BlockPos corner) {
		List<BlockPos> all = new ArrayList<>();
		for (int y = 0; y < TALL; y++) for (int z = 0; z < WIDE; z++) for (int x = 0; x < WIDE; x++) all.add(corner.offset(x, y, z));
		return all;
	}

	/** The middle of its foot. */
	public static Vec3 middle(BlockPos corner) {
		return new Vec3(corner.getX() + 1, corner.getY(), corner.getZ() + 1);
	}

	/** At the back: that is where its sockets are, one behind and one outside. */
	public static boolean isBack(int x, int z, Direction front) {
		return front.getAxis() == Direction.Axis.X ? x == (front == Direction.EAST ? 0 : 1) : z == (front == Direction.SOUTH ? 0 : 1);
	}

	/** Whether a cable can be plugged into that side of that block. */
	public static boolean isSocket(int x, int y, int z, Direction front, Direction side) {
		if (side == null) return true;
		if (y != 0 || side.getAxis().isVertical() || side == front || !isBack(x, z, front)) return false;
		return side.getAxis() == Direction.Axis.X ? side == (x == 0 ? Direction.WEST : Direction.EAST) : side == (z == 0 ? Direction.NORTH : Direction.SOUTH);
	}

	/** For whoever puts it down: that block in front, the rest behind it and on the side they aim at. @param right that is to the right of them */
	public static BlockPos cornerFrom(BlockPos clicked, Direction front, boolean right) {
		Direction back = front.getOpposite(), side = right ? back.getClockWise() : back.getCounterClockWise();
		BlockPos far = clicked.relative(back).relative(side);
		return new BlockPos(Math.min(clicked.getX(), far.getX()), clicked.getY(), Math.min(clicked.getZ(), far.getZ()));
	}
}
