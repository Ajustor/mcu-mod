package com.mcumod.mixin;

import com.mcumod.phases.phase2.synth.SynthLife;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** A synthetic body is one of theirs to golems and sentinels, and nobody is anybody's enemy once soothed. */
@Mixin(Mob.class)
public abstract class SynthMobMixin {

	@ModifyVariable(method = "setTarget", at = @At("HEAD"), argsOnly = true)
	private LivingEntity mcu$oneOfTheirs(LivingEntity target) {
		return target != null && !SynthLife.mayAttack((Mob) (Object) this, target) ? null : target;
	}
}
