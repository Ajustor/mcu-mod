package com.mcumod.phases.stark.jarvis.talk;

import com.mcumod.phases.stark.jarvis.JarvisBases;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.station.PodStationBlockEntity;
import net.minecraft.server.level.ServerLevel;

/** The pod of a station leaves, or is back: its base has the routine that was chosen for that done, whoever called the pod and from wherever. */
final class BaseDepartures {

	private BaseDepartures() {
	}

	static void register() {
		PodStationBlockEntity.MOVES.register(BaseDepartures::moves);
	}

	private static void moves(PodStationBlockEntity station, boolean leaves) {
		if (!(station.getLevel() instanceof ServerLevel level)) return;
		for (JarvisServerBlockEntity base : JarvisBases.servers(level)) {
			if (!base.works() || base.device(station.getBlockPos()) == null || !(base.departures().of(station.getBlockPos(), leaves) instanceof Routine routine)) continue;
			BaseVoice.tell(base, JarvisBases.audience(base), BaseOrders.byItself(base, routine));
		}
	}
}
