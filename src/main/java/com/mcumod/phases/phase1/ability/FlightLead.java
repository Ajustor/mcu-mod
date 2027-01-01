package com.mcumod.phases.phase1.ability;

import com.mcumod.McuMod;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * The game loads the land in circles around a player. Whoever flies as fast as a suit can outruns that: what is beside and behind them is
 * loaded as soon as what they are about to reach. Here what lies on their way is asked for first.
 */
public final class FlightLead {

	private static final int PERIOD = 5;
	/** Land only, nothing lives there for it; and given up as soon as they turn. */
	private static final TicketType TICKET = Registry.register(BuiltInRegistries.TICKET_TYPE, McuMod.id("flight_lead"), new TicketType(30, TicketType.FLAG_LOADING | TicketType.FLAG_CAN_EXPIRE_IF_UNLOADED));
	private static final Map<ServerPlayer, Vec3> BEFORE = new WeakHashMap<>();

	private FlightLead() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % PERIOD != 0) return;
			for (ServerPlayer player : server.getPlayerList().getPlayers()) lead(player, Math.min(server.getPlayerList().getViewDistance(), player.requestedViewDistance()));
		});
	}

	private static void lead(ServerPlayer player, int sight) {
		Vec3 now = player.position(), before = BEFORE.put(player, now);
		// A leap across the world is no flight.
		if (before == null || !player.getAbilities().flying || before.distanceToSqr(now) > 60 * 60) return;
		ChunkPos here = player.chunkPosition();
		for (int[] at : FlightLeadRules.ahead((now.x - before.x) / PERIOD, (now.z - before.z) / PERIOD, sight)) {
			player.level().getChunkSource().addTicketWithRadius(TICKET, new ChunkPos(here.x() + at[0], here.z() + at[1]), FlightLeadRules.WIDE);
		}
	}
}
