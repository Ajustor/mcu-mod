package com.mcumod.mixin;

import com.mcumod.phases.stark.ward.Wards;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A suit that was lent leaves whoever dies in it before what they had is dropped, or kept. */
@Mixin(ServerPlayer.class)
public class ServerPlayerMixin {

	@Inject(method = "die", at = @At("HEAD"))
	private void mcu$givesBackTheSuit(DamageSource source, CallbackInfo ci) {
		Wards.detach((ServerPlayer) (Object) this, Wards.Why.DIED);
	}
}
