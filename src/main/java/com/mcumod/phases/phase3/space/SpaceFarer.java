package com.mcumod.phases.phase3.space;

import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.portal.PortalWorlds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/**
 * To space and back without a ship, for whoever flies that high: the same way as {@link Benatar}, at the same height and with the land over there
 * made ready before. Whether they can breathe there is their own business, see {@link Vacuum}.
 */
public final class SpaceFarer {

	/** Ticks in a world before one may leave it again. */
	private static final int SETTLED = 20, SAID_AGAIN = 100;
	/** More than this in a tick is no flight: somebody or something put them there. */
	private static final double LEAP = 40;

	private static final class Way {
		private final ServerLevel level;
		private Vec3 last;
		private ServerLevel bound;
		private int since, said = -SAID_AGAIN;

		private Way(ServerPlayer player) {
			level = player.level();
			last = player.position();
		}
	}

	private static final Map<UUID, Way> WAYS = new HashMap<>();

	private SpaceFarer() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			WAYS.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
			for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) tick(player);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> WAYS.clear());
		PortalWorlds.alsoShow((player, places) -> {
			Way way = WAYS.get(player.getUUID());
			if (way != null && way.bound != null && way.level == player.level()) places.computeIfAbsent(way.bound, level -> new ArrayList<>()).add(arrival(player));
		});
	}

	/** Something keeps them from falling once there is weight again. Both sides know. */
	public static boolean canComeDown(Player player) {
		return player.getAbilities().mayfly || player.isFallFlying() || player.getItemBySlot(EquipmentSlot.CHEST).has(DataComponents.GLIDER);
	}

	private static void tick(ServerPlayer player) {
		if (!player.isAlive() || player.isPassenger() || player.isSpectator()) {
			WAYS.remove(player.getUUID());
			return;
		}
		Way way = WAYS.get(player.getUUID());
		if (way == null || way.level != player.level()) WAYS.put(player.getUUID(), way = new Way(player));
		Vec3 at = player.position(), moved = at.subtract(way.last);
		way.last = at;
		way.since++;
		way.bound = Space.bound(at, way.level, way.bound);
		if (way.bound == null) return;
		if (Space.isSpace(way.level) && Space.near(at).hasAir() && !canComeDown(player)) {
			way.bound = null;
			if (Space.from(Space.near(at), at).length() < Orbit.RADIUS + Orbit.HEIGHT + 14 && way.since - way.said >= SAID_AGAIN) {
				way.said = way.since;
				player.sendOverlayMessage(Component.translatable("message.mcu.no_way_down"));
			}
			return;
		}
		Space.keepReady(way.bound, arrival(player));
		if (way.since > SETTLED && moved.length() < LEAP && Space.crossesNow(at, way.level, moved) && PortalWorlds.isReady(player, way.bound)) cross(player, way.bound);
	}

	/** Above where they left the ground, or where their ship did; failing that, above where everyone starts. */
	private static Vec3 arrival(ServerPlayer player) {
		Vec3 home = player.getAttached(McuAttachments.LEFT_EARTH);
		return Space.arrival(player.position(), player.level(), home != null ? home : Vec3.atCenterOf(player.level().getServer().overworld().getRespawnData().pos()));
	}

	/** They are about to be gone from there. */
	static void leaves(ServerPlayer player, Vec3 from) {
		player.setAttached(McuAttachments.LEFT_EARTH, from);
	}

	private static void cross(ServerPlayer player, ServerLevel there) {
		Vec3 from = player.position(), to = arrival(player);
		if (Space.planet(player.level()) == Planet.EARTH) leaves(player, from);
		ServerPlayNetworking.send(player, new SpaceCrossingPayload(to.subtract(from)));
		player.teleport(new TeleportTransition(there, to, Vec3.ZERO, 0f, 0f, Relative.union(Relative.DELTA, Relative.ROTATION), TeleportTransition.DO_NOTHING));
		WAYS.remove(player.getUUID());
	}
}
