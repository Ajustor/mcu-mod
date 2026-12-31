package com.mcumod.gametest.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mcumod.gametest.Strangers;
import com.mcumod.phases.phase2.synth.Disguise;
import net.minecraft.server.Services;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Whoever is not there is asked of {@link Strangers}. */
@Mixin(Disguise.class)
abstract class DisguiseMixin {

	@ModifyExpressionValue(method = "search", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;services()Lnet/minecraft/server/Services;"))
	private static Services mcu$strangers(Services real) {
		return Strangers.instead(real);
	}
}
