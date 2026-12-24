package com.mcumod.client.mixin;

import com.mcumod.client.fx.BifrostFx;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Between two worlds, a traveller of the Bifrost keeps seeing the bridge. */
@Mixin(LevelLoadingScreen.class)
public abstract class LevelLoadingScreenMixin {

	@Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
	private void mcu$bridge(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		if (!BifrostFx.travelling()) return;
		BifrostFx.draw(g, 1f, delta);
		ci.cancel();
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void mcu$noProgressBar(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		if (BifrostFx.travelling()) ci.cancel();
	}
}
