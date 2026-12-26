package com.mcumod.mixin;

import com.mcumod.phases.phase2.astral.Astral;
import net.minecraft.network.protocol.game.ServerboundSpectatorActionPacket;
import net.minecraft.network.protocol.game.ServerboundTeleportToEntityPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A mind out of its body neither looks through others' eyes nor jumps to them, as a spectator of the game would. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class SpectatorPacketMixin {

	@Shadow
	public ServerPlayer player;

	@Inject(method = "handleSpectatorAction", at = @At("HEAD"), cancellable = true)
	private void mcu$noEyes(ServerboundSpectatorActionPacket packet, CallbackInfo ci) {
		if (Astral.is(player)) ci.cancel();
	}

	@Inject(method = "handleTeleportToEntityPacket", at = @At("HEAD"), cancellable = true)
	private void mcu$noJump(ServerboundTeleportToEntityPacket packet, CallbackInfo ci) {
		if (Astral.is(player)) ci.cancel();
	}
}
