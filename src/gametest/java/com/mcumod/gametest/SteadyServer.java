package com.mcumod.gametest;

import java.lang.reflect.Field;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;

/**
 * The attacks send fewer enemies when the server has trouble keeping up. In a scene that would depend on the computer, and on how long the
 * server waits for the players of {@link DuoPace}: here its ticks are said to take no time.
 */
final class SteadyServer {

	private SteadyServer() {
	}

	static void register() {
		try {
			Field took = MinecraftServer.class.getDeclaredField("smoothedTickTimeMillis");
			took.setAccessible(true);
			ServerTickEvents.START_SERVER_TICK.register(server -> {
				try {
					took.setFloat(server, 0f);
				} catch (IllegalAccessException e) {
					throw new IllegalStateException(e);
				}
			});
		} catch (NoSuchFieldException e) {
			throw new IllegalStateException(e);
		}
	}
}
