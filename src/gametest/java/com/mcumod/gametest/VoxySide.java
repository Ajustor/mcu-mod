package com.mcumod.gametest;

import com.mcumod.client.render.energy.VoxyVeil;
import me.cortex.voxy.client.core.IVoxyRenderSystemHolder;
import me.cortex.voxy.common.world.WorldEngine;
import me.cortex.voxy.common.world.WorldSection;
import me.cortex.voxy.common.world.other.Mapper;
import me.cortex.voxy.commonImpl.VoxyCommon;
import net.minecraft.core.BlockPos;

/** What {@link WakandaScenes} asks of Voxy itself. Only loaded along with it. */
final class VoxySide {

	private VoxySide() {
	}

	/** What it has yet to look at. */
	static int work() {
		return VoxyCommon.getInstance() == null ? 0 : VoxyCommon.getInstance().getIngestService().getTaskCount();
	}

	/** How many cubes of that size are not air from there up, as it remembers them and as it is given them to draw. */
	static int[] above(BlockPos from, int reach, int level) {
		WorldEngine engine = IVoxyRenderSystemHolder.getNullable().getEngine();
		int[] counts = new int[2];
		int low = (from.getY() >> level) + 1, side = 5 + level;
		for (int x = from.getX() - reach >> side; x <= from.getX() + reach >> side; x++) for (int z = from.getZ() - reach >> side; z <= from.getZ() + reach >> side; z++) for (int y = from.getY() >> side; y <= from.getY() + 96 >> side; y++) {
			WorldSection piece = engine.acquireIfExists(level, x, y, z);
			if (piece == null) continue;
			long[] real = piece._unsafeGetRawDataArray(), seen = VoxyVeil.seen(engine, piece, real);
			for (int i = 0; i < 1 << 15; i++) {
				int cx = (x << 5) + (i & 31), cy = (y << 5) + (i >> 10), cz = (z << 5) + (i >> 5 & 31);
				if (cy < low || Math.abs((cx << level) - from.getX()) > reach || Math.abs((cz << level) - from.getZ()) > reach) continue;
				if (!Mapper.isAir(real[i])) counts[0]++;
				if (!Mapper.isAir(seen[i])) counts[1]++;
			}
			piece.release();
		}
		return counts;
	}
}
