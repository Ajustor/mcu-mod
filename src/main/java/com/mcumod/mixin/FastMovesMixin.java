package com.mcumod.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mcumod.core.combat.FastMoves;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** On foot 10 blocks, gliding 17: neither is enough for what our powers do when the server is late. */
@Mixin(ServerGamePacketListenerImpl.class)
public class FastMovesMixin {

	@Shadow
	public ServerPlayer player;
	@Shadow
	private int receivedMovePacketCount;
	@Shadow
	private int knownMovePacketCount;

	@ModifyExpressionValue(method = "handlePlayerPositionChange", at = {@At(value = "CONSTANT", args = "floatValue=100.0"), @At(value = "CONSTANT", args = "floatValue=300.0")})
	private float mcu$fast(float limit) {
		return FastMoves.limit(player, receivedMovePacketCount - knownMovePacketCount, limit);
	}
}
