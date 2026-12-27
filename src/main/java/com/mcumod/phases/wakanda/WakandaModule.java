package com.mcumod.phases.wakanda;

import com.mcumod.phases.wakanda.block.WakandaBlocks;
import com.mcumod.phases.wakanda.entity.WakandaEntities;
import com.mcumod.phases.wakanda.item.WakandaItems;
import com.mcumod.phases.wakanda.world.WakandaStructure;

/** Wakanda: the hidden city, its dome, its people, and what one gains there. */
public final class WakandaModule {

	private WakandaModule() {
	}

	public static void register() {
		WakandaBlocks.bootstrap();
		WakandaItems.bootstrap();
		WakandaEntities.bootstrap();
		WakandaStructure.bootstrap();
		WakandaCities.register();
		Grudges.register();
		Ritual.register();
	}
}
