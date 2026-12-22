package com.mcumod.mixin;

import com.mcumod.core.attachment.McuAttachments;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Mobs cannot pick a cloaked agent as a target. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

	@Inject(method = "canBeSeenAsEnemy", at = @At("HEAD"), cancellable = true)
	private void mcu$stealth(CallbackInfoReturnable<Boolean> cir) {
		if (((LivingEntity) (Object) this).getAttachedOrElse(McuAttachments.STEALTH, false)) cir.setReturnValue(false);
	}
}
