package com.mcumod.client.mixin;

import com.mcumod.client.light.DynamicLights;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Entities look their light up on their own: they need the dynamic lights too. */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin<T extends Entity> {

	@Inject(method = "getPackedLightCoords", at = @At("RETURN"), cancellable = true)
	private void mcu$dynamicLight(T entity, float partialTick, CallbackInfoReturnable<Integer> cir) {
		int coords = cir.getReturnValueI();
		int lit = DynamicLights.apply(coords, BlockPos.containing(entity.getLightProbePosition(partialTick)));
		if (lit != coords) cir.setReturnValue(lit);
	}
}
