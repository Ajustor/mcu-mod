package com.mcumod.phases.stark.jarvis;

import com.mcumod.McuMod;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * What a machine says at the very moment it is asked: a reading is never kept to be given again later.
 *
 * @param kind     of machine, {@code mcu:arc_generator}; whoever does not know it can still show the measures
 * @param measures the one that matters most first
 * @param troubles what is wrong with it right now; each is told once by {@link JarvisBases#ALERT}
 */
public record Reading(State state, Identifier kind, List<Measure> measures, List<Identifier> troubles) {

	public enum State {
		KNOWN,
		/** Its land is not loaded, or it cannot be looked at without changing it. */
		UNKNOWN,
		/** There is nothing there to read. */
		NOTHING,
		/** The server has no current, and its sensors with it. */
		OFF
	}

	private static final Identifier NONE = McuMod.id("none");
	public static final Reading UNKNOWN = new Reading(State.UNKNOWN, NONE, List.of(), List.of()), NOTHING = new Reading(State.NOTHING, NONE, List.of(), List.of()),
			OFF = new Reading(State.OFF, NONE, List.of(), List.of());

	public static final StreamCodec<RegistryFriendlyByteBuf, Reading> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT.map(i -> State.values()[Math.clamp(i, 0, State.values().length - 1)], State::ordinal), Reading::state, Identifier.STREAM_CODEC, Reading::kind,
			Measure.STREAM_CODEC.apply(ByteBufCodecs.list(16)), Reading::measures, Identifier.STREAM_CODEC.apply(ByteBufCodecs.list(16)), Reading::troubles, Reading::new);

	public Reading {
		measures = List.copyOf(measures);
		troubles = List.copyOf(troubles);
	}

	public static Reading of(Identifier kind, List<Measure> measures, List<Identifier> troubles) {
		return new Reading(State.KNOWN, kind, measures, troubles);
	}

	public boolean isKnown() {
		return state == State.KNOWN;
	}

	/** Null if it does not say that. */
	public Measure measure(Identifier id) {
		return measures.stream().filter(measure -> measure.id().equals(id)).findFirst().orElse(null);
	}
}
