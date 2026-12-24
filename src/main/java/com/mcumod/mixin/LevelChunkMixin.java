package com.mcumod.mixin;

import com.mcumod.phases.phase2.world.Reflections;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps track of what is no longer a reflection in the Mirror Dimension. */
@Mixin(LevelChunk.class)
public class LevelChunkMixin {

	@Inject(method = "setBlockState", at = @At("RETURN"))
	private void mcu$changed(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> cir) {
		if (cir.getReturnValue() != null) Reflections.changed((LevelChunk) (Object) this, pos, cir.getReturnValue(), state);
	}
}
