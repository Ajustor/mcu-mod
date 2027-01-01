package com.mcumod.core.portal;

import com.mcumod.McuMod;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.network.PortalWorldClosePayload;
import com.mcumod.core.network.PortalWorldLeftPayload;
import com.mcumod.core.network.PortalWorldOpenPayload;
import com.mcumod.core.network.PortalWorldPayload;
import com.mcumod.core.network.WorldPackets;
import com.mcumod.phases.phase2.entity.SlingPortal;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.BundlePacket;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundForgetLevelChunkPacket;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/**
 * Other dimensions seen through portals. The game only ever sends a player the level they are in; this follows chunks
 * and entities around the far ends for them, and sends the game's own packets wrapped with the dimension's name.
 */
public final class PortalWorlds {

	private static final int REFRESH = 10;
	private static final int ENTITY_SCAN = 4;
	private static final int CHUNKS_PER_TICK = 6;
	/** Ticks after which a world that was left is let go of, should their game never say that it has: it does not keep it longer itself. */
	private static final int LINGERS = 60;
	/** Bytes in one payload: the game refuses more than a mebibyte. */
	private static final int BATCH = 1 << 18;

	private static final Map<UUID, Map<ServerLevel, Sight>> SIGHTS = new HashMap<>();
	/** The world a player has just gone to, for those who already saw it: it takes the game a while to tell them itself who is there. */
	private static final Map<UUID, Sight> ARRIVED = new HashMap<>();
	/** The kinds of packets that could not be passed on, each told of once. */
	private static final Set<String> UNSENT = new HashSet<>();

	/** What else but portals shows other dimensions to players. */
	private static final List<BiConsumer<ServerPlayer, Map<ServerLevel, List<Vec3>>>> OTHERS = new ArrayList<>();

	private PortalWorlds() {
	}

	public static void alsoShow(BiConsumer<ServerPlayer, Map<ServerLevel, List<Vec3>>> places) {
		OTHERS.add(places);
	}

	/** True once that player has all of the land around the places shown to them there. */
	public static boolean isReady(ServerPlayer player, ServerLevel level) {
		Sight sight = SIGHTS.getOrDefault(player.getUUID(), Map.of()).get(level);
		return sight != null && !sight.wanted.isEmpty() && sight.sent.size() == sight.wanted.size();
	}

	/** Test scenes: as if a piece of that land had yet to be sent, each time this is called. */
	public static void missesOne(ServerPlayer player) {
		for (Sight sight : SIGHTS.getOrDefault(player.getUUID(), Map.of()).values()) if (!sight.sent.isEmpty()) sight.sent.remove(sight.sent.iterator().nextLong());
	}

	/**
	 * Right before a player's game is told to go to another world. If it was seen from this one, that game keeps both, with everyone in them, and
	 * whatever disappears before it is told about them anew would stay there for good: they are followed all along. The game itself tells about
	 * those around the player once it has sent the land again, a view of the world left behind starts over in the same way.
	 */
	public static void crosses(ServerPlayer player, ResourceKey<Level> to) {
		ServerLevel from = player.level();
		if (from.dimension().equals(to)) return;
		Sight before = ARRIVED.remove(player.getUUID());
		Map<ServerLevel, Sight> mine = SIGHTS.get(player.getUUID());
		Sight seen = mine == null ? null : mine.remove(from.getServer().getLevel(to));
		if (seen != null) {
			Sight left = new Sight(player, from);
			left.leftAt = from.getServer().getTickCount();
			left.justLeft = left.inUse = true;
			for (ChunkMap.TrackedEntity tracked : from.getChunkSource().chunkMap.entityMap.values()) {
				if (tracked.seenBy.contains(player.connection)) left.keep((Tracker) tracked, tracked.entity.getId());
			}
			if (before != null) before.entities.forEach(left::keep);
			mine.put(from, left);
			seen.arrive();
			ARRIVED.put(player.getUUID(), seen);
		}
		if (before != null) before.forget();
	}

	/** Somebody has just come into that world: whoever looks into it is told at the end of this very tick. They may have gone through the ring in front of them. */
	public static void comes(Entity one) {
		for (Map<ServerLevel, Sight> all : SIGHTS.values()) {
			if (one.level() instanceof ServerLevel level && all.get(level) instanceof Sight sight) sight.somebodyNew = true;
		}
	}

	/** Implemented by the entity tracker: what it sends to nearby players also goes to these. */
	public interface Tracker {

		void mcu$watch(Sight sight);

		void mcu$unwatch(Sight sight);
	}

	/** One player looking into one dimension. */
	public static final class Sight {

		private ServerPlayer player;
		private final ServerLevel level;
		private List<Vec3> exits = List.of();
		private final LongOpenHashSet wanted = new LongOpenHashSet();
		private final LongOpenHashSet sent = new LongOpenHashSet();
		private final Map<Tracker, Integer> entities = new HashMap<>();
		/** Those the player's game still has of the world it has just left, until they are sent again as part of this view. */
		private final Map<Tracker, Integer> kept = new HashMap<>();
		/** Whether the player's game was told about this view, and whether they are in that very world by now. */
		private boolean opened, arrived;
		/** Somebody has come into that world since it was last looked at who is there. */
		private boolean somebodyNew;
		/** For a world the player has left: when, whether it was only just now, whether their game still goes on in it, and who has disappeared meanwhile. */
		private int leftAt;
		private boolean justLeft, inUse;
		private final List<Integer> gone = new ArrayList<>();
		private final List<byte[]> outbox = new ArrayList<>();
		private int size;

		private Sight(ServerPlayer player, ServerLevel level) {
			this.player = player;
			this.level = level;
		}

		public ServerPlayer player() {
			return player;
		}

		public void send(Packet<?> packet) {
			if (arrived) {
				player.connection.send(packet);
				return;
			}
			if (packet instanceof BundlePacket<?> bundle) {
				bundle.subPackets().forEach(this::send);
				return;
			}
			@SuppressWarnings("unchecked")
			Packet<? super ClientGamePacketListener> game = (Packet<? super ClientGamePacketListener>) packet;
			byte[] bytes;
			try {
				bytes = WorldPackets.encode(game, level.registryAccess(), player.connection);
			} catch (RuntimeException e) {
				// Whatever another mod did to it: they miss a detail in a view. This is called from the middle of the tick of a world, and would take the server down.
				if (UNSENT.add(packet.type().id().toString())) McuMod.LOGGER.error("Could not show a {} of {} through a portal", packet.type().id(), level.dimension().identifier(), e);
				return;
			}
			if (size + bytes.length > BATCH) flush();
			outbox.add(bytes);
			size += bytes.length;
		}

		private void flush() {
			if (outbox.isEmpty()) return;
			ServerPlayNetworking.send(player, new PortalWorldPayload(level.dimension().identifier(), List.copyOf(outbox)));
			outbox.clear();
			size = 0;
		}

		private void open() {
			opened = true;
			ServerPlayNetworking.send(player, new PortalWorldOpenPayload(player.createCommonSpawnInfo(level), BlockPos.containing(exits.getFirst())));
			if (level.isRaining()) {
				send(new ClientboundGameEventPacket(ClientboundGameEventPacket.START_RAINING, 0));
				send(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, level.getRainLevel(1)));
				send(new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, level.getThunderLevel(1)));
			}
		}

		private void tellGone() {
			gone.forEach(id -> send(new ClientboundRemoveEntitiesPacket(id)));
			gone.clear();
		}

		/**
		 * The ship they were in goes on in the world they have left, in their game, until they are seated in the other one. That world is neither closed
		 * before that, nor told of what has disappeared, for that ship has.
		 */
		private void letGo() {
			inUse = false;
			tellGone();
		}

		/** The player's game forgets the whole dimension at once: no need to take things back one by one. */
		private void close() {
			forget();
			outbox.clear();
			ServerPlayNetworking.send(player, new PortalWorldClosePayload(level.dimension().identifier()));
		}

		private void forget() {
			entities.keySet().forEach(tracker -> tracker.mcu$unwatch(this));
			kept.keySet().forEach(tracker -> tracker.mcu$unwatch(this));
			entities.clear();
			kept.clear();
		}

		private void keep(Tracker tracker, int id) {
			if (kept.put(tracker, id) == null) tracker.mcu$watch(this);
		}

		/** From here on what is sent is no longer wrapped, and arrives after what still was. */
		private void arrive() {
			tellGone();
			flush();
			entities.putAll(kept);
			kept.clear();
			arrived = true;
		}

		/** The game now tells that player about this one itself: from both sides, each move would count twice. */
		public boolean handsOver(Tracker tracker, ServerPlayer to) {
			if (!arrived || !player.getUUID().equals(to.getUUID())) return false;
			entities.remove(tracker);
			return true;
		}

		private void lookAt(List<Vec3> places) {
			if (places.equals(exits)) return;
			exits = places;
			wanted.clear();
			int reach = PortalSight.RADIUS + 1;
			for (Vec3 exit : exits) {
				int cx = (int) Math.floor(exit.x) >> 4, cz = (int) Math.floor(exit.z) >> 4;
				for (int x = cx - reach; x <= cx + reach; x++) {
					for (int z = cz - reach; z <= cz + reach; z++) {
						if (ChunkTrackingView.isWithinDistance(cx, cz, PortalSight.RADIUS, x, z, true)) wanted.add(ChunkPos.pack(x, z));
					}
				}
			}
			for (long pos : sent.toLongArray()) {
				if (wanted.contains(pos)) continue;
				sent.remove(pos);
				send(new ClientboundForgetLevelChunkPacket(ChunkPos.unpack(pos)));
			}
		}

		private double distance(double x, double z) {
			double best = Double.MAX_VALUE;
			for (Vec3 exit : exits) best = Math.min(best, Math.hypot(exit.x - x, exit.z - z));
			return best;
		}

		private void sendChunks() {
			if (sent.size() == wanted.size()) return;
			LongArrayList missing = new LongArrayList();
			wanted.forEach(pos -> {
				if (!sent.contains(pos)) missing.add(pos);
			});
			missing.sort((a, b) -> Double.compare(distance(ChunkPos.getX(a) * 16 + 8, ChunkPos.getZ(a) * 16 + 8),
					distance(ChunkPos.getX(b) * 16 + 8, ChunkPos.getZ(b) * 16 + 8)));
			int left = CHUNKS_PER_TICK;
			for (long pos : missing) {
				LevelChunk chunk = level.getChunkSource().chunkMap.getChunkToSend(pos);
				if (chunk == null) continue;
				send(new ClientboundLevelChunkWithLightPacket(chunk, level.getLightEngine(), null, null));
				sent.add(pos);
				if (--left == 0) return;
			}
		}

		private void followEntities() {
			somebodyNew = false;
			Set<Tracker> seen = new HashSet<>();
			for (ChunkMap.TrackedEntity tracked : level.getChunkSource().chunkMap.entityMap.values()) {
				Entity entity = tracked.entity;
				Tracker tracker = (Tracker) tracked;
				if (entity.isRemoved() || !sent.contains(entity.chunkPosition().pack())) continue;
				if (distance(entity.getX(), entity.getZ()) > Math.min(tracked.getEffectiveRange(), PortalSight.RADIUS * 16)) continue;
				if (!entity.broadcastToPlayer(player)) continue;
				// Attachments do not travel to another dimension: the player's game could not tell who to hide.
				if (entity.getAttachedOrElse(McuAttachments.STEALTH, false)) continue;
				seen.add(tracker);
				if (entities.containsKey(tracker)) continue;
				entities.put(tracker, entity.getId());
				tracked.serverEntity.sendPairingData(player, this::send);
				if (kept.remove(tracker) == null) tracker.mcu$watch(this);
			}
			entities.entrySet().removeIf(entry -> {
				if (seen.contains(entry.getKey())) return false;
				entry.getKey().mcu$unwatch(this);
				send(new ClientboundRemoveEntitiesPacket(entry.getValue()));
				return true;
			});
			kept.entrySet().removeIf(entry -> {
				long at = ((ChunkMap.TrackedEntity) entry.getKey()).entity.chunkPosition().pack();
				if (wanted.contains(at) && !sent.contains(at)) return false; // the land they are on is still to come
				entry.getKey().mcu$unwatch(this);
				send(new ClientboundRemoveEntitiesPacket(entry.getValue()));
				return true;
			});
		}

		/** The entity itself is gone; its tracker forgets everyone. */
		public void removed(Tracker tracker) {
			Integer id = entities.remove(tracker);
			if (id == null) id = kept.remove(tracker);
			if (id == null) return;
			if (inUse && !arrived) gone.add(id);
			else send(new ClientboundRemoveEntitiesPacket(id));
		}
	}

	/** Players of a chunk that count as someone even when nobody is there, because of those who look from elsewhere. */
	public static final class Audience extends ArrayList<ServerPlayer> {

		private final List<Sight> sights;

		private Audience(List<ServerPlayer> players, List<Sight> sights) {
			super(players);
			this.sights = sights;
		}

		@Override
		public boolean isEmpty() {
			return false;
		}

		public void sendAway(Packet<?> packet) {
			sights.forEach(sight -> sight.send(packet));
		}
	}

	public static List<ServerPlayer> withWatchers(List<ServerPlayer> players, LevelChunk chunk) {
		if (SIGHTS.isEmpty()) return players;
		List<Sight> sights = new ArrayList<>();
		for (Map<ServerLevel, Sight> all : SIGHTS.values()) {
			for (Sight sight : all.values()) {
				if (sight.level == chunk.getLevel() && sight.sent.contains(chunk.getPos().pack())) sights.add(sight);
			}
		}
		return sights.isEmpty() ? players : new Audience(players, sights);
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(PortalWorlds::tick);
		ServerPlayNetworking.registerGlobalReceiver(PortalWorldLeftPayload.TYPE, (payload, context) -> {
			for (Sight sight : SIGHTS.getOrDefault(context.player().getUUID(), Map.of()).values()) {
				if (sight.inUse && sight.level.dimension().identifier().equals(payload.dimension())) sight.letGo();
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			SIGHTS.clear();
			ARRIVED.clear();
		});
	}

	private static void tick(MinecraftServer server) {
		List<ServerPlayer> players = server.getPlayerList().getPlayers();
		SIGHTS.entrySet().removeIf(entry -> {
			if (players.stream().anyMatch(p -> p.getUUID().equals(entry.getKey()))) return false;
			entry.getValue().values().forEach(Sight::forget);
			return true;
		});
		ARRIVED.entrySet().removeIf(entry -> {
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			Sight sight = entry.getValue();
			if (player != null && player.level() == sight.level && !sight.entities.isEmpty()) {
				sight.player = player;
				return false;
			}
			sight.forget();
			return true;
		});
		for (ServerPlayer player : players) {
			Map<ServerLevel, Sight> mine = SIGHTS.get(player.getUUID());
			int now = server.getTickCount();
			if (now % REFRESH == 0 || mine != null && mine.values().stream().anyMatch(sight -> sight.justLeft)) refresh(player);
			mine = SIGHTS.get(player.getUUID());
			if (mine == null) continue;
			for (Sight sight : mine.values()) {
				try {
					if (sight.inUse && now - sight.leftAt >= LINGERS) sight.letGo();
					if (sight.opened) {
						sight.sendChunks();
						if (now % ENTITY_SCAN == 0 || sight.somebodyNew) sight.followEntities();
					}
					sight.flush();
				} catch (RuntimeException e) {
					// Encoding someone else's packet went wrong: they see a hole in a view, not a server crash.
					McuMod.LOGGER.error("Could not show {} through a portal", sight.level.dimension().identifier(), e);
				}
			}
		}
	}

	private static void refresh(ServerPlayer player) {
		Map<ServerLevel, List<Vec3>> places = SlingPortal.exitsElsewhere(player, PortalSight.WATCH);
		OTHERS.forEach(other -> other.accept(player, places));
		Map<ServerLevel, Sight> mine = SIGHTS.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
		mine.values().removeIf(sight -> {
			sight.player = player;
			sight.justLeft = false;
			if (places.containsKey(sight.level) || sight.inUse) return false;
			sight.close();
			return true;
		});
		places.forEach((level, exits) -> {
			Sight sight = mine.get(level);
			if (sight == null) {
				sight = new Sight(player, level);
				sight.lookAt(exits);
				sight.open();
				mine.put(level, sight);
			} else {
				sight.lookAt(exits);
				if (!sight.opened) sight.open();
			}
		});
		if (mine.isEmpty()) SIGHTS.remove(player.getUUID());
	}

	/** For test scenes: chunks and entities currently shown to this player from other dimensions. */
	public static int[] shown(ServerPlayer player) {
		int[] n = new int[2];
		for (Sight sight : SIGHTS.getOrDefault(player.getUUID(), Map.of()).values()) {
			n[0] += sight.sent.size();
			n[1] += sight.entities.size() + sight.kept.size();
		}
		return n;
	}
}
