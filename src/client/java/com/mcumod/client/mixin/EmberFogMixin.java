package com.mcumod.client.mixin;

import com.mcumod.client.render.hela.EmberSky;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** What is far away in Asgard takes the colour of the sky behind it. */
@Mixin(FogRenderer.class)
public abstract class EmberFogMixin {

	@Inject(method = "setupFog", at = @At("RETURN"))
	private void mcu$embers(Camera camera, int distance, DeltaTracker delta, float darkness, ClientLevel level, CallbackInfoReturnable<FogData> ci) {
		if (camera.getFluidInCamera() == FogType.NONE) EmberSky.tint(level, ci.getReturnValue().color);
	}
}
