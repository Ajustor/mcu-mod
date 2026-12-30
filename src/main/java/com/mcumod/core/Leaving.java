package com.mcumod.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Somebody leaves the game, in whatever way. Told once for each of them, by the thread of the server, while they are still in
 * their world and before they are saved. The end of their connection is none of these: the thread of the network says that one,
 * in the middle of whatever the server does.
 */
public final class Leaving {

	private static final List<Consumer<ServerPlayer>> LISTENERS = new ArrayList<>();
	/** The one that stops: everybody in it was told. */
	private static MinecraftServer closing;

	private Leaving() {
	}

	public static void register() {
		ServerPlayerEvents.LEAVE.register(player -> {
			if (player.level().getServer() != closing) tell(player);
		});
		// Then they are saved first, and only thrown out afterwards; those whose connection is slow to end never even leave.
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			List.copyOf(server.getPlayerList().getPlayers()).forEach(Leaving::tell);
			closing = server;
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> closing = null);
	}

	/** In the order they are asked for. */
	public static void listen(Consumer<ServerPlayer> listener) {
		LISTENERS.add(listener);
	}

	private static void tell(ServerPlayer player) {
		LISTENERS.forEach(listener -> listener.accept(player));
	}
}
