package com.mcumod.core;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityProvider;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.CastPipeline;
import com.mcumod.core.abilities.ComboTracker;
import com.mcumod.core.abilities.InputRouter;

/** Process-wide core services shared by every phase. */
public final class McuCore {

	public static final AbilityRegistry ABILITIES = new AbilityRegistry();
	public static final InputRouter INPUT_ROUTER = new InputRouter();
	public static final CastPipeline PIPELINE = new CastPipeline(ABILITIES, INPUT_ROUTER);

	public static final ComboTracker COMBOS = new ComboTracker();

	static {
		// What the player put on a key wins, as long as it can work right now; otherwise the key follows the equipment.
		INPUT_ROUTER.register(Integer.MAX_VALUE, (caster, slot) -> caster.assigned(slot)
				.flatMap(ABILITIES::get)
				.filter(a -> a.checkPrerequisites(new AbilityContext(caster, slot, AbilitySource.INNATE, 1)))
				.map(a -> new AbilityProvider.Grant(a.id(), AbilitySource.INNATE, 1)));
	}

	private McuCore() {
	}
}
