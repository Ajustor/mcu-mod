package com.mcumod.gametest;

import com.mcumod.phases.stark.power.MachineBuffer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Current out of nowhere, for the scenes that are about something else. */
final class TestPower {

	private TestPower() {
	}

	/** Fills the machine that stands there. Do it again before it runs out: a suit costs 8000, a bottle 12000. */
	static void fill(Level level, BlockPos pos) {
		if (!(level.getBlockEntity(pos) instanceof MachineBuffer.Owner machine)) throw new IllegalStateException("nothing to fill at " + pos.toShortString());
		machine.power().amount = machine.power().capacity;
	}
}
