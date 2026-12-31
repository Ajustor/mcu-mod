package com.mcumod.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mcumod.phases.combo.ShoulderRide;
import com.mcumod.phases.falcon.FalconFlight;
import com.mcumod.phases.falcon.WingCatch;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The game lets nobody ride a player, and would seat him on top of the head. */
@Mixin(Entity.class)
public class ShoulderMixin {

	/** It asks whether what one rides is saved with the world: a player is, in a file of his own. */
	@ModifyExpressionValue(method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/EntityType;canSerialize()Z"))
	private boolean mcu$carries(boolean saved, @Local(argsOnly = true) Entity vehicle) {
		return saved || vehicle instanceof Player carrier && (Object) this instanceof Player rider && (ShoulderRide.isBoarding(rider, carrier) || WingCatch.boards(rider));
	}

	@Inject(method = "positionRider(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity$MoveFunction;)V", at = @At("HEAD"), cancellable = true)
	private void mcu$onTheShoulder(Entity passenger, Entity.MoveFunction move, CallbackInfo ci) {
		if (!((Object) this instanceof Player carrier) || !(passenger instanceof Player rider)) return;
		// Caught in the air, they hang under the wings: all of them below the eyes of whoever carries them.
		Vec3 at = FalconFlight.glides(carrier) ? carrier.position().add(0, -2.1, 0) : ShoulderRide.seat(carrier, rider);
		move.accept(rider, at.x, at.y, at.z);
		ci.cancel();
	}

	@Inject(method = "getDismountLocationForPassenger", at = @At("HEAD"), cancellable = true)
	private void mcu$besideThem(LivingEntity passenger, CallbackInfoReturnable<Vec3> cir) {
		if ((Object) this instanceof Player carrier && passenger instanceof Player rider) cir.setReturnValue(ShoulderRide.off(carrier, rider));
	}
}
