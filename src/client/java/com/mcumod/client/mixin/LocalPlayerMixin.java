package com.mcumod.client.mixin;

import com.mcumod.client.render.portal.PortalReach;
import com.mcumod.phases.phase1.ability.HoverFlight;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.item.Phase2Items;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** What one points at may be on the other side of a portal. */
@Mixin(LocalPlayer.class)
public class LocalPlayerMixin {

	/** How far the speed of a fall still carries whoever starts to fly: six tenths of it are left at each tick. */
	private static final double MCU$HELD_UP_AFTER = 2.5;

	@Inject(method = "raycastHitResult", at = @At("RETURN"), cancellable = true)
	private void mcu$throughPortals(float partial, Entity eye, CallbackInfoReturnable<HitResult> cir) {
		cir.setReturnValue(PortalReach.through((LocalPlayer) (Object) this, eye, partial, cir.getReturnValue()));
	}

	/**
	 * Taking off as one falls onto the ground: the flight holds one up over a few ticks, and the game takes the feet that touch meanwhile for a
	 * landing. One leaves the ground as if one were already standing on it.
	 */
	@Inject(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;onUpdateAbilities()V", ordinal = 1))
	private void mcu$leavesTheGround(CallbackInfo ci) {
		LocalPlayer player = (LocalPlayer) (Object) this;
		double falls = player.getDeltaMovement().y;
		if (!player.getAbilities().flying || player.onGround() || falls >= 0 || !HoverFlight.isReady(player)) return;
		if (!player.level().noCollision(player, player.getBoundingBox().expandTowards(0, falls * MCU$HELD_UP_AFTER - 0.1, 0))) player.jumpFromGround();
	}

	/** Neither the suitcase leaps out of the hand that sets it down, nor Mjolnir out of the one that spins it. */
	@Inject(method = "itemUsed", at = @At("HEAD"), cancellable = true)
	private void mcu$suitcaseStays(InteractionHand hand, CallbackInfo ci) {
		ItemStack used = ((LocalPlayer) (Object) this).getItemInHand(hand);
		if (used.is(Phase2Items.MARK_5_CASE) || used.is(Phase1Items.MJOLNIR)) ci.cancel();
	}
}
