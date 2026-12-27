package com.mcumod.client.mixin;

import com.mcumod.client.render.energy.DomeVeil;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Chests and signs under a dome that hides them, seen from outside. */
@Mixin(BlockEntityRenderDispatcher.class)
public class BlockEntityRenderDispatcherMixin {

	@Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true)
	private void mcu$veiled(BlockEntity entity, float partial, ModelFeatureRenderer.CrumblingOverlay breaking, boolean global, CallbackInfoReturnable<BlockEntityRenderState> cir) {
		if (DomeVeil.hides(entity.getBlockPos().getX() + 0.5, entity.getBlockPos().getY(), entity.getBlockPos().getZ() + 0.5)) cir.setReturnValue(null);
	}
}
