package com.mcumod.core.phase;

import com.mcumod.McuMod;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Registers phase modules in chronological order. Registration of every shipped phase is unconditional (registry
 * contents must be identical on client and server); gating of what players can USE is done at runtime
 * (e.g. MYSTIC_MANA disabled until Phase 2 unlocks it).
 */
public final class ModPhases {

	private static final List<PhaseModule> MODULES = new ArrayList<>();

	private ModPhases() {
	}

	public static void bootstrap(List<PhaseModule> modules) {
		MODULES.addAll(modules);
		MODULES.sort(Comparator.comparingInt(m -> m.phase().number()));
		for (PhaseModule module : MODULES) {
			McuMod.LOGGER.info("Registering MCU {}", module.phase().key());
			module.register();
		}
	}

	public static List<PhaseModule> modules() {
		return List.copyOf(MODULES);
	}
}
