package com.mcumod.core.energy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a shield has left. It is written down only when it is struck: in between, what it regained is reckoned from the time, the same on
 * both sides.
 *
 * @param charge what was left at the time {@code at}
 * @param at     game time of the last blow
 * @param broken it had nothing left then: it is down until it has regained enough
 */
public record EnergyReserve(float charge, long at, boolean broken) {

	/**
	 * @param capacity when full
	 * @param recharge regained each tick
	 * @param delay    ticks without a blow before it regains anything
	 * @param returns  part of the capacity a broken shield needs to come back, 0 to 1
	 */
	public record Rules(float capacity, float recharge, int delay, float returns) {

		public static final Codec<Rules> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.FLOAT.fieldOf("capacity").forGetter(Rules::capacity),
				Codec.FLOAT.fieldOf("recharge").forGetter(Rules::recharge),
				Codec.INT.fieldOf("delay").forGetter(Rules::delay),
				Codec.FLOAT.fieldOf("returns").forGetter(Rules::returns)).apply(i, Rules::new));
		public static final StreamCodec<ByteBuf, Rules> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Rules::capacity,
				ByteBufCodecs.FLOAT, Rules::recharge, ByteBufCodecs.VAR_INT, Rules::delay, ByteBufCodecs.FLOAT, Rules::returns, Rules::new);

		public Rules {
			if (capacity <= 0) throw new IllegalArgumentException("A shield without capacity");
		}

		/** Ticks from the blow that breaks it to its return. */
		public int absence() {
			return recharge <= 0 ? Integer.MAX_VALUE : delay + (int) Math.ceil(returns * capacity / recharge);
		}
	}

	public static final Codec<EnergyReserve> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.FLOAT.fieldOf("charge").forGetter(EnergyReserve::charge),
			Codec.LONG.fieldOf("at").forGetter(EnergyReserve::at),
			Codec.BOOL.fieldOf("broken").forGetter(EnergyReserve::broken)).apply(i, EnergyReserve::new));
	public static final StreamCodec<ByteBuf, EnergyReserve> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, EnergyReserve::charge,
			ByteBufCodecs.VAR_LONG, EnergyReserve::at, ByteBufCodecs.BOOL, EnergyReserve::broken, EnergyReserve::new);

	public static EnergyReserve full(Rules rules, long now) {
		return new EnergyReserve(rules.capacity(), now, false);
	}

	public float chargeAt(Rules rules, long now) {
		long regained = Math.max(0, now - at - rules.delay());
		return (float) Math.min(rules.capacity(), charge + (double) regained * rules.recharge());
	}

	/** 0 to 1. */
	public float left(Rules rules, long now) {
		return chargeAt(rules, now) / rules.capacity();
	}

	/** Whether it stops anything. */
	public boolean holds(Rules rules, long now) {
		return !broken || now - at >= rules.absence();
	}

	/** Struck: what is left, broken if that is nothing. A shield that is down feels nothing. */
	public EnergyReserve struck(Rules rules, long now, float amount) {
		if (!holds(rules, now) || amount <= 0) return this;
		float left = chargeAt(rules, now) - amount;
		return left > 0 ? new EnergyReserve(left, now, false) : new EnergyReserve(0, now, true);
	}

	/** When it last came back or went down, if it was ever broken; -1 otherwise. */
	public long turned(Rules rules, long now) {
		return !broken ? -1 : holds(rules, now) ? at + rules.absence() : at;
	}
}
