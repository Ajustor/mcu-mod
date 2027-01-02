package com.mcumod.mixin.multiverse;

import com.mcumod.phases.multiverse.UniverseRules;
import com.mcumod.phases.multiverse.Universes;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ground, caves, structures and slime chunks all start from here: each universe grows from a seed of its own. */
@Mixin(ServerLevel.class)
public abstract class UniverseSeedMixin {

	@Inject(method = "getSeed", at = @At("RETURN"), cancellable = true)
	private void mcu$seedOfTheUniverse(CallbackInfoReturnable<Long> cir) {
		int universe = Universes.of((ServerLevel) (Object) this);
		if (universe != 0) cir.setReturnValue(UniverseRules.seed(cir.getReturnValueJ(), universe));
	}
}
