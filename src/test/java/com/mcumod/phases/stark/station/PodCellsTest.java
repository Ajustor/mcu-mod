package com.mcumod.phases.stark.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class PodCellsTest {

	private static final BlockPos CORNER = new BlockPos(-3, 70, 5);

	@Test
	void eachOfThemKnowsWhereEverythingIs() {
		for (Direction front : Direction.Plane.HORIZONTAL) {
			List<BlockPos> all = PodCells.all(CORNER);
			assertEquals(12, new HashSet<>(all).size());
			BlockPos main = CORNER.offset(PodCells.mainX(front), 0, PodCells.mainZ(front));
			for (BlockPos pos : all) assertEquals(main, PodCells.main(pos, pos.getX() - CORNER.getX(), pos.getY() - CORNER.getY(), pos.getZ() - CORNER.getZ(), front), front + " " + pos);
			assertEquals(CORNER, PodCells.corner(main, front));
			assertTrue(!PodCells.isBack(PodCells.mainX(front), PodCells.mainZ(front), front), front + ": in front");
		}
	}

	/** One can walk around it with a cable: two at the back, one on each side. */
	@Test
	void fourSocketsAllOutwards() {
		for (Direction front : Direction.Plane.HORIZONTAL) {
			int[] by = new int[6];
			for (BlockPos pos : PodCells.all(CORNER)) for (Direction side : Direction.values()) {
				if (!PodCells.isSocket(pos.getX() - CORNER.getX(), pos.getY() - CORNER.getY(), pos.getZ() - CORNER.getZ(), front, side)) continue;
				assertTrue(!PodCells.all(CORNER).contains(pos.relative(side)), "outwards");
				assertEquals(CORNER.getY(), pos.getY());
				by[side.ordinal()]++;
			}
			assertEquals(2, by[front.getOpposite().ordinal()], front + ": behind");
			assertEquals(1, by[front.getClockWise().ordinal()], front + ": on one side");
			assertEquals(1, by[front.getCounterClockWise().ordinal()], front + ": on the other");
			assertEquals(4, by[0] + by[1] + by[2] + by[3] + by[4] + by[5]);
		}
	}

	/** Whoever puts it down has the block they click on in front, and the rest beyond it. */
	@Test
	void itIsPutDownAwayFromThem() {
		BlockPos clicked = new BlockPos(0, 0, 0);
		for (Direction front : Direction.Plane.HORIZONTAL) for (boolean right : new boolean[]{true, false}) {
			List<BlockPos> all = PodCells.all(PodCells.cornerFrom(clicked, front, right));
			assertTrue(all.contains(clicked) && all.contains(clicked.relative(front.getOpposite())), front + " " + right);
			assertTrue(!all.contains(clicked.relative(front)), "not towards them");
		}
	}
}
