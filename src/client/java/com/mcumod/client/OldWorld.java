package com.mcumod.client;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

/**
 * What the game of the player keeps about a world goes with it, for one opens another without closing the game. Not when one is told that the
 * connection is over: that is mostly said by the thread of the network, and as it leaves a world the game drops what it was asked to run.
 */
public final class OldWorld {

	private static final List<Runnable> FORGET = new ArrayList<>();
	private static boolean inside;

	private OldWorld() {
	}

	static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (inside && mc.level == null) forget();
			inside = mc.level != null;
		});
		// A server may send to another without a tick in between. Nothing of the new one is there yet; changing dimension does not come here.
		ClientPlayConnectionEvents.JOIN.register((listener, sender, mc) -> forget());
	}

	private static void forget() {
		List.copyOf(FORGET).forEach(Runnable::run);
	}

	/** @param forgets lets go of all that some class keeps; run by the game's own thread each time a world is left */
	public static void forget(Runnable forgets) {
		FORGET.add(forgets);
	}
}
