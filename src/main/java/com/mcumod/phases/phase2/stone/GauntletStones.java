package com.mcumod.phases.phase2.stone;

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
 */
public record GauntletStones(int set, int selected, int previous) {

	public static final int STONES = 6, ALL = (1 << STONES) - 1;
	public static final GauntletStones EMPTY = new GauntletStones(0, 0);

	public GauntletStones(int set, int selected) {
		this(set, selected, selected);
	}

	public static final Codec<GauntletStones> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.intRange(0, ALL).fieldOf("set").forGetter(GauntletStones::set),
			Codec.intRange(0, STONES - 1).fieldOf("selected").forGetter(GauntletStones::selected),
			Codec.intRange(0, STONES - 1).optionalFieldOf("previous").forGetter(stones -> java.util.Optional.of(stones.previous)))
			.apply(i, (set, selected, previous) -> new GauntletStones(set, selected, previous.orElse(selected))));
	public static final StreamCodec<ByteBuf, GauntletStones> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, GauntletStones::set, ByteBufCodecs.VAR_INT, GauntletStones::selected, ByteBufCodecs.VAR_INT, GauntletStones::previous, GauntletStones::new);

	/** Those, the first of them in use. */
	public static GauntletStones of(int set) {
		return set == 0 ? EMPTY : new GauntletStones(set, Integer.numberOfTrailingZeros(set));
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
		return new GauntletStones(set | 1 << stone, stone, isEmpty() || stone == selected ? stone : selected);
	}

	public GauntletStones without(int stone) {
		GauntletStones left = new GauntletStones(set & ~(1 << stone), selected, previous);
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
		return stone < 0 || stone >= STONES || stone == selected || !has(stone) ? this : new GauntletStones(set, stone, selected);
	}

	/** The one in use before, or the following one if that was taken out. */
	public GauntletStones back() {
		return previous != selected && has(previous) ? select(previous) : next();
	}
}
