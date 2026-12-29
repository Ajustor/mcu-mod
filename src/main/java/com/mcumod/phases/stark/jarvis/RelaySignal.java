package com.mcumod.phases.stark.jarvis;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * How a relay is set, and what it gives. No world here, unit-tested.
 *
 * @param length   of a pulse, in ticks
 * @param strength what it gives now, 0 to 15
 * @param last     the level it goes back to when it is only told to be on
 * @param until    game time at which the pulse ends, 0 without one
 */
public record RelaySignal(RelayMode mode, int length, int strength, int last, long until) {

	public static final int FULL = 15;
	/** Ticks a pulse lasts: at most, and until it is set. */
	public static final int LONGEST = 1200, USUAL = 20;
	public static final RelaySignal NEW = new RelaySignal(RelayMode.LEVER, USUAL, 0, FULL, 0);

	public static final Codec<RelaySignal> CODEC = RecordCodecBuilder.create(i -> i.group(RelayMode.CODEC.optionalFieldOf("mode", RelayMode.LEVER).forGetter(RelaySignal::mode),
			Codec.INT.optionalFieldOf("length", USUAL).forGetter(RelaySignal::length), Codec.INT.optionalFieldOf("strength", 0).forGetter(RelaySignal::strength),
			Codec.INT.optionalFieldOf("last", FULL).forGetter(RelaySignal::last), Codec.LONG.optionalFieldOf("until", 0L).forGetter(RelaySignal::until)).apply(i, RelaySignal::new));
	public static final StreamCodec<ByteBuf, RelaySignal> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT.map(RelayMode::of, RelayMode::ordinal), RelaySignal::mode,
			ByteBufCodecs.VAR_INT, RelaySignal::length, ByteBufCodecs.VAR_INT, RelaySignal::strength, ByteBufCodecs.VAR_INT, RelaySignal::last, ByteBufCodecs.VAR_LONG, RelaySignal::until, RelaySignal::new);

	public RelaySignal {
		length = Math.clamp(length, 1, LONGEST);
		strength = Math.clamp(strength, 0, FULL);
		last = Math.clamp(last, 1, FULL);
	}

	public boolean isOn() {
		return strength > 0;
	}

	/** Told that. A pulse that has not ended starts again. */
	public RelaySignal after(RelayCommand command, long now) {
		int asked = switch (command.kind()) {
			case ON -> mode == RelayMode.LEVEL ? last : FULL;
			case OFF -> 0;
			case TOGGLE -> isOn() ? 0 : mode == RelayMode.LEVEL ? last : FULL;
			case LEVEL -> mode == RelayMode.LEVEL ? Math.clamp(command.level(), 0, FULL) : command.level() > 0 ? FULL : 0;
		};
		return new RelaySignal(mode, length, asked, mode == RelayMode.LEVEL && asked > 0 ? asked : last, mode == RelayMode.PULSE && asked > 0 ? now + length : 0);
	}

	/** At that time: a pulse may have ended meanwhile. One that would last longer than it can is from another time, and is over too. */
	public RelaySignal at(long now) {
		return until == 0 || now < until && until - now <= length ? this : new RelaySignal(mode, length, 0, last, 0);
	}

	/** It is off once it works in another way. */
	public RelaySignal with(RelayMode other) {
		return other == mode ? this : new RelaySignal(other, length, 0, last, 0);
	}

	/** From the next pulse on. */
	public RelaySignal lasting(int ticks) {
		int longer = Math.clamp(ticks, 1, LONGEST);
		return new RelaySignal(mode, longer, strength, last, until);
	}
}
