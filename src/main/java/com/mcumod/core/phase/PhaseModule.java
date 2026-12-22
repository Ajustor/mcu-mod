package com.mcumod.core.phase;

/**
 * One MCU phase's content. Each phase registers only its own items, blocks, abilities and providers; it may use
 * anything from {@code core} and from earlier phases, never the reverse.
 */
public interface PhaseModule {

	ModPhase phase();

	/** Common (both sides) registration: registries, attachments, abilities, events. */
	void register();
}
