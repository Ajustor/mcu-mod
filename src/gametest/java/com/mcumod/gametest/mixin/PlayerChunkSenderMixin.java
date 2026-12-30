package com.mcumod.gametest.mixin;

import com.mcumod.gametest.Rough;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.PlayerChunkSender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The land comes when {@link Rough} says so. */
@Mixin(PlayerChunkSender.class)
abstract class PlayerChunkSenderMixin {

	@Inject(method = "sendNextChunks", at = @At("HEAD"), cancellable = true)
	private void mcu$rough(ServerPlayer player, CallbackInfo ci) {
		if (Rough.landSleeps()) ci.cancel();
	}
}
