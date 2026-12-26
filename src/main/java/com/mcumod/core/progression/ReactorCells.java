package com.mcumod.core.progression;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What was added to the reactor in someone's chest, and with it how long it lasts and how fast it fills up again. It
 * stays when the reactor is changed for a better one.
 *
 * <p>The gauge always goes from 0 to 1000: a bigger store is one that everything takes less from.
 */
public record ReactorCells(int store, int coil, int trickle) {

	public static final int MOST = 3;
	public static final ReactorCells NONE = new ReactorCells(0, 0, 0);

	/** What a full gauge is worth, the reactor and its cells apart. */
	private static final float RESERVE = 2.5f;
	/** A tick, without a suit: full again in about half a minute. */
	private static final float FREE = 1.5f;
	/** A tick, in a suit, and what each generator adds to it. */
	private static final float WORN = 0.1f, GENERATOR = 0.1f;

	private static final Codec<Integer> LEVEL = Codec.INT.xmap(n -> Math.clamp(n, 0, MOST), n -> n);
	public static final Codec<ReactorCells> CODEC = RecordCodecBuilder.create(i -> i.group(
			LEVEL.optionalFieldOf("store", 0).forGetter(ReactorCells::store),
			LEVEL.optionalFieldOf("coil", 0).forGetter(ReactorCells::coil),
			LEVEL.optionalFieldOf("trickle", 0).forGetter(ReactorCells::trickle)).apply(i, ReactorCells::new));
	public static final StreamCodec<ByteBuf, ReactorCells> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, ReactorCells::store, ByteBufCodecs.VAR_INT, ReactorCells::coil,
			ByteBufCodecs.VAR_INT, ReactorCells::trickle, ReactorCells::new);

	public enum Kind {
		STORE, COIL, TRICKLE
	}

	public int level(Kind kind) {
		return switch (kind) {
			case STORE -> store;
			case COIL -> coil;
			case TRICKLE -> trickle;
		};
	}

	/** One more of these. The same when there is no room left. */
	public ReactorCells with(Kind kind) {
		if (level(kind) >= MOST) return this;
		return new ReactorCells(store + (kind == Kind.STORE ? 1 : 0), coil + (kind == Kind.COIL ? 1 : 0), trickle + (kind == Kind.TRICKLE ? 1 : 0));
	}

	/** Everything that takes energy takes that many times less of the gauge. */
	public float worth(ArcReactor reactor) {
		return RESERVE * reactor.output * (1 + 0.25f * store);
	}

	/** What comes back each tick. Nothing in the air: the thrusters take it all. */
	public float refill(boolean suited, boolean flying) {
		if (!suited) return FREE * (1 + 0.5f * coil);
		return flying ? 0 : WORN + GENERATOR * trickle;
	}
}
