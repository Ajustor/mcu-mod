package com.mcumod.client.mixin;

import com.mcumod.client.render.portal.LivePortals;
import com.mcumod.client.render.portal.LoadedChunks;
import com.mcumod.client.render.portal.SodiumBridge;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.Consumer;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.SectionPos;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The game keeps chunks in a ring around the player and ignores the others. Those the server sends for the far end of
 * a portal go to a second store, and move from one to the other as the ring moves: stepping through a portal swaps
 * them, without anything being loaded again.
 */
@Mixin(ClientChunkCache.class)
public class ClientChunkCacheMixin implements LoadedChunks {

	@Shadow
	@Final
	private ClientLevel level;

	@Shadow
	private volatile ClientChunkCache.Storage storage;

	@Unique
	private final Map<Long, LevelChunk> mcu$far = new ConcurrentHashMap<>();
	@Unique
	private final List<LevelChunk> mcu$kept = new ArrayList<>();

	/** The lists of newly loaded chunks belong to the main view, which empties them: a portal's view must not. */
	@Inject(method = "flipUpdateTrackingSets", at = @At("HEAD"), cancellable = true)
	private void mcu$keepForMainView(CallbackInfo ci) {
		if (LivePortals.isDrawing()) ci.cancel();
	}

	@Inject(method = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/LevelChunk;",
			at = @At("HEAD"), cancellable = true)
	private void mcu$farChunk(int x, int z, ChunkStatus status, boolean orEmpty, CallbackInfoReturnable<LevelChunk> cir) {
		if (mcu$far.isEmpty()) return;
		LevelChunk chunk = mcu$far.get(ChunkPos.pack(x, z));
		if (chunk != null) cir.setReturnValue(chunk);
	}

	@Inject(method = "replaceWithPacketData", at = @At("HEAD"), cancellable = true)
	private void mcu$receiveFarChunk(int x, int z, ClientboundLevelChunkPacketData data, CallbackInfoReturnable<LevelChunk> cir) {
		if (storage.inRange(x, z)) return;
		ChunkPos pos = new ChunkPos(x, z);
		LevelChunk chunk = mcu$far.get(pos.pack());
		if (chunk == null) {
			chunk = new LevelChunk(level, pos);
			chunk.replaceWithPacketData(x, z, data);
			mcu$far.put(pos.pack(), chunk);
			storage.onChunkAdded(chunk);
		} else {
			chunk.replaceWithPacketData(x, z, data);
			storage.refreshEmptySections(chunk);
		}
		level.onChunkLoaded(pos);
		SodiumBridge.farChunkLoaded(level, x, z);
		cir.setReturnValue(chunk);
	}

	@Inject(method = "drop", at = @At("HEAD"))
	private void mcu$dropFarChunk(ChunkPos pos, CallbackInfo ci) {
		LevelChunk chunk = mcu$far.remove(pos.pack());
		if (chunk == null) return;
		storage.onChunkRemoved(chunk);
		level.unload(chunk);
	}

	@Inject(method = "onSectionEmptinessChanged", at = @At("HEAD"))
	private void mcu$farSectionChanged(int x, int y, int z, boolean empty, CallbackInfo ci) {
		if (!mcu$far.containsKey(ChunkPos.pack(x, z))) return;
		long section = SectionPos.asLong(x, y, z);
		if (empty) storage.markSectionEmpty(section);
		else storage.markSectionNotEmpty(section);
	}

	@Inject(method = "updateViewCenter", at = @At("TAIL"))
	private void mcu$moveRing(int x, int z, CallbackInfo ci) {
		AtomicReferenceArray<LevelChunk> ring = storage.chunks;
		for (int i = 0; i < ring.length(); i++) {
			LevelChunk chunk = ring.get(i);
			if (chunk == null || storage.inRange(chunk.getPos().x(), chunk.getPos().z())) continue;
			mcu$far.put(chunk.getPos().pack(), chunk);
			ring.set(i, null);
			storage.chunkCount--;
		}
		mcu$fillRing();
	}

	/** Another render distance makes a new ring, which only copies what fits: nothing else may be forgotten. */
	@Inject(method = "updateViewRadius", at = @At("HEAD"))
	private void mcu$beforeNewRing(int radius, CallbackInfo ci) {
		mcu$kept.clear();
		for (int i = 0; i < storage.chunks.length(); i++) if (storage.chunks.get(i) != null) mcu$kept.add(storage.chunks.get(i));
	}

	@Inject(method = "updateViewRadius", at = @At("TAIL"))
	private void mcu$afterNewRing(int radius, CallbackInfo ci) {
		for (LevelChunk chunk : mcu$kept) {
			ChunkPos pos = chunk.getPos();
			if (storage.inRange(pos.x(), pos.z()) && storage.getChunk(storage.getIndex(pos.x(), pos.z())) == chunk) continue;
			mcu$far.put(pos.pack(), chunk);
		}
		mcu$kept.clear();
		mcu$far.values().forEach(storage::onChunkAdded);
		mcu$fillRing();
	}

	@Unique
	private void mcu$fillRing() {
		mcu$far.values().removeIf(chunk -> {
			ChunkPos pos = chunk.getPos();
			if (!storage.inRange(pos.x(), pos.z())) return false;
			if (storage.chunks.getAndSet(storage.getIndex(pos.x(), pos.z()), chunk) == null) storage.chunkCount++;
			return true;
		});
	}

	@Override
	public void mcu$forEachChunk(Consumer<LevelChunk> action) {
		for (int i = 0; i < storage.chunks.length(); i++) {
			LevelChunk chunk = storage.chunks.get(i);
			if (chunk != null) action.accept(chunk);
		}
		mcu$far.values().forEach(action);
	}
}
