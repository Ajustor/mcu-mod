package com.mcumod.client.mixin;

import com.mcumod.client.render.portal.LivePortals;
import net.minecraft.client.renderer.extract.LevelExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game only tells the main extractor about changed blocks: pass it on to the views through portals. */
@Mixin(LevelExtractor.class)
public class LevelExtractorMixin {

	@Inject(method = "setSectionDirty(IIIZ)V", at = @At("TAIL"))
	private void mcu$changedBlocks(int x, int y, int z, boolean fromPlayer, CallbackInfo ci) {
		LivePortals.sectionChanged((LevelExtractor) (Object) this, x, y, z);
	}

	@Inject(method = "allChanged", at = @At("TAIL"))
	private void mcu$startOver(CallbackInfo ci) {
		LivePortals.everythingChanged((LevelExtractor) (Object) this);
	}
}
