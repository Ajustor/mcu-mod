package com.mcumod.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mcumod.client.render.McuRenderData;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Players of the real world, seen from the Mirror Dimension: pale and see-through, as in a pane of glass. */
@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {

	private static final int GLASS = 0xA0BFE4FF;

	@Inject(method = "isBodyVisible", at = @At("HEAD"), cancellable = true)
	private void mcu$ghost(LivingEntityRenderState state, CallbackInfoReturnable<Boolean> cir) {
		if (Boolean.TRUE.equals(state.getData(McuRenderData.GHOST))) cir.setReturnValue(false);
	}

	/** The faint white the game gives to invisible friends. */
	@ModifyExpressionValue(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
			at = @At(value = "CONSTANT", args = "intValue=654311423"))
	private int mcu$glass(int faint, @Local(argsOnly = true) LivingEntityRenderState state) {
		return Boolean.TRUE.equals(state.getData(McuRenderData.GHOST)) ? GLASS : faint;
	}
}
