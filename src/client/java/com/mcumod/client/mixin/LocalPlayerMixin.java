package com.mcumod.client.mixin;

import com.mcumod.client.render.portal.PortalReach;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** What one points at may be on the other side of a portal. */
@Mixin(LocalPlayer.class)
public class LocalPlayerMixin {

	@Inject(method = "raycastHitResult", at = @At("RETURN"), cancellable = true)
	private void mcu$throughPortals(float partial, Entity eye, CallbackInfoReturnable<HitResult> cir) {
		cir.setReturnValue(PortalReach.through((LocalPlayer) (Object) this, eye, partial, cir.getReturnValue()));
	}
}
