package com.mcumod.phases.stark.jarvis.talk;

import com.mcumod.phases.stark.jarvis.Answer;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import net.minecraft.server.level.ServerPlayer;

/** Carries out, on the server, what a base is asked. */
public final class BaseOrders {

	private BaseOrders() {
	}

	static Answer run(ServerPlayer player, JarvisServerBlockEntity base, String name) {
		return Answer.GONE;
	}
}
