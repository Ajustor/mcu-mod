package com.mcumod.client.mixin.sodium;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mcumod.client.render.portal.SodiumBridge;
import it.unimi.dsi.fastutil.longs.LongCollection;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.map.ChunkTracker;
import net.caffeinemc.mods.sodium.client.render.chunk.map.ChunkTrackerHolder;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sodium expects a single renderer per level: the first to ask for the chunks that came and went empties the list.
 * With views through portals there are several, so each compares what is there with what it knows.
 */
@Mixin(value = SodiumWorldRenderer.class, remap = false)
public class SodiumWorldRendererMixin {

	@Shadow
	private ClientLevel level;

	@Unique
	private LongOpenHashSet mcu$known = new LongOpenHashSet();

	@Inject(method = "initRenderer", at = @At("TAIL"))
	private void mcu$startWithWhatIsThere(CallbackInfo ci) {
		mcu$known = new LongOpenHashSet(ChunkTrackerHolder.get(level).getReadyChunks());
	}

	@WrapOperation(method = "processChunkEvents", at = @At(value = "INVOKE",
			target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/map/ChunkTracker;forEachEvent(Lnet/caffeinemc/mods/sodium/client/render/chunk/map/ChunkTracker$ChunkEventHandler;Lnet/caffeinemc/mods/sodium/client/render/chunk/map/ChunkTracker$ChunkEventHandler;)V"))
	private void mcu$compare(ChunkTracker tracker, ChunkTracker.ChunkEventHandler loaded, ChunkTracker.ChunkEventHandler unloaded,
			Operation<Void> original) {
		original.call(tracker, (ChunkTracker.ChunkEventHandler) (x, z) -> { }, (ChunkTracker.ChunkEventHandler) (x, z) -> { });
		LongCollection ready = tracker.getReadyChunks();
		for (LongIterator it = mcu$known.iterator(); it.hasNext(); ) {
			long chunk = it.nextLong();
			if (ready.contains(chunk)) continue;
			it.remove();
			unloaded.apply(ChunkPos.getX(chunk), ChunkPos.getZ(chunk));
		}
		if (mcu$known.size() == ready.size()) return;
		for (LongIterator it = ready.iterator(); it.hasNext(); ) {
			long chunk = it.nextLong();
			if (mcu$known.add(chunk)) loaded.apply(ChunkPos.getX(chunk), ChunkPos.getZ(chunk));
		}
	}

	@Inject(method = "setLevel", at = @At("HEAD"), cancellable = true)
	private void mcu$notThisOne(ClientLevel level, CallbackInfo ci) {
		if (SodiumBridge.isKeepingLevel()) ci.cancel();
	}
}
