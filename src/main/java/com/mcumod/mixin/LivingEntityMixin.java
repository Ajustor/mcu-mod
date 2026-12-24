package com.mcumod.mixin;

import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.dimension.Ghosts;
import com.mcumod.phases.phase1.ability.SuitTraits;
import com.mcumod.phases.phase1.ability.SuitWeapons;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Mobs cannot pick a cloaked agent, or a suit behind its flares, as a target. Suits with weak spots take more. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

	@Inject(method = "canBeSeenAsEnemy", at = @At("HEAD"), cancellable = true)
	private void mcu$stealth(CallbackInfoReturnable<Boolean> cir) {
		if (((LivingEntity) (Object) this).getAttachedOrElse(McuAttachments.STEALTH, false)
				|| SuitWeapons.isCovered((LivingEntity) (Object) this)) cir.setReturnValue(false);
	}

	/** One neither bumps into nor aims at someone who stands in the other world. */
	@Inject(method = {"isPushable", "isPickable"}, at = @At("HEAD"), cancellable = true)
	private void mcu$ghost(CallbackInfoReturnable<Boolean> cir) {
		if (Ghosts.isGhost((LivingEntity) (Object) this)) cir.setReturnValue(false);
	}

	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float mcu$weakSpots(float damage, ServerLevel level, DamageSource source) {
		return (Object) this instanceof Player player ? SuitTraits.exposed(player, source, damage) : damage;
	}
}
