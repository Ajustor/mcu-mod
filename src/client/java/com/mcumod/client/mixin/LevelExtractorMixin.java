package com.mcumod.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mcumod.client.render.energy.DomeVeil;
import com.mcumod.client.render.energy.DomeView;
import com.mcumod.client.render.portal.LivePortals;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game only tells the main extractor about changed blocks: pass it on to the views through portals, and to what is drawn under the domes. */
@Mixin(LevelExtractor.class)
public class LevelExtractorMixin {

	@Inject(method = "setSectionDirty(IIIZ)V", at = @At("TAIL"))
	private void mcu$changedBlocks(int x, int y, int z, boolean fromPlayer, CallbackInfo ci) {
		LivePortals.sectionChanged((LevelExtractor) (Object) this, x, y, z);
		DomeView.changed((LevelExtractor) (Object) this, x, y, z);
	}

	@Inject(method = "allChanged", at = @At("TAIL"))
	private void mcu$startOver(CallbackInfo ci) {
		LivePortals.everythingChanged((LevelExtractor) (Object) this);
		DomeView.everythingChanged();
	}

	/** Seen from outside, there is nothing to point at under a dome. */
	@ModifyExpressionValue(method = "extractBlockOutline", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/border/WorldBorder;isWithinBounds(Lnet/minecraft/core/BlockPos;)Z"))
	private boolean mcu$nothingThere(boolean within, @Local BlockPos pos) {
		return within && !DomeVeil.hides(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
	}

	@ModifyExpressionValue(method = "extractBlockDestroyAnimation", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;distToCenterSqr(DDD)D"))
	private double mcu$noCracks(double far, @Local BlockPos pos) {
		return DomeVeil.hides(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) ? Double.MAX_VALUE : far;
	}
}
