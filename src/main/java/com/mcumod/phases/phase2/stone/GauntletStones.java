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
 */
public record GauntletStones(int set, int selected) {

	public static final int STONES = 6, ALL = (1 << STONES) - 1;
	public static final GauntletStones EMPTY = new GauntletStones(0, 0);

	public static final Codec<GauntletStones> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.intRange(0, ALL).fieldOf("set").forGetter(GauntletStones::set),
			Codec.intRange(0, STONES - 1).fieldOf("selected").forGetter(GauntletStones::selected)).apply(i, GauntletStones::new));
	public static final StreamCodec<ByteBuf, GauntletStones> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, GauntletStones::set, ByteBufCodecs.VAR_INT, GauntletStones::selected, GauntletStones::new);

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
		return new GauntletStones(set | 1 << stone, stone);
	}

	public GauntletStones without(int stone) {
		GauntletStones left = new GauntletStones(set & ~(1 << stone), selected);
		return left.isEmpty() ? EMPTY : left.has(selected) ? left : left.next();
	}

	/** The following stone that is really there. */
	public GauntletStones next() {
		for (int i = 1; i <= STONES; i++) {
			int stone = (selected + i) % STONES;
			if (has(stone)) return new GauntletStones(set, stone);
		}
		return this;
	}
}
