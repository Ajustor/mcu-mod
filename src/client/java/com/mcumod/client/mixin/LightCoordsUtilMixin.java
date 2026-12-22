package com.mcumod.client.mixin;

import com.mcumod.client.light.DynamicLights;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Adds the light of glowing entities to what the renderer reads. */
@Mixin(LightCoordsUtil.class)
public abstract class LightCoordsUtilMixin {

	@Inject(method = "getLightCoords(Lnet/minecraft/util/LightCoordsUtil$BrightnessGetter;Lnet/minecraft/world/level/BlockAndLightGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)I",
			at = @At("RETURN"), cancellable = true)
	private static void mcu$dynamicLight(LightCoordsUtil.BrightnessGetter getter, BlockAndLightGetter level, BlockState state,
			BlockPos pos, CallbackInfoReturnable<Integer> cir) {
		int coords = cir.getReturnValueI();
		int lit = DynamicLights.apply(coords, pos);
		if (lit != coords) cir.setReturnValue(lit);
	}
}
