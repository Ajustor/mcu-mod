package com.mcumod.mixin;

import com.mcumod.core.zone.FrozenZones;
import com.mcumod.phases.phase2.world.MirrorSight;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Entities caught in a frozen zone do not live through this tick. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {

	@Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
	private void mcu$timeStop(Entity entity, CallbackInfo ci) {
		if (FrozenZones.isFrozen(entity)) ci.cancel();
	}

	@Inject(method = "removePlayerImmediately", at = @At("HEAD"))
	private void mcu$leaveTheMirror(ServerPlayer player, Entity.RemovalReason reason, CallbackInfo ci) {
		MirrorSight.forget(player);
	}
}
