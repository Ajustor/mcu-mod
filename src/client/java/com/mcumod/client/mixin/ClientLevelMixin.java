package com.mcumod.client.mixin;

import com.mcumod.core.zone.FrozenZones;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Same rule as on the server, or arrows would fly on here only. */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {

	@Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
	private void mcu$timeStop(Entity entity, CallbackInfo ci) {
		if (!FrozenZones.isFrozen(entity)) return;
		entity.setOldPosAndRot(); // or it would shiver between its last two positions
		ci.cancel();
	}
}
