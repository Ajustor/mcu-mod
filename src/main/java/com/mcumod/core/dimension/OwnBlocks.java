package com.mcumod.core.dimension;

import com.mojang.serialization.Codec;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.LongStream;
import net.minecraft.core.BlockPos;

/** In a chunk of the Mirror Dimension, the places that no longer hold what was reflected there. One bit per block. */
public final class OwnBlocks {

	public static final Codec<OwnBlocks> CODEC = Codec.unboundedMap(Codec.STRING, Codec.LONG_STREAM).xmap(OwnBlocks::new, OwnBlocks::save);

	private final Map<Integer, BitSet> sections = new HashMap<>();

	public OwnBlocks() {
	}

	private OwnBlocks(Map<String, LongStream> saved) {
		saved.forEach((y, bits) -> sections.put(Integer.parseInt(y), BitSet.valueOf(bits.toArray())));
	}

	private Map<String, LongStream> save() {
		Map<String, LongStream> out = new HashMap<>();
		sections.forEach((y, bits) -> out.put(Integer.toString(y), Arrays.stream(bits.toLongArray())));
		return out;
	}

	private static int index(BlockPos pos) {
		return (pos.getY() & 15) << 8 | (pos.getZ() & 15) << 4 | pos.getX() & 15;
	}

	public boolean contains(BlockPos pos) {
		BitSet section = sections.get(pos.getY() >> 4);
		return section != null && section.get(index(pos));
	}

	/** True if it was not there yet. */
	public boolean add(BlockPos pos) {
		BitSet section = sections.computeIfAbsent(pos.getY() >> 4, y -> new BitSet(4096));
		if (section.get(index(pos))) return false;
		section.set(index(pos));
		return true;
	}
}
