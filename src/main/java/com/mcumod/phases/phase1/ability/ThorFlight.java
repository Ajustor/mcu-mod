package com.mcumod.phases.phase1.ability;

import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.progression.SyntheticBody;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The weapon flies and Thor holds on: Mjolnir or Stormbreaker in either hand, started like the flight of a suit
 * ({@link HoverFlight}). It costs a little more than what comes back, so about twenty-five seconds on a full gauge.
 */
public final class ThorFlight {

	/** Stamina a tick in the air; half a point comes back meanwhile. */
	public static final float PER_TICK = 0.7f;
	/** Stamina it takes to leave the ground. */
	public static final float TO_START = 10f;

	/** Vision flies on his own, whatever he holds, and never gets tired of it. */
	static final HoverFlight.Source SOURCE = new HoverFlight.Source(
			player -> ThorAbilities.wields(player) && !SyntheticBody.is(player) && new PlayerCaster(player).isUnlocked(ThorAbilities.FLIGHT),
			ResourceType.STAMINA, PER_TICK, TO_START, true);

	private ThorFlight() {
	}

	static void register() {
		HoverFlight.addSource(SOURCE);
		ServerTickEvents.END_SERVER_TICK.register(ThorFlight::tick);
	}

	/** A hand is emptied, and feet are back on the ground, in one tick: neither waits for the next turn of the flight. */
	private static void tick(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!HoverFlight.isPulled(player)) continue;
			boolean wields = ThorAbilities.wields(player);
			if (!wields || player.getAbilities().flying != HoverFlight.isUp(player)) HoverFlight.update(player, 0);
		}
	}
}
