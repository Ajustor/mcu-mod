package com.mcumod.mixin;

import com.mcumod.phases.phase2.astral.Astral;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A mind out of its body is a spectator for the game. Those who know the mystic arts see it, and nobody else, spectators included. */
@Mixin(ServerPlayer.class)
public class SpiritMixin {

	@Inject(method = "broadcastToPlayer", at = @At("HEAD"), cancellable = true)
	private void mcu$spirit(ServerPlayer viewer, CallbackInfoReturnable<Boolean> cir) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		if (self != viewer && Astral.is(self)) cir.setReturnValue(Astral.sees(viewer));
	}
}
