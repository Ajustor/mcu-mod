package com.mcumod.client.mixin.horizons;

import com.mcumod.client.render.portal.VoxyBridge;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Voxy opens a store on the disk for each world it keeps, which stops the game for a second: it has nothing to keep of space. */
@Pseudo
@Mixin(targets = "me.cortex.voxy.common.world.service.VoxelIngestService", remap = false)
public class VoxelIngestMixin {

	@Inject(method = "tryAutoIngestChunk", at = @At("HEAD"), cancellable = true)
	private static void mcu$notSpace(LevelChunk chunk, CallbackInfoReturnable<Boolean> cir) {
		if (VoxyBridge.ignores(chunk.getLevel())) cir.setReturnValue(false);
	}
}
