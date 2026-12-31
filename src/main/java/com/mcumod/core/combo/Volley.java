package com.mcumod.core.combo;

import java.util.List;
import java.util.Objects;

/**
 * So many blows of two players on the same one, whatever they are, at least one of each. What any two of them can do, so that everybody has
 * something to do with everybody.
 */
public record Volley(String id, int blows, int window) implements TeamCombo {

	/** Anything else is more precise. */
	@Override
	public int precision() {
		return 0;
	}

	@Override
	public List<Deed> prepared(Deed now, List<Deed> past) {
		if (now.way() != Deed.Way.HIT || now.whom() == null) return List.of();
		long own = turns(now.who(), now, past, now.turn());
		return past.stream().filter(before -> counts(before, now) && !before.who().equals(now.who()) && own + 1 + turns(before.who(), now, past, now.turn()) >= blows).toList();
	}

	@Override
	public boolean awaits(Deed deed, Object ally, List<Deed> past) {
		if (deed.way() != Deed.Way.HIT || deed.whom() == null || deed.who().equals(ally)) return false;
		return turns(deed.who(), deed, past, Long.MIN_VALUE) + turns(ally, deed, past, Long.MIN_VALUE) >= blows - 1;
	}

	private boolean counts(Deed before, Deed now) {
		return before.way() == Deed.Way.HIT && Objects.equals(before.whom(), now.whom()) && now.when() - before.when() <= window && now.when() >= before.when();
	}

	/** Gestures of that player that touched the same one, not counting {@code but}. */
	private long turns(Object who, Deed now, List<Deed> past, long but) {
		return past.stream().filter(before -> before.who().equals(who) && before.turn() != but && counts(before, now)).mapToLong(Deed::turn).distinct().count();
	}
}
