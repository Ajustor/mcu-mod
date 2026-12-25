package com.mcumod.mixin;

import com.mcumod.phases.phase2.stone.MindControl;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Creatures under the sway of the Mind Stone. */
@Mixin(Mob.class)
public abstract class MobMixin {

	@Inject(method = "serverAiStep", at = @At("HEAD"))
	private void mcu$sway(CallbackInfo ci) {
		if (((Mob) (Object) this).level() instanceof ServerLevel level) MindControl.tick((Mob) (Object) this, level);
	}

	@ModifyVariable(method = "setTarget", at = @At("HEAD"), argsOnly = true)
	private LivingEntity mcu$notTheirMaster(LivingEntity target) {
		return target != null && !MindControl.mayAttack((Mob) (Object) this, target) ? null : target;
	}
}
