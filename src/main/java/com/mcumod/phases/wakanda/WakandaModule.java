package com.mcumod.phases.wakanda;

import com.mcumod.phases.wakanda.block.WakandaBlocks;
import com.mcumod.phases.wakanda.dome.BaseDomes;
import com.mcumod.phases.wakanda.entity.WakandaEntities;
import com.mcumod.phases.wakanda.item.WakandaItems;
import com.mcumod.phases.wakanda.world.WakandaStructure;

/** Wakanda: the hidden city, its dome, its people, and what one gains there: a dome of one's own among others. */
public final class WakandaModule {

	private WakandaModule() {
	}

	public static void register() {
		WakandaBlocks.bootstrap();
		com.mcumod.phases.wakanda.block.BenchMenu.bootstrap();
		WakandaItems.bootstrap();
		WakandaEntities.bootstrap();
		WakandaStructure.bootstrap();
		WakandaCities.register();
		Grudges.register();
		Ritual.register();
		BaseDomes.register();
	}
}
