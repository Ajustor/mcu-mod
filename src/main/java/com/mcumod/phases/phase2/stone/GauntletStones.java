package com.mcumod.phases.phase2.stone;

import com.mcumod.phases.multiverse.UniverseRules;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What the Infinity Gauntlet holds. No game rule here, so that it can be tested alone.
 *
 * @param set      one bit per stone, by ordinal of {@link InfinityStone}
 * @param selected ordinal of the stone whose powers answer the keys; meaningless while empty
 * @param previous the one that did before it, which may be gone since; the same one for none
 * @param origins  two bits per stone: the universe it comes from, 0 for ours
 */
public record GauntletStones(int set, int selected, int previous, int origins) {

	public static final int STONES = 6, ALL = (1 << STONES) - 1;
	public static final GauntletStones EMPTY = new GauntletStones(0, 0);
	private static final int ORIGINS = (1 << 2 * STONES) - 1;

	public GauntletStones(int set, int selected) {
		this(set, selected, selected, 0);
	}

	public GauntletStones(int set, int selected, int previous) {
		this(set, selected, previous, 0);
	}

	public static final Codec<GauntletStones> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.intRange(0, ALL).fieldOf("set").forGetter(GauntletStones::set),
			Codec.intRange(0, STONES - 1).fieldOf("selected").forGetter(GauntletStones::selected),
			Codec.intRange(0, STONES - 1).optionalFieldOf("previous").forGetter(stones -> java.util.Optional.of(stones.previous)),
			Codec.intRange(0, ORIGINS).optionalFieldOf("origins", 0).forGetter(GauntletStones::origins))
			.apply(i, (set, selected, previous, origins) -> new GauntletStones(set, selected, previous.orElse(selected), origins)));
	public static final StreamCodec<ByteBuf, GauntletStones> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, GauntletStones::set, ByteBufCodecs.VAR_INT, GauntletStones::selected, ByteBufCodecs.VAR_INT, GauntletStones::previous,
			ByteBufCodecs.VAR_INT, GauntletStones::origins, GauntletStones::new);

	/** Those, the first of them in use. @param packed see {@link #pack} */
	public static GauntletStones of(int packed) {
		int set = packed & ALL, first = Integer.numberOfTrailingZeros(set);
		return set == 0 ? EMPTY : new GauntletStones(set, first, first, packed >> STONES & ORIGINS);
	}

	/** In one number: one bit per stone, then where each comes from. */
	public int pack() {
		return set | origins << STONES;
	}

	/** The universe that stone comes from. The bits may have been written by hand: there is no fourth one. */
	public int universe(int stone) {
		return UniverseRules.orOurs(origins >> 2 * stone & 3);
	}

	/** All six, and every one of them from that universe: only those obey together, and only there. */
	public boolean isCompleteFrom(int universe) {
		if (!isComplete()) return false;
		for (int i = 0; i < STONES; i++) if (universe(i) != universe) return false;
		return true;
	}

	public boolean has(int stone) {
		return (set & 1 << stone) != 0;
	}

	public boolean isEmpty() {
		return set == 0;
	}

	public boolean isComplete() {
		return set == ALL;
	}

	/** One more stone, ready to be used at once. */
	public GauntletStones with(int stone) {
		return with(stone, 0);
	}

	/** @param universe the one it comes from */
	public GauntletStones with(int stone, int universe) {
		return new GauntletStones(set | 1 << stone, stone, isEmpty() || stone == selected ? stone : selected, origins & ~(3 << 2 * stone) | universe << 2 * stone);
	}

	public GauntletStones without(int stone) {
		GauntletStones left = new GauntletStones(set & ~(1 << stone), selected, previous, origins & ~(3 << 2 * stone));
		return left.isEmpty() ? EMPTY : left.has(selected) ? left : left.next();
	}

	/** The following stone that is really there. */
	public GauntletStones next() {
		for (int i = 1; i <= STONES; i++) {
			int stone = (selected + i) % STONES;
			if (has(stone)) return select(stone);
		}
		return this;
	}

	/** That one, if it is there. */
	public GauntletStones select(int stone) {
		return stone < 0 || stone >= STONES || stone == selected || !has(stone) ? this : new GauntletStones(set, stone, selected, origins);
	}

	/** The one in use before, or the following one if that was taken out. */
	public GauntletStones back() {
		return previous != selected && has(previous) ? select(previous) : next();
	}
}
