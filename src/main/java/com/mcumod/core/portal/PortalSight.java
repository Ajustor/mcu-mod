package com.mcumod.core.portal;

import com.mcumod.phases.phase2.entity.SlingPortal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * What a player sees besides their surroundings: the places their nearby portals lead to, in the same dimension.
 * The server sends them the chunks and entities there as well (ChunkMapMixin, TrackedEntityMixin).
 */
public final class PortalSight {

	/** Chunks sent around the far end of a portal. */
	public static final int RADIUS = 6;
	/** A bit more than the distance at which clients draw them. */
	private static final double WATCH = 56;
	private static final int PERIOD = 10;

	private static final Map<UUID, List<Vec3>> SEEN = new HashMap<>();

	private PortalSight() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(PortalSight::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> SEEN.clear());
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % PERIOD != 0) return;
		List<ServerPlayer> players = server.getPlayerList().getPlayers();
		SEEN.keySet().removeIf(id -> players.stream().noneMatch(p -> p.getUUID().equals(id)));
		for (ServerPlayer player : players) {
			boolean before = SEEN.containsKey(player.getUUID());
			refresh(player);
			// Entities are only offered to players who move: someone may stand still in front of a portal.
			if (before || SEEN.containsKey(player.getUUID())) player.level().getChunkSource().move(player);
		}
	}

	public static void refresh(ServerPlayer player) {
		List<Vec3> exits = SlingPortal.exitsNear(player, WATCH);
		if (exits.isEmpty()) SEEN.remove(player.getUUID());
		else SEEN.put(player.getUUID(), exits);
	}

	public static List<ChunkPos> places(ServerPlayer player) {
		return SEEN.getOrDefault(player.getUUID(), List.of()).stream().map(at -> new ChunkPos((int) Math.floor(at.x) >> 4, (int) Math.floor(at.z) >> 4)).distinct().toList();
	}

	/** Where the player sees this entity from: where they stand, or the far end of a portal if that is closer. */
	public static Vec3 viewpoint(ServerPlayer player, Entity entity) {
		Vec3 best = player.position();
		for (Vec3 exit : SEEN.getOrDefault(player.getUUID(), List.of())) {
			if (exit.distanceToSqr(entity.position()) < best.distanceToSqr(entity.position())) best = exit;
		}
		return best;
	}

	/** The ordinary area around the player, plus these places. */
	public record View(ChunkPos center, ChunkTrackingView around, List<ChunkPos> places) implements ChunkTrackingView {

		@Override
		public boolean contains(int x, int z, boolean withBorder) {
			if (around.contains(x, z, withBorder)) return true;
			for (ChunkPos place : places) {
				if (ChunkTrackingView.isWithinDistance(place.x(), place.z(), RADIUS, x, z, withBorder)) return true;
			}
			return false;
		}

		@Override
		public void forEach(Consumer<ChunkPos> action) {
			around.forEach(action);
			for (int i = 0; i < places.size(); i++) {
				ChunkPos place = places.get(i);
				for (int x = place.x() - RADIUS - 1; x <= place.x() + RADIUS + 1; x++) {
					for (int z = place.z() - RADIUS - 1; z <= place.z() + RADIUS + 1; z++) {
						if (!ChunkTrackingView.isWithinDistance(place.x(), place.z(), RADIUS, x, z, true)) continue;
						if (around.contains(x, z, true) || inEarlierPlace(i, x, z)) continue;
						action.accept(new ChunkPos(x, z));
					}
				}
			}
		}

		private boolean inEarlierPlace(int index, int x, int z) {
			for (int i = 0; i < index; i++) {
				if (ChunkTrackingView.isWithinDistance(places.get(i).x(), places.get(i).z(), RADIUS, x, z, true)) return true;
			}
			return false;
		}
	}
}
