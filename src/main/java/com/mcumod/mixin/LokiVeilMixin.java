package com.mcumod.mixin;

import com.mcumod.phases.loki.BorrowedFace;
import com.mcumod.phases.loki.TwinDaggers;
import com.mcumod.phases.loki.Vanish;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The path of Loki: whom creatures are fooled by, his daggers from behind, and nothing left of somebody who is not seen. */
@Mixin(LivingEntity.class)
public abstract class LokiVeilMixin {

	@Inject(method = "canAttack(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true)
	private void mcu$fooled(LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
		if (!BorrowedFace.mayAttack((LivingEntity) (Object) this, target)) cir.setReturnValue(false);
	}

	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float mcu$fromBehind(float damage, ServerLevel level, DamageSource source) {
		return TwinDaggers.blow((LivingEntity) (Object) this, source, damage);
	}

	/** The bubbles of a potion would say where they are. One's own effects go on counting. */
	@Inject(method = "tickEffects", at = @At("HEAD"), cancellable = true)
	private void mcu$noBubbles(CallbackInfo ci) {
		if ((Object) this instanceof Player player && player.level().isClientSide() && !player.isLocalPlayer() && Vanish.is(player)) ci.cancel();
	}
}
