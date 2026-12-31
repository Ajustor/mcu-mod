package com.mcumod.client.render.portal;

import com.mcumod.McuMod;
import com.mcumod.client.OldWorld;
import com.mcumod.phases.phase3.space.Space;
import com.mcumod.client.mixin.LevelExtractorAccessor;
import com.mcumod.client.render.ShipCrossing;
import com.mcumod.core.network.PortalWorldClosePayload;
import com.mcumod.core.network.PortalWorldLeftPayload;
import com.mcumod.core.network.PortalWorldOpenPayload;
import com.mcumod.core.network.PortalWorldPayload;
import com.mcumod.core.network.WorldPackets;
import com.mcumod.core.portal.PortalSight;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.ChunkLoadingRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.core.SectionPos;
import net.minecraft.network.protocol.game.CommonPlayerSpawnInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/**
 * Dimensions the player sees through portals without being there: real client levels, fed by the server
 * (PortalWorlds) with ordinary game packets, that live on beside the one around the player.
 */
public final class ForeignWorlds {

	private static final Map<Identifier, World> WORLDS = new HashMap<>();
	private static boolean acting;
	/** Between two dimensions: what the player is leaving. */
	private static ClientLevel leftLevel;
	private static LocalPlayer leftPlayer;
	private static boolean justArrived;

	private ForeignWorlds() {
	}

	static final class World {

		final ClientLevel level;
		private final ClientLevel.ClientLevelData data;
		/** Chunks that came and went since the last frame. */
		private ChunkLoadingRenderState news = new ChunkLoadingRenderState();
		/** False for a world the player just left, until the server says it goes on being seen. */
		private boolean confirmed = true;
		/** The player just left it, and the server has not been told yet that nothing of theirs goes on in it. */
		private boolean inUse;
		private int unconfirmedTicks;

		private World(ClientLevel level, ClientLevel.ClientLevelData data) {
			this.level = level;
			this.data = data;
		}

		ChunkLoadingRenderState news() {
			return news;
		}

		private void frame() {
			level.update();
			ClientChunkCache chunks = level.getChunkSource();
			news = new ChunkLoadingRenderState();
			news.addedLoadedChunks = new LongOpenHashSet(chunks.addedLoadedChunks());
			news.removedLoadedChunks = new LongOpenHashSet(chunks.removedLoadedChunks());
			news.addedEmptySections = new LongOpenHashSet(chunks.addedEmptySections());
			news.removedEmptySections = new LongOpenHashSet(chunks.removedEmptySections());
			chunks.flipUpdateTrackingSets();
		}
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(PortalWorldOpenPayload.TYPE, (payload, context) -> open(context.client(), payload));
		ClientPlayNetworking.registerGlobalReceiver(PortalWorldPayload.TYPE, (payload, context) -> receive(context.client(), payload));
		ClientPlayNetworking.registerGlobalReceiver(PortalWorldClosePayload.TYPE, (payload, context) -> WORLDS.remove(payload.dimension()));
		OldWorld.forget(WORLDS::clear);
		ClientTickEvents.END_CLIENT_TICK.register(ForeignWorlds::tick);
	}

	/** True while something happens in one of these worlds: it must be neither heard nor seen around the player. */
	public static boolean isActing() {
		return acting;
	}

	public static boolean isForeign(Level level) {
		return WORLDS.values().stream().anyMatch(world -> world.level == level);
	}

	/** The level of that dimension, be it the one around the player or one seen from there, or null. */
	public static ClientLevel find(Identifier dimension) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level != null && minecraft.level.dimension().identifier().equals(dimension)) return minecraft.level;
		World world = WORLDS.get(dimension);
		return world == null ? null : world.level;
	}

	static World of(ClientLevel level) {
		World world = WORLDS.get(level.dimension().identifier());
		return world != null && world.level == level ? world : null;
	}

	/** Runs something as if the player's game were in that world: its code asks for "the" level everywhere. */
	static void in(World world, Runnable action) {
		Minecraft minecraft = Minecraft.getInstance();
		ClientPacketListener listener = minecraft.getConnection();
		if (listener == null) return;
		ClientLevel level = minecraft.level, listened = listener.level;
		ClientLevel.ClientLevelData data = listener.levelData;
		boolean before = acting;
		minecraft.level = world.level;
		listener.level = world.level;
		listener.levelData = world.data;
		acting = true;
		try {
			action.run();
		} finally {
			acting = before;
			minecraft.level = level;
			listener.level = listened;
			listener.levelData = data;
		}
	}

	/**
	 * The player goes to that dimension. If it was seen through a portal, returns its level, to become theirs; the one
	 * they leave takes its place on this side of the portal.
	 */
	public static ClientLevel arrive(Identifier dimension) {
		Minecraft minecraft = Minecraft.getInstance();
		World world = WORLDS.get(dimension);
		if (world == null || minecraft.level == null || minecraft.player == null) return null;
		WORLDS.remove(dimension);
		leftLevel = minecraft.level;
		leftPlayer = minecraft.player;
		return world.level;
	}

	/** Swaps the two levels in the engines. True if done, false if the game has to start this level from nothing. */
	public static boolean settle(ClientLevel level) {
		if (leftLevel == null) return false;
		Minecraft minecraft = Minecraft.getInstance();
		LevelExtractor relay = new LevelExtractor(minecraft, new LevelRenderState(), minecraft.levelRenderer);
		leftLevel.levelExtractor = relay;
		SodiumBridge.keepingLevel(() -> relay.setLevel(leftLevel));
		level.levelExtractor = minecraft.levelExtractor;
		World left = new World(leftLevel, leftLevel.getLevelData());
		left.confirmed = false;
		left.inUse = true;
		WORLDS.put(leftLevel.dimension().identifier(), left);
		if (!LivePortals.changedLevel(leftLevel, level)) {
			// Never drawn yet: the main view starts over, and has to be told again about the chunks already there.
			if (Space.isSpace(level) || Space.isSpace(leftLevel)) VoxyBridge.crossing(leftLevel, level, () -> minecraft.setLevel(level));
			else {
				VoxyBridge.unpark();
				minecraft.setLevel(level);
			}
			ClientChunkCache chunks = level.getChunkSource();
			((LoadedChunks) chunks).mcu$forEachChunk(chunk -> chunks.addedLoadedChunks().add(chunk.getPos().pack()));
			return true;
		}
		VoxyBridge.unpark();
		minecraft.level = level;
		((LevelExtractorAccessor) minecraft.levelExtractor).mcu$setLevel(level);
		VoxyBridge.arrived(level);
		minecraft.setCameraEntity(null);
		minecraft.particleEngine.setLevel(level);
		minecraft.gameRenderer.setLevel(level);
		return true;
	}

	public static boolean isSettling() {
		return leftLevel != null;
	}

	/** Everything is in place. True if the player walked into a world that was already there. */
	public static boolean settled() {
		if (leftLevel == null) return false;
		leftLevel.removeEntity(leftPlayer.getId(), Entity.RemovalReason.CHANGED_DIMENSION);
		leftLevel = null;
		leftPlayer = null;
		justArrived = true;
		return true;
	}

	/** Sky, fog and light fade from one place to another; behind a portal they were already seen as they are. */
	static void adjustEye(LocalPlayer player) {
		if (!justArrived) return;
		justArrived = false;
		GameRenderer renderer = Minecraft.getInstance().gameRenderer;
		EnvironmentAttributeProbe surroundings = renderer.mainCamera().attributeProbe();
		surroundings.reset();
		surroundings.tick(player.level(), player.getEyePosition());
		renderer.lightmapRenderStateExtractor.tick();
	}

	/** The server will send what is around the portal again: the rest of the land left behind is of no use. It also says who is out of sight there. */
	private static void keepAround(ClientLevel level, ChunkPos center) {
		List<ChunkPos> far = new ArrayList<>();
		((LoadedChunks) level.getChunkSource()).mcu$forEachChunk(chunk -> {
			ChunkPos pos = chunk.getPos();
			if (!ChunkTrackingView.isWithinDistance(center.x(), center.z(), PortalSight.RADIUS, pos.x(), pos.z(), true)) far.add(pos);
		});
		far.forEach(level.getChunkSource()::drop);
	}

	private static void open(Minecraft minecraft, PortalWorldOpenPayload payload) {
		ClientPacketListener listener = minecraft.getConnection();
		CommonPlayerSpawnInfo info = payload.world();
		if (listener == null || minecraft.level == null || info.dimension().equals(minecraft.level.dimension())) return;
		World left = WORLDS.get(info.dimension().identifier());
		if (left != null) {
			left.confirmed = true;
			in(left, () -> keepAround(left.level, ChunkPos.containing(payload.center())));
			return;
		}
		ClientLevel.ClientLevelData now = listener.levelData;
		ClientLevel.ClientLevelData data = new ClientLevel.ClientLevelData(now.getDifficulty(), now.isHardcore(), info.isFlat());
		data.setGameTime(now.getGameTime());
		// It only passes on which sections changed (LevelExtractorMixin); every view has an extractor of its own.
		LevelExtractor relay = new LevelExtractor(minecraft, new LevelRenderState(), minecraft.levelRenderer);
		ClientLevel level = new ClientLevel(listener, data, info.dimension(), info.dimensionType(), listener.serverChunkRadius,
				listener.serverSimulationDistance, relay, info.isDebug(), info.seed(), info.seaLevel());
		SodiumBridge.keepingLevel(() -> relay.setLevel(level));
		level.getChunkSource().updateViewCenter(SectionPos.blockToSectionCoord(payload.center().getX()),
				SectionPos.blockToSectionCoord(payload.center().getZ()));
		WORLDS.put(info.dimension().identifier(), new World(level, data));
	}

	private static void receive(Minecraft minecraft, PortalWorldPayload payload) {
		World world = WORLDS.get(payload.dimension());
		ClientPacketListener listener = minecraft.getConnection();
		if (world == null || listener == null) return;
		in(world, () -> {
			for (byte[] bytes : payload.packets()) {
				try {
					WorldPackets.decode(bytes, listener.registryAccess(), listener).handle(listener);
				} catch (RuntimeException e) {
					McuMod.LOGGER.warn("A packet about {} was skipped", payload.dimension(), e);
				}
			}
		});
	}

	private static void tick(Minecraft minecraft) {
		if (minecraft.level == null) {
			WORLDS.clear();
			return;
		}
		WORLDS.remove(minecraft.level.dimension().identifier());
		WORLDS.values().removeIf(world -> !world.confirmed && ++world.unconfirmedTicks > 60);
		for (World world : WORLDS.values()) {
			if (!world.inUse || ShipCrossing.goesOnIn(world.level)) continue;
			world.inUse = false;
			ClientPlayNetworking.send(new PortalWorldLeftPayload(world.level.dimension().identifier()));
		}
		if (minecraft.isPaused() || !minecraft.level.tickRateManager().runsNormally()) return;
		for (World world : WORLDS.values()) {
			in(world, () -> {
				world.level.tickEntities();
				world.level.tickBlockEntities();
				world.level.tick(() -> true);
			});
		}
	}

	/** Light and chunk lists, as the game does each frame for its own level. */
	static void frame() {
		for (World world : WORLDS.values()) in(world, world::frame);
	}
}
