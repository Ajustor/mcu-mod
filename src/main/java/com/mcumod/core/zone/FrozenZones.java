package com.mcumod.core.zone;

import com.mcumod.core.abilities.hooks.ProjectionZone;
import com.mcumod.core.network.ZonesPayload;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Zones where time stands still (Eye of Agamotto): entities inside are simply not ticked, on both sides, so arrows
 * hang in the air. Players are never frozen. Nothing is saved: a restart sets time free.
 */
public final class FrozenZones {

	private static volatile List<ProjectionZone> server = List.of();
	private static volatile List<ProjectionZone> client = List.of();

	private FrozenZones() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (server.isEmpty()) return;
			long now = s.overworld().getGameTime();
			List<ProjectionZone> left = server.stream().filter(z -> !z.isExpired(now)).toList();
			if (left.size() != server.size()) set(s, left);
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, s) -> sender.sendPacket(new ZonesPayload(server)));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> server = List.of());
	}

	/** Expiry is counted in overworld game time. One zone per owner: a new one replaces the old. */
	public static void add(MinecraftServer s, ProjectionZone zone) {
		set(s, Stream.concat(server.stream().filter(z -> !z.owner().equals(zone.owner())), Stream.of(zone)).toList());
	}

	private static void set(MinecraftServer s, List<ProjectionZone> zones) {
		server = zones;
		ZonesPayload payload = new ZonesPayload(zones);
		s.getPlayerList().getPlayers().forEach(p -> ServerPlayNetworking.send(p, payload));
	}

	public static void receive(List<ProjectionZone> zones) {
		client = zones;
	}

	public static List<ProjectionZone> client() {
		return client;
	}

	public static boolean isFrozen(Entity entity) {
		List<ProjectionZone> zones = entity.level().isClientSide() ? client : server;
		if (zones.isEmpty() || entity instanceof Player) return false;
		String dimension = entity.level().dimension().identifier().toString();
		for (ProjectionZone zone : zones) if (zone.contains(dimension, entity.position())) return true;
		return false;
	}
}
