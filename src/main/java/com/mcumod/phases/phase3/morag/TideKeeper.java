package com.mcumod.phases.phase3.morag;

import com.mcumod.phases.phase3.morag.DrownedTemple.Cell;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Moves the water of the basin of Morag to where {@link Tide} says it is. A layer at a time, block by block from the far end to the gate,
 * a few of them every tick, and none of them told to flow. A chunk that has just been loaded is put right as a whole, whatever the sea
 * was doing when it was last seen: nothing is saved.
 * <p>
 * Only water comes and goes. What anybody has built there stays as it is.
 */
final class TideKeeper {

	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_ON_PLACE;
	/** Chunks put right in a tick. */
	private static final int AT_ONCE = 2;
	/** From how far one is told, and how much further one has to go to be told again on one's way back. */
	private static final double NEAR = 110, GONE = 40;
	private static final BlockState WATER = Blocks.WATER.defaultBlockState(), AIR = Blocks.AIR.defaultBlockState();

	/** One place of the basin, and when its turn comes in its layer. */
	private record Place(int x, int y, int z, boolean open, int turn) {
	}

	private static final class Places {
		static final Long2ObjectMap<List<Place>> BY_CHUNK = new Long2ObjectOpenHashMap<>();

		static {
			for (int y = Tide.LOW; y < Tide.HIGH; y++) {
				List<Cell> layer = DrownedTemple.layer(y);
				for (int i = 0; i < layer.size(); i++) {
					Cell cell = layer.get(i);
					BY_CHUNK.computeIfAbsent(ChunkPos.pack(cell.x() >> 4, cell.z() >> 4), k -> new ArrayList<>()).add(new Place(cell.x(), y, cell.z(), cell.open(), i));
				}
			}
		}
	}

	/** Loaded, and those of them where the water may be anywhere. */
	private static final LongOpenHashSet LOADED = new LongOpenHashSet();
	private static final LongLinkedOpenHashSet STALE = new LongLinkedOpenHashSet();
	private static final Set<UUID> TOLD = new HashSet<>();
	/** Height the water has everywhere it is right; less than 0 before anything is. */
	private static int done = -1;
	/** The layer that comes or goes, how many of its places have, and which way. */
	private static int turn;
	private static boolean rises;

	private TideKeeper() {
	}

	static void register() {
		// Where the water goes takes a moment to work out: not when somebody lands.
		ServerLifecycleEvents.SERVER_STARTING.register(server -> CompletableFuture.runAsync(Places.BY_CHUNK::size));
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, isNew) -> {
			long at = chunk.getPos().pack();
			if (!Morag.isMorag(level) || !Places.BY_CHUNK.containsKey(at)) return;
			LOADED.add(at);
			STALE.add(at);
		});
		ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> {
			if (!Morag.isMorag(level)) return;
			LOADED.remove(chunk.getPos().pack());
			STALE.remove(chunk.getPos().pack());
		});
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (!Morag.isMorag(level)) return;
			tell(level);
			if (!LOADED.isEmpty()) move(level, Tide.surface(level.getGameTime()));
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			LOADED.clear();
			STALE.clear();
			TOLD.clear();
			done = -1;
			turn = 0;
		});
	}

	// ------------------------------------------------------------------------------------------------ the water

	private static void move(ServerLevel level, int target) {
		boolean up = target > done;
		if (done < 0 || Math.abs(target - done) > 1 || turn > 0 && target != done && up != rises || turn > 0 && target == done) {
			// Somebody has moved time, or nobody was there to see it go by.
			done = target;
			turn = 0;
			STALE.addAll(LOADED);
		}
		for (int i = 0; i < AT_ONCE && !STALE.isEmpty(); i++) settle(level, STALE.removeFirstLong());
		if (target == done) return;
		rises = up;
		int y = up ? done : done - 1;
		List<Cell> layer = DrownedTemple.layer(y);
		int until = Math.min(layer.size(), turn + 1 + layer.size() / (Tide.PACE - 20));
		for (; turn < until; turn++) {
			Cell cell = layer.get(turn);
			if (LOADED.contains(ChunkPos.pack(cell.x() >> 4, cell.z() >> 4))) set(level, new BlockPos(cell.x(), y, cell.z()), cell.open(), up);
		}
		if (turn < layer.size()) return;
		if (up) for (Cell cell : layer) if (!cell.open() && LOADED.contains(ChunkPos.pack(cell.x() >> 4, cell.z() >> 4))) runInto(level, new BlockPos(cell.x(), y, cell.z()));
		done = target;
		turn = 0;
		// Whatever has run where it should not since, now that it will not move for a while.
		if (done == Tide.LOW || done == Tide.HIGH) STALE.addAll(LOADED);
	}

	/** Everything in that chunk, as the rest of the basin is right now. */
	private static void settle(ServerLevel level, long chunk) {
		int moving = turn == 0 ? -1 : rises ? done : done - 1;
		for (Place place : Places.BY_CHUNK.get(chunk)) {
			boolean wet = place.y == moving ? place.turn < turn == rises : place.y < done;
			set(level, new BlockPos(place.x, place.y, place.z), place.open, wet);
		}
		for (Place place : Places.BY_CHUNK.get(chunk)) if (!place.open && place.y < done) runInto(level, new BlockPos(place.x, place.y, place.z));
	}

	private static void set(ServerLevel level, BlockPos pos, boolean open, boolean wet) {
		BlockState state = level.getBlockState(pos);
		if (wet) {
			if (!open) return;
			if (state.isAir() || state.is(Blocks.WATER) && !state.getFluidState().isSource()) level.setBlock(pos, WATER, QUIET);
			else if (isLogged(state, false)) level.setBlock(pos, state.setValue(BlockStateProperties.WATERLOGGED, true), QUIET);
		} else if (state.is(Blocks.WATER) || state.is(Blocks.BUBBLE_COLUMN)) {
			level.setBlock(pos, AIR, QUIET);
			if (!open) for (Direction way : Direction.values()) flow(level, pos.relative(way));
		} else if (open && isLogged(state, true)) level.setBlock(pos, state.setValue(BlockStateProperties.WATERLOGGED, false), QUIET);
	}

	private static boolean isLogged(BlockState state, boolean now) {
		return state.getBlock() instanceof SimpleWaterloggedBlock && state.hasProperty(BlockStateProperties.WATERLOGGED) && state.getValue(BlockStateProperties.WATERLOGGED) == now;
	}

	/** Somebody has dug there: the water beside it is free to come in. */
	private static void runInto(ServerLevel level, BlockPos dug) {
		if (level.getBlockState(dug).isAir()) for (Direction way : Direction.Plane.HORIZONTAL) flow(level, dug.relative(way));
	}

	private static void flow(ServerLevel level, BlockPos pos) {
		if (level.isLoaded(pos) && level.getFluidState(pos).is(FluidTags.WATER)) level.scheduleTick(pos, level.getFluidState(pos).getType(), 5);
	}

	// ------------------------------------------------------------------------------------------------ those who are there

	/** From the basin; whoever is still high up in the air is far. */
	private static double away(ServerPlayer player) {
		return Math.max(Math.hypot(player.getX(), player.getZ() - 15), player.getY() - Tide.HIGH);
	}

	private static void tell(ServerLevel level) {
		long time = level.getGameTime();
		int now = Tide.into(time);
		if (now == Tide.EBB_AT) all(level, "morag_ebb", SoundEvents.CONDUIT_DEACTIVATE, 0.5f);
		if (now == Tide.FLOOD_AT - Tide.WARNING) all(level, "morag_flood_soon", SoundEvents.BELL_RESONATE, 0.5f);
		if (now == Tide.FLOOD_AT) all(level, "morag_flood", SoundEvents.CONDUIT_ACTIVATE, 0.5f);
		if (time % 20 != 0) return;
		TOLD.removeIf(id -> !(level.getPlayerByUUID(id) instanceof ServerPlayer player) || away(player) > NEAR + GONE);
		for (ServerPlayer player : level.players()) {
			if (away(player) > NEAR || !TOLD.add(player.getUUID())) continue;
			Tide.Phase phase = Tide.phase(time);
			boolean open = phase == Tide.Phase.LOW, soon = phase == Tide.Phase.EBB;
			int minutes = Math.max(1, Math.round(Tide.untilTurn(time) / 1200f));
			player.sendOverlayMessage(soon ? Component.translatable("message.mcu.morag_ebb") : Component.translatable(open ? "message.mcu.morag_low" : "message.mcu.morag_high", minutes));
		}
	}

	private static void all(ServerLevel level, String message, SoundEvent sound, float pitch) {
		for (ServerPlayer player : level.players()) {
			if (away(player) > NEAR) continue;
			player.sendOverlayMessage(Component.translatable("message.mcu." + message));
			// To each of them, where they are: two who stand together hear it once.
			player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), SoundSource.AMBIENT, player.getX(), player.getY(), player.getZ(), 1.5f, pitch, level.getRandom().nextLong()));
		}
	}
}
