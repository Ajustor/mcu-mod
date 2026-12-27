package com.mcumod.client.render.energy;

import com.mcumod.core.energy.DomeGround;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;

/** The ground of the domes that hide a place whole, as the server told it, and which pieces of terrain that takes away. */
public final class ClearLand {

	/**
	 * @param hidden pieces of terrain that are not drawn as they are
	 * @param open   those one sees through
	 */
	record Land(DomeGround ground, LongSet hidden, LongSet open) {
	}

	private static final Map<ClientLevel, Map<BlockPos, Land>> KNOWN = new WeakHashMap<>();

	private ClearLand() {
	}

	static void told(ClientLevel level, BlockPos source, DomeGround ground) {
		KNOWN.computeIfAbsent(level, l -> new HashMap<>()).put(source, measured(ground));
	}

	/** The ground this player sees instead of what is under the dome with that source, null as long as nobody said anything about it. */
	public static DomeGround ground(ClientLevel level, BlockPos source) {
		Land land = of(level, source);
		return land == null ? null : land.ground;
	}

	/** Null as long as nobody said anything about it. */
	static Land of(ClientLevel level, BlockPos source) {
		Map<BlockPos, Land> known = KNOWN.get(level);
		return known == null ? null : known.get(source);
	}

	/** How far around what changes something else may: what stands beside it shows a side that was hidden, the crowns of trees reach farther, and higher. */
	private static final int BESIDE = 1, CROWN = 5, TOP = 16;

	private static Land measured(DomeGround ground) {
		LongOpenHashSet hidden = new LongOpenHashSet(), open = new LongOpenHashSet();
		for (int column = 0; column < ground.size() * ground.size(); column++) {
			if (!ground.changes(column)) continue;
			int x = ground.minX() + column % ground.size(), z = ground.minZ() + column / ground.size(), low = ground.lowest(column), high = ground.highest(column);
			if (low > high) continue;
			for (int sx = x - CROWN >> 4; sx <= x + CROWN >> 4; sx++) for (int sz = z - CROWN >> 4; sz <= z + CROWN >> 4; sz++) for (int sy = low - BESIDE >> 4; sy <= high + TOP >> 4; sy++) hidden.add(SectionPos.asLong(sx, sy, sz));
			int air = ground.floor(column) == DomeGround.NONE ? low : Math.max(low, ground.floor(column) + 1);
			for (int sy = air >> 4; sy <= high >> 4 && air <= high; sy++) open.add(SectionPos.asLong(x >> 4, sy, z >> 4));
		}
		return new Land(ground, hidden, open);
	}
}
