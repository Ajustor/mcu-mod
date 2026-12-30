package com.mcumod.mixin;

import com.mcumod.phases.loki.BorrowedFace;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Nobody goes for one they take for their own, nor for what they cannot see. */
@Mixin(Mob.class)
public abstract class LokiMobMixin {

	@ModifyVariable(method = "setTarget", at = @At("HEAD"), argsOnly = true)
	private LivingEntity mcu$fooled(LivingEntity target) {
		return target != null && !BorrowedFace.mayAttack((Mob) (Object) this, target) ? null : target;
	}
}
