package com.mcumod.client.mixin;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.entity.LivingEntity;
import com.mcumod.core.attachment.McuAttachments;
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

	@Inject(method = "isBodyVisible", at = @At("HEAD"), cancellable = true)
	private void mcu$ghost(LivingEntityRenderState state, CallbackInfoReturnable<Boolean> cir) {
		if (McuRenderData.isGhost(state)) cir.setReturnValue(false);
	}

	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
	private void mcu$webbed(LivingEntity entity, LivingEntityRenderState state, float partial, CallbackInfo ci) {
		state.setData(McuRenderData.WEBBED, entity.getAttachedOrElse(McuAttachments.WEBBED, 0L) > entity.level().getGameTime());
	}

	/** The faint white the game gives to invisible friends. */
	@ModifyExpressionValue(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
			at = @At(value = "CONSTANT", args = "intValue=654311423"))
	private int mcu$glass(int faint, @Local(argsOnly = true) LivingEntityRenderState state) {
		return McuRenderData.isGhost(state) ? Boolean.TRUE.equals(state.getData(McuRenderData.ASTRAL)) ? McuRenderData.GOLD : McuRenderData.GLASS : faint;
	}
}
