package com.mcumod.client.mixin.sodium;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mcumod.client.render.energy.DomeVeil;
import java.util.Map;
import java.util.WeakHashMap;
import net.caffeinemc.mods.sodium.client.render.chunk.DefaultChunkRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderListIterable;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.render.viewport.CameraTransform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pieces of terrain a dome hides have nothing to draw. Sodium keeps its lists of what to draw from one frame to the next: they are made
 * again when what is hidden changes, once.
 */
@Mixin(value = DefaultChunkRenderer.class, remap = false)
public class SodiumChunkRendererMixin {

	@Unique
	private final Map<RenderRegion, Integer> mcu$veil = new WeakHashMap<>();

	@Inject(method = "prepare", at = @At("HEAD"))
	private void mcu$veilChanged(ChunkRenderListIterable lists, CameraTransform camera, boolean indexed, CallbackInfo ci) {
		boolean veiled = DomeVeil.refresh();
		int version = DomeVeil.version();
		if (!veiled && mcu$veil.isEmpty() && version == 0) return;
		for (var it = lists.iterator(); it.hasNext(); ) {
			RenderRegion region = it.next().getRegion();
			Integer known = mcu$veil.put(region, version);
			if (known == null || known != version) region.clearAllCachedBatches();
		}
	}

	@WrapOperation(method = "fillCommandBuffer", at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/data/SectionRenderDataUnsafe;getSliceMask(J)I"))
	private static int mcu$veiled(long pointer, Operation<Integer> original, @Local(index = 15) int x, @Local(index = 16) int y, @Local(index = 17) int z) {
		return DomeVeil.hidesSection(x, y, z) ? 0 : original.call(pointer);
	}
}
