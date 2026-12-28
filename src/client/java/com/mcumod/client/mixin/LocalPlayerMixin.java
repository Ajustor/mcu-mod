package com.mcumod.client.mixin;

import com.mcumod.client.render.portal.PortalReach;
import com.mcumod.phases.phase2.item.Phase2Items;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** What one points at may be on the other side of a portal. */
@Mixin(LocalPlayer.class)
public class LocalPlayerMixin {

	@Inject(method = "raycastHitResult", at = @At("RETURN"), cancellable = true)
	private void mcu$throughPortals(float partial, Entity eye, CallbackInfoReturnable<HitResult> cir) {
		cir.setReturnValue(PortalReach.through((LocalPlayer) (Object) this, eye, partial, cir.getReturnValue()));
	}

	/** The suitcase does not leap out of the hand that sets it down. */
	@Inject(method = "itemUsed", at = @At("HEAD"), cancellable = true)
	private void mcu$suitcaseStays(InteractionHand hand, CallbackInfo ci) {
		if (((LocalPlayer) (Object) this).getItemInHand(hand).is(Phase2Items.MARK_5_CASE)) ci.cancel();
	}
}
