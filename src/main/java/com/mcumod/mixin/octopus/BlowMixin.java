package com.mcumod.mixin.octopus;

import com.mcumod.phases.octopus.OctopusArms;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** A claw takes some of a blow, and whoever hangs from one strikes less hard. */
@Mixin(LivingEntity.class)
public abstract class BlowMixin {

	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float mcu$claws(float damage, ServerLevel level, DamageSource source) {
		return OctopusArms.blow((LivingEntity) (Object) this, source, damage);
	}
}
