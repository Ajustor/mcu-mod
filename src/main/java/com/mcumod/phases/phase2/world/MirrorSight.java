package com.mcumod.phases.phase2.world;

import com.mcumod.core.network.GhostsPayload;
import com.mcumod.phases.multiverse.Universes;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * From the Mirror Dimension one sees the players of the real world, who see nothing. Both worlds share their
 * coordinates: the game simply counts those who watch among the players near the one they see.
 */
public final class MirrorSight {

	private static final int PERIOD = 5;
	private static final Map<UUID, Set<ChunkMap.TrackedEntity>> SEEN = new HashMap<>();

	private MirrorSight() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(MirrorSight::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> SEEN.clear());
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % PERIOD != 0) return;
		for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
			if (MirrorDimension.isMirror(player.level())) look(player, Universes.get(player.level(), net.minecraft.world.level.Level.OVERWORLD));
		}
	}

	private static void look(ServerPlayer viewer, ServerLevel real) {
		Set<ChunkMap.TrackedEntity> before = SEEN.getOrDefault(viewer.getUUID(), Set.of());
		Set<ChunkMap.TrackedEntity> now = new HashSet<>();
		for (ServerPlayer other : real.players()) {
			ChunkMap.TrackedEntity tracked = real.getChunkSource().chunkMap.entityMap.get(other.getId());
			if (tracked == null || !other.broadcastToPlayer(viewer)) continue;
			double range = Math.min(tracked.getEffectiveRange(), viewer.level().getServer().getPlayerList().getViewDistance() * 16);
			if (Math.hypot(other.getX() - viewer.getX(), other.getZ() - viewer.getZ()) <= range) now.add(tracked);
		}
		if (now.equals(before)) return;
		// First of all, so that nobody is ever drawn as if they were really there.
		ServerPlayNetworking.send(viewer, new GhostsPayload(now.stream().map(tracked -> tracked.entity.getId()).toList()));
		for (ChunkMap.TrackedEntity tracked : before) if (!now.contains(tracked)) tracked.removePlayer(viewer);
		for (ChunkMap.TrackedEntity tracked : now) if (tracked.seenBy.add(viewer.connection)) tracked.serverEntity.addPairing(viewer);
		if (now.isEmpty()) SEEN.remove(viewer.getUUID());
		else SEEN.put(viewer.getUUID(), now);
	}

	/** Before a player leaves a world, whatever the way: the real one would believe it had already shown these people. */
	public static void forget(ServerPlayer viewer) {
		Set<ChunkMap.TrackedEntity> seen = SEEN.remove(viewer.getUUID());
		if (seen == null) return;
		for (ChunkMap.TrackedEntity tracked : seen) tracked.removePlayer(viewer);
		if (!viewer.hasDisconnected()) ServerPlayNetworking.send(viewer, new GhostsPayload(List.of()));
	}
}
