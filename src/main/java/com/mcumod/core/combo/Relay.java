package com.mcumod.core.combo;

import java.util.List;
import java.util.Set;

/**
 * One prepares, another triggers.
 *
 * @param reach blocks between the two, for {@link Link#NEAR}
 */
public record Relay(String id, Step first, Step second, Link link, double reach, int window) implements TeamCombo {

	/** What holds the two together, and how much it asks for. */
	public enum Link {
		/** The second not far from the first. */
		NEAR(1),
		/** Both on the same one. */
		SAME_TARGET(2),
		/** The first was done to whoever does the second. */
		TO_SECOND(2),
		/** The second is done to whoever did the first. */
		TO_FIRST(3);

		private final int asks;

		Link(int asks) {
			this.asks = asks;
		}
	}

	/** One of these, done that way. */
	public record Step(Deed.Way way, Set<String> what) {

		public static Step of(Deed.Way way, String... what) {
			return new Step(way, Set.of(what));
		}

		boolean fits(Deed deed) {
			return deed.way() == way && what.contains(deed.what());
		}
	}

	/** Within three seconds. */
	public static final int WINDOW = 60;

	public Relay(String id, Step first, Step second, Link link) {
		this(id, first, second, link, 0, WINDOW);
	}

	@Override
	public int precision() {
		return link.asks;
	}

	@Override
	public List<Deed> prepared(Deed now, List<Deed> past) {
		if (!second.fits(now)) return List.of();
		return past.stream().filter(before -> first.fits(before) && !before.who().equals(now.who()) && now.when() - before.when() <= window && now.when() >= before.when() && holds(before, now)).toList();
	}

	private boolean holds(Deed before, Deed now) {
		return switch (link) {
			case NEAR -> before.isNear(now, reach);
			case SAME_TARGET -> before.whom() != null && before.whom().equals(now.whom());
			case TO_SECOND -> now.who().equals(before.whom());
			case TO_FIRST -> before.who().equals(now.whom());
		};
	}

	@Override
	public boolean awaits(Deed deed, Object ally, List<Deed> past) {
		return first.fits(deed) && !deed.who().equals(ally) && (link != Link.TO_SECOND || ally.equals(deed.whom())) && (link != Link.SAME_TARGET || deed.whom() != null);
	}
}
