package com.mcumod.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mcumod.phases.phase3.space.Benatar;
import com.mcumod.phases.phase3.space.Vacuum;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Vehicles and players out in space. The game lets a vehicle go 10 blocks per tick of the server. One late tick and the ship, which goes 3, was pulled back. */
@Mixin(ServerGamePacketListenerImpl.class)
public class ShipSpeedMixin {

	@Shadow
	public ServerPlayer player;

	/** Floating there is no cheating. */
	@ModifyExpressionValue(method = "handlePlayerPositionChange", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;isAutoSpinAttack()Z"))
	private boolean mcu$weightless(boolean spinning) {
		return spinning || Vacuum.floats(player);
	}

	@ModifyExpressionValue(method = "handleMoveVehicle", at = @At(value = "CONSTANT", args = "doubleValue=100.0"))
	private double mcu$fastShip(double limit) {
		return player.getRootVehicle() instanceof Benatar ? Benatar.FARTHEST * Benatar.FARTHEST : limit;
	}
}
