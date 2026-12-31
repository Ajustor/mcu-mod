package com.mcumod.phases.falcon;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;

/** The wings of the Falcon, their drone, and the path of whoever wears them, see {@link Falcon}. */
public final class FalconModule {

	/** What the server remembers of one of them between two ticks. */
	static final class Trace {
		final ServerPlayer player;
		boolean glided;
		/** Of the reserve, more finely than it is told; below zero before it is known. */
		float left = -1;
		/** Blocks flown since the last hundred of them; and where they were. */
		double flown;
		net.minecraft.world.phys.Vec3 at;

		Trace(ServerPlayer player) {
			this.player = player;
		}
	}

	private static final Map<UUID, Trace> TRACES = new HashMap<>();

	private FalconModule() {
	}

	static Trace trace(ServerPlayer player) {
		Trace trace = TRACES.get(player.getUUID());
		if (trace == null || trace.player != player) TRACES.put(player.getUUID(), trace = new Trace(player));
		return trace;
	}

	public static void register() {
		FalconItems.bootstrap();
		Falcon.register();
		FalconFlight.register();
		WingShield.register();
		RedwingPowers.register();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) FalconFlight.tick(player);
			WingRam.tick(server);
			WingCatch.tick(server);
			TRACES.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			TRACES.clear();
			WingRam.forget();
			WingCatch.forget();
			RedwingPowers.forget();
		});
	}
}
