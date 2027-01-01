package com.mcumod.assistant;

import java.util.List;

/**
 * What a base is asked, as far as a sentence says it. Nothing here is certain: the server of the base knows what there is, and who may.
 *
 * @param names the relays, sensors or routines it may be about, as they were named; more than one when it is not clear which, unless {@code all}
 * @param all   every one of them is meant
 * @param level for {@link Kind#LEVEL}, 0 to 15; {@link #NONE} when it was not said, or makes no sense
 * @param about for {@link Kind#SUITS} and {@link Kind#MAKE_SUIT} the suit, {@code mark43}, for {@link Kind#MACHINE} one of {@link #MACHINES}, for {@link Kind#NOWHERE} what was named; empty otherwise
 */
public record BaseRequest(Kind kind, List<String> names, boolean all, int level, String about) {

	public enum Kind {
		/** Of relays. */
		ON, OFF, TOGGLE, LEVEL,
		/** How the things of that name are: a sensor, or a relay. */
		DEVICE,
		/** How the machines of that kind are, whatever their sensors are called. */
		MACHINE,
		/** How the base is; how the suits are, or one of them. */
		BASE, SUITS,
		ROUTINE,
		/** Its production line: a suit is to be made, how far it is, no more of it. */
		MAKE_SUIT, MAKING, STOP_MAKING,
		/** Things to be made in its workshop, as many as the level says, {@code all} once that was agreed to; how many are left. The names are their ids. */
		CRAFT, STOCK,
		/** One of the first suits is to wait in a platform or a ring: the one of that name, or of that kind, see {@link #PLATFORM}. */
		PREPARE,
		/** Something was to be done to a thing that nobody knows here. */
		NOWHERE,
		/** Said to the base, and not understood. */
		UNKNOWN,
		/** Only its name, or a greeting. */
		HELLO;

		public boolean isCommand() {
			return this == ON || this == OFF || this == TOGGLE || this == LEVEL;
		}
	}

	public static final int NONE = -1;
	/** Instead of a level, for {@link Kind#PREPARE}. */
	public static final int PLATFORM = 0, RING = 1;
	public static final List<String> MACHINES = List.of("generator", "motor", "container", "energy_storage");

	public BaseRequest {
		names = List.copyOf(names);
	}

	static BaseRequest of(Kind kind) {
		return new BaseRequest(kind, List.of(), false, NONE, "");
	}

	static BaseRequest of(Kind kind, List<String> names, boolean all) {
		return new BaseRequest(kind, names, all, NONE, "");
	}

	static BaseRequest about(Kind kind, String about) {
		return new BaseRequest(kind, List.of(), false, NONE, about);
	}

	public static BaseRequest hello() {
		return of(Kind.HELLO);
	}

	public static BaseRequest unknown() {
		return of(Kind.UNKNOWN);
	}

	/** The same, about these alone. */
	public BaseRequest with(List<String> chosen) {
		return new BaseRequest(kind, chosen, true, level, about);
	}

	public BaseRequest with(int much) {
		return new BaseRequest(kind, names, all, much, about);
	}
}
