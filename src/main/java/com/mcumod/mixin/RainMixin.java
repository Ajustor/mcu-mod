package com.mcumod.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mcumod.phases.phase3.morag.Morag;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** It always rains on Morag. The weather is one for every world, and stays what it is in the others. */
@Mixin(Level.class)
public class RainMixin {

	@ModifyReturnValue(method = "getRainLevel", at = @At("RETURN"))
	private float mcu$rainOnMorag(float level) {
		return Morag.isMorag((Level) (Object) this) ? 1 : level;
	}

	/** Its thunder stays far away: a storm on Earth does not darken it, nor strike there. */
	@ModifyReturnValue(method = "getThunderLevel", at = @At("RETURN"))
	private float mcu$noLightningOnMorag(float level) {
		return Morag.isMorag((Level) (Object) this) ? 0 : level;
	}
}
