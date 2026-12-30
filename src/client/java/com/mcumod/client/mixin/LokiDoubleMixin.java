package com.mcumod.client.mixin;

import com.mcumod.client.render.loki.DoubleView;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The doubles of Loki's path come and go like something seen in water. */
@Mixin(AvatarRenderer.class)
public abstract class LokiDoubleMixin {

	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
	private void mcu$double(Avatar entity, AvatarRenderState state, float partial, CallbackInfo ci) {
		DoubleView.extract(entity, state, partial);
	}

	@Inject(method = "scale(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V", at = @At("TAIL"))
	private void mcu$waver(AvatarRenderState state, PoseStack pose, CallbackInfo ci) {
		DoubleView.waver(state, pose);
	}
}
