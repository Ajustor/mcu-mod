package com.mcumod.phases.stark.jarvis.talk;

import com.mcumod.phases.stark.jarvis.DeviceNames;
import com.mcumod.phases.stark.jarvis.JarvisPayloads;
import com.mcumod.phases.stark.jarvis.RelaySignal;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/** Several things done one after the other when its name is said: "night mode". No world here, unit-tested. */
public record Routine(String name, List<Step> steps) {

	/** Steps of one, at most. */
	public static final int STEPS = 12;

	/** What a step does. */
	public enum Kind implements StringRepresentable {

		/** To a relay. */
		ON, OFF, TOGGLE, LEVEL,
		/** To a suit of whoever has it done: it comes to them, goes home, or follows and protects them. Only its owner's suits listen to a base. */
		SUIT_CALL, SUIT_HOME, SUIT_PROTECT;

		static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
		private static final Kind[] ALL = values();
		static final StreamCodec<ByteBuf, Kind> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(i -> ALL[Math.clamp(i, 0, ALL.length - 1)], Kind::ordinal);

		public boolean isSuit() {
			return this == SUIT_CALL || this == SUIT_HOME || this == SUIT_PROTECT;
		}

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/**
	 * One of the things it does.
	 *
	 * @param relay where the relay is, whatever it is called by then; the origin for a suit
	 * @param level 0 to 15, for {@link Kind#LEVEL}
	 * @param suit  {@code mark43}, or empty for whichever answers; empty for a relay
	 */
	public record Step(Kind kind, BlockPos relay, int level, String suit) {

		static final Codec<Step> CODEC = RecordCodecBuilder.create(i -> i.group(Kind.CODEC.fieldOf("kind").forGetter(Step::kind), BlockPos.CODEC.optionalFieldOf("relay", BlockPos.ZERO).forGetter(Step::relay),
				Codec.INT.optionalFieldOf("level", 0).forGetter(Step::level), Codec.STRING.optionalFieldOf("suit", "").forGetter(Step::suit)).apply(i, Step::new));
		static final StreamCodec<ByteBuf, Step> STREAM_CODEC = StreamCodec.composite(Kind.STREAM_CODEC, Step::kind, BlockPos.STREAM_CODEC, Step::relay, ByteBufCodecs.VAR_INT, Step::level,
				ByteBufCodecs.stringUtf8(16), Step::suit, Step::new);

		public Step {
			relay = kind.isSuit() ? BlockPos.ZERO : relay.immutable();
			level = kind == Kind.LEVEL ? Math.clamp(level, 0, RelaySignal.FULL) : 0;
			suit = kind.isSuit() && suit.matches("mark\\d{1,4}") ? suit : "";
		}

		/** @param kind {@link Kind#ON}, {@link Kind#OFF} or {@link Kind#TOGGLE} */
		public static Step relay(Kind kind, BlockPos relay) {
			return new Step(kind, relay, 0, "");
		}

		public static Step level(BlockPos relay, int level) {
			return new Step(Kind.LEVEL, relay, level, "");
		}

		public static Step suit(Kind kind, String suit) {
			return new Step(kind, BlockPos.ZERO, 0, suit);
		}
	}

	static final Codec<Routine> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("name").forGetter(Routine::name), Step.CODEC.listOf().optionalFieldOf("steps", List.of()).forGetter(Routine::steps))
			.apply(i, Routine::new));
	public static final StreamCodec<ByteBuf, Routine> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(JarvisPayloads.TEXT), Routine::name, Step.STREAM_CODEC.apply(ByteBufCodecs.list(STEPS)), Routine::steps, Routine::new);

	/** Named as relays are, see {@link DeviceNames#clean}: empty if nobody could say it. Steps beyond the last one there is room for are left out. */
	public Routine {
		name = DeviceNames.clean(name);
		steps = List.copyOf(steps.size() > STEPS ? steps.subList(0, STEPS) : steps);
	}

	/** Two names with the same key are the same one. */
	String key() {
		return DeviceNames.key(name);
	}
}
