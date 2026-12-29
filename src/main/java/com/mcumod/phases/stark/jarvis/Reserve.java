package com.mcumod.phases.stark.jarvis;

import static com.mcumod.phases.stark.StarkPower.JARVIS_CAPACITY;
import static com.mcumod.phases.stark.StarkPower.JARVIS_RATE;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The minute a server lasts without current. It is filled, slowly, with what comes beyond the needs of the server; one that went out has to have
 * some of it before it starts again, or a trickle would have it on and off all the time. No world here, unit-tested.
 */
final class Reserve {

	/** Ticks: when it is full; what it takes to start again. */
	static final int FULL = 1200, START = 200;
	/** Ticks of reserve gained in one, at most. */
	private static final int CHARGE = 4;

	enum Event {
		NONE,
		/** There is no current any more. Said again only once it had really come back. */
		STARTED,
		/** Nothing is left. */
		OUT,
		BACK
	}

	/** @param used of the current there was */
	record Turn(long used, Event event) {
	}

	private ServerState state = ServerState.OFF;
	/** Ticks left; ticks of current without a break. */
	private int left, steady;
	private boolean armed;

	ServerState state() {
		return state;
	}

	int left() {
		return left;
	}

	/** @param stored current there is to live on */
	Turn tick(long stored) {
		long used = 0;
		Event event = Event.NONE;
		if (state != ServerState.OFF) {
			if (stored >= (state == ServerState.ON ? JARVIS_RATE : JARVIS_CAPACITY / 2)) {
				state = ServerState.ON;
				used = JARVIS_RATE;
				steady = Math.min(steady + 1, FULL);
			} else {
				steady = 0;
				if (state == ServerState.ON && armed) {
					event = Event.STARTED;
					armed = false;
				}
				state = ServerState.RESERVE;
				if (left > 0) left--;
				if (left == 0) {
					state = ServerState.OFF;
					event = Event.OUT;
				}
			}
		}
		if (state != ServerState.RESERVE) {
			int more = (int) Math.clamp((stored - used - JARVIS_CAPACITY / 2) / JARVIS_RATE, 0, Math.min(CHARGE, FULL - left));
			left += more;
			used += more * JARVIS_RATE;
			if (left >= FULL / 2 || steady >= FULL / 2) armed = true;
			if (state == ServerState.OFF && left >= START) {
				state = ServerState.ON;
				event = Event.BACK;
			}
		}
		return new Turn(used, event);
	}

	void write(ValueOutput out) {
		out.putInt("Reserve", left);
		out.putInt("ReserveState", state.ordinal());
		out.putBoolean("ReserveArmed", armed);
	}

	void read(ValueInput in) {
		left = Math.clamp(in.getIntOr("Reserve", 0), 0, FULL);
		int was = in.getIntOr("ReserveState", ServerState.OFF.ordinal());
		state = was == ServerState.ON.ordinal() ? ServerState.ON : was == ServerState.RESERVE.ordinal() ? ServerState.RESERVE : ServerState.OFF;
		armed = in.getBooleanOr("ReserveArmed", false);
	}
}
