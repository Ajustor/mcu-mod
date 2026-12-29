package com.mcumod.phases.stark.jarvis.talk;

import com.mcumod.assistant.BaseRequest;
import com.mcumod.assistant.BaseRequest.Kind;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;

/**
 * Two players in the same room, both with a microphone: one sentence reaches the base twice. Only the first of them counts, or a door told to
 * change would change twice. No world here, unit-tested.
 */
final class Echoes {

	/** Ticks between two microphones that heard the same thing, at most. */
	static final int LATE = 30;

	private BaseRequest last;
	private UUID by;
	private Set<UUID> near = Set.of();
	private long at;

	/** Whether this was said by somebody else just before, to whom whoever asks was close enough to hear the answer. */
	boolean isOne(BaseRequest request, UUID who, long now) {
		if (last == null || who.equals(by) || !near.contains(who) || now < at || now - at > LATE) return false;
		// A microphone further away makes less of it.
		return request.equals(last) || request.kind() == Kind.UNKNOWN || request.kind() == Kind.NOWHERE || request.kind() == Kind.HELLO;
	}

	void answered(BaseRequest request, UUID who, Collection<UUID> heard, long now) {
		last = request;
		by = who;
		near = Set.copyOf(heard);
		at = now;
	}
}
