package com.mcumod.core;

import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.CastPipeline;
import com.mcumod.core.abilities.ComboTracker;
import com.mcumod.core.abilities.InputRouter;

/** Process-wide core services shared by every phase. */
public final class McuCore {

	public static final AbilityRegistry ABILITIES = new AbilityRegistry();
	public static final InputRouter INPUT_ROUTER = new InputRouter(ABILITIES);
	public static final CastPipeline PIPELINE = new CastPipeline(ABILITIES, INPUT_ROUTER);

	public static final ComboTracker COMBOS = new ComboTracker();

	private McuCore() {
	}
}
