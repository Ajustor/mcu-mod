package com.mcumod.core.progression;

import com.mcumod.core.abilities.ResourceType;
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
	/** What each generator adds to it in a suit, and what a reactor can spare in the air, the thrusters taking 1.5: then what a generator adds. */
	private static final float GENERATOR = 0.5f, ALOFT = 0.2f, ALOFT_GENERATOR = 0.1f;
	/** The nanotech one gives more than any suit can burn: it never comes down for want of energy. */
	private static final float ENDLESS = 6f;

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

	/**
	 * What comes back each tick. Little in the air, where the thrusters take nearly all of it.
	 *
	 * @param reactor what powers them
	 * @param worth   how many times less of the gauge everything takes with it, {@link ArcReactor#worth}
	 */
	public float refill(ArcReactor reactor, float worth, boolean suited, boolean flying) {
		return refill(reactor, worth, suited, flying, 0);
	}

	/** @param push how far the flight is pushed, 0 to 1: at the end, not even the best reactor gives back more in the air than the first */
	public float refill(ArcReactor reactor, float worth, boolean suited, boolean flying, float push) {
		float ground = ResourceType.ARC_ENERGY.max() / reactor.fill * (1 + GENERATOR * trickle);
		if (!suited) return Math.max(ground, FREE * (1 + 0.5f * coil));
		if (!flying) return ground;
		float aloft = ALOFT + ALOFT_GENERATOR * trickle;
		return (reactor == ArcReactor.NANOTECH ? ENDLESS + (aloft - ENDLESS) * push : aloft) / worth;
	}
}
