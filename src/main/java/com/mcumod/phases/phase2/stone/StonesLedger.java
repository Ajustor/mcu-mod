package com.mcumod.phases.phase2.stone;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;

/**
 * Which stones of a world were found, by ordinal of {@link InfinityStone}, and where each was last seen. No game rule here, so
 * that it can be tested alone.
 */
public record StonesLedger(Map<Integer, Seen> seen) {

	/** @param who nobody in particular when empty */
	public record Seen(String who, String dimension, int x, int y, int z) {
		private static final Codec<Seen> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("who").forGetter(Seen::who), Codec.STRING.fieldOf("dimension").forGetter(Seen::dimension),
				Codec.INT.fieldOf("x").forGetter(Seen::x), Codec.INT.fieldOf("y").forGetter(Seen::y), Codec.INT.fieldOf("z").forGetter(Seen::z)).apply(i, Seen::new));

		public boolean isAt(Seen other) {
			return dimension.equals(other.dimension) && x == other.x && y == other.y && z == other.z;
		}

		/** Little enough changed for nobody to care. */
		boolean isNear(Seen other) {
			return who.equals(other.who) && dimension.equals(other.dimension) && Math.abs(x - other.x) + Math.abs(y - other.y) + Math.abs(z - other.z) < 16;
		}
	}

	public static final StonesLedger EMPTY = new StonesLedger(Map.of());
	public static final Codec<StonesLedger> CODEC = Codec.unboundedMap(Codec.STRING.xmap(Integer::parseInt, String::valueOf), Seen.CODEC).xmap(StonesLedger::new, StonesLedger::seen);

	public StonesLedger {
		seen = Map.copyOf(seen);
	}

	public boolean isFound(int stone) {
		return seen.containsKey(stone);
	}

	/** The same one when there is nothing new worth writing down. */
	public StonesLedger with(int stone, Seen at) {
		Seen before = seen.get(stone);
		if (before != null && before.isNear(at)) return this;
		return moved(stone, at);
	}

	/** To the block. */
	public StonesLedger moved(int stone, Seen at) {
		Map<Integer, Seen> all = new HashMap<>(seen);
		all.put(stone, at);
		return new StonesLedger(all);
	}

	public StonesLedger without(int stone) {
		Map<Integer, Seen> all = new HashMap<>(seen);
		return all.remove(stone) == null ? this : new StonesLedger(all);
	}
}
