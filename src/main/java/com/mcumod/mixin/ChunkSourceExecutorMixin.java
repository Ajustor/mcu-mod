package com.mcumod.mixin;

import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase2.world.MirrorDimension;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * When the game stands still until a chunk of the mirror is there, the real world has to go on working: that chunk is
 * made from one of its own (MirrorGenerator), and each would wait for the other for ever.
 */
@Mixin(targets = "net.minecraft.server.level.ServerChunkCache$MainThreadExecutor")
public class ChunkSourceExecutorMixin {

	@Shadow
	@Final
	ServerChunkCache this$0;

	@Inject(method = "pollTask", at = @At("RETURN"), cancellable = true)
	private void mcu$realWorldToo(CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValueZ() && this$0.getLevel() instanceof ServerLevel level && MirrorDimension.isMirror(level)) {
			cir.setReturnValue(Universes.get(level, net.minecraft.world.level.Level.OVERWORLD).getChunkSource().pollTask());
		}
	}
}
