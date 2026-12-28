package com.mcumod.phases.stark;

import com.mcumod.phases.stark.power.CableNetworks;

/** The machines of Tony Stark and the current they run on, in FE like those of other mods. */
public final class StarkModule {

	private StarkModule() {
	}

	public static void register() {
		StarkBlocks.bootstrap();
		CableNetworks.register();
		ArcGeneratorBlockEntity.register();
	}
}
