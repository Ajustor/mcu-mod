package com.mcumod.mixin;

import com.mcumod.phases.loki.Vanish;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Whoever has vanished raises no dust. */
@Mixin(Entity.class)
public abstract class LokiSprintMixin {

	@Inject(method = "canSpawnSprintParticle", at = @At("HEAD"), cancellable = true)
	private void mcu$noDust(CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof Player player && Vanish.is(player)) cir.setReturnValue(false);
	}
}
