package com.mcumod.client.mixin.horizons;

import com.mcumod.client.render.portal.ViewGrass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** One map of the grass for each view through a portal, see {@link ViewGrass}. Without Immersive VFX, this does nothing. */
@Pseudo
@Mixin(targets = "com.shinyflvres.immersivevfx.client.VfxGpuGrass", remap = false)
public class ImmersiveGrassMixin {

	@Inject(method = "get", at = @At("RETURN"), cancellable = true)
	private static void mcu$ofThisView(CallbackInfoReturnable<Object> cir) {
		Object own = ViewGrass.current(cir.getReturnValue().getClass());
		if (own != null) cir.setReturnValue(own);
	}

	@Inject(method = {"blockChanged", "chunkChanged", "invalidate"}, at = @At("HEAD"))
	private void mcu$everywhere(CallbackInfo ci) {
		ViewGrass.changed(this);
	}
}
