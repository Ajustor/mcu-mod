package com.mcumod.core.combo;

import java.util.List;

/**
 * What two players may do together. {@link Relay} and {@link Volley} are the two kinds there are; who goes with whom, and how often, is for
 * {@link TeamComboTracker} to say.
 */
public interface TeamCombo {

	String id();

	/** Of several that fit, the one that asks for the most wins. */
	int precision();

	/** Ticks what was prepared stays ready. */
	int window();

	/** What was done before, by somebody else, that {@code now} completes: the latest first. @param past the latest first */
	List<Deed> prepared(Deed now, List<Deed> past);

	/** Whether {@code ally} could complete it, now that {@code deed} is done. @param past the latest first, that one included */
	boolean awaits(Deed deed, Object ally, List<Deed> past);
}
