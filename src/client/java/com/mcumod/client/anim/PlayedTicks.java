package com.mcumod.client.anim;

import com.mcumod.client.render.portal.ForeignWorlds;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

/**
 * The ticks this game has played, one after the other. The clock of the world leaps whenever the server sets it right, every second on a line that
 * wavers: whatever moves by itself on this side, once it was told to, would jump ahead or begin again.
 */
public final class PlayedTicks {

	private static long now;

	private PlayedTicks() {
	}

	/** Before all those that ask at the end of a tick. */
	public static void register() {
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (!ForeignWorlds.isActing() && level.tickRateManager().runsNormally()) now++;
		});
	}

	public static long now() {
		return now;
	}
}
