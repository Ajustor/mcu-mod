package com.mcumod.gametest.mixin;

import com.mcumod.gametest.Strangers;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.Services;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Accounts are asked of {@link Strangers}. */
@Mixin(MinecraftServer.class)
abstract class MinecraftServerMixin {

	@Inject(method = "services", at = @At("RETURN"), cancellable = true)
	private void mcu$strangers(CallbackInfoReturnable<Services> cir) {
		cir.setReturnValue(Strangers.instead(cir.getReturnValue()));
	}
}
