package com.mcumod.mixin;

import com.mcumod.phases.phase2.stone.LatterPanels;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Half of a blow goes to whoever is bound to the one it strikes. */
@Mixin(LivingEntity.class)
public abstract class SoulBondMixin {

	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float mcu$shared(float damage, ServerLevel level, DamageSource source) {
		return LatterPanels.blow((LivingEntity) (Object) this, source, damage);
	}
}
