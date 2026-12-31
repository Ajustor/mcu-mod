package com.mcumod.phases.phase2.world;

import com.mcumod.phases.story.world.Layout;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * The rooms of a base of HYDRA that stands, whatever its kind and however its land turned it: found from what its radio was told ({@link Layout}), so in
 * those that were built before anybody asked as well. Numbers are those of {@link HydraBasePlan}, heights counted from its yard.
 *
 * @param east  one block to the east of the drawing, in the world
 * @param south and to its south
 */
public record HydraBaseRooms(BlockPos radio, BlockPos east, BlockPos south) {

	/** Where the radio is on the drawing. */
	private static final int RADIO_X = 3, RADIO_Z = -14;
	/** Under the many heads, between the scepter and the table; and the way in, which is what he looks at. */
	static final BlockPos HOST = new BlockPos(0, HydraBasePlan.CELLARS, -12), ENTRY = new BlockPos(4, HydraBasePlan.CELLARS, -7);
	/** Rooms one may come out of, from the lowest to the hall behind the door. Written once, like the doors: nothing is ever added to it. */
	static final BlockPos[] INSIDE = {at(4, HydraBasePlan.CELLARS, 4), at(-2, HydraBasePlan.CELLARS, 4), at(-5, HydraBasePlan.CELLARS, 4), at(9, HydraBasePlan.CELLARS, 0),
			at(6, HydraBasePlan.CELLARS, -9), at(-7, HydraBasePlan.ROOMS, 5), at(6, HydraBasePlan.ROOMS, 5), at(0, HydraBasePlan.ROOMS, 6)};

	private static BlockPos at(int x, int y, int z) {
		return new BlockPos(x, y, z);
	}

	/** Null for a place of other numbers: see {@link Layout}. */
	public static HydraBaseRooms of(BlockPos radio, Layout layout) {
		if (layout == null || layout.caches().isEmpty()) return null;
		// The scepter is three to the west of the radio; the middle of the place as much, and fourteen to the south.
		BlockPos chest = layout.caches().getFirst().at(), east = new BlockPos(-chest.getX() / RADIO_X, 0, -chest.getZ() / RADIO_X), middle = layout.origin().offset(east.multiply(RADIO_X));
		return new HydraBaseRooms(radio, east, new BlockPos(middle.getX() / -RADIO_Z, 0, middle.getZ() / -RADIO_Z));
	}

	/** In the world. */
	public BlockPos at(BlockPos drawn) {
		return radio.offset(east.multiply(drawn.getX() - RADIO_X)).offset(south.multiply(drawn.getZ() - RADIO_Z)).above(drawn.getY() - HydraBasePlan.CELLARS);
	}

	/** Where the one who receives there stands. */
	public BlockPos host() {
		return at(HOST);
	}

	/** And which way he looks. */
	public float facing() {
		BlockPos to = at(ENTRY).subtract(host());
		return (float) Math.toDegrees(Math.atan2(-to.getX(), to.getZ()));
	}

	/** The middle of each cell, in front of its door. */
	public List<BlockPos> cells() {
		return Arrays.stream(HydraBasePlan.DOORS).mapToObj(door -> at(cell(door))).toList();
	}

	static BlockPos cell(int door) {
		return new BlockPos(-9, HydraBasePlan.CELLARS, door);
	}

	public List<BlockPos> inside() {
		return Arrays.stream(INSIDE).map(this::at).toList();
	}
}
