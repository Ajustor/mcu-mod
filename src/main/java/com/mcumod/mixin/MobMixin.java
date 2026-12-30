package com.mcumod.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mcumod.core.portal.PortalSight;
import com.mcumod.phases.phase2.stone.MindControl;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Creatures under the sway of the Mind Stone, and those seen through a portal. */
@Mixin(Mob.class)
public abstract class MobMixin {

	/** Closer than this to a player, nobody disappears by themselves. */
	@Unique
	private static final double mcu$NEAR = 32;

	@Inject(method = "serverAiStep", at = @At("HEAD"))
	private void mcu$sway(CallbackInfo ci) {
		if (((Mob) (Object) this).level() instanceof ServerLevel level) MindControl.tick((Mob) (Object) this, level);
	}

	/** Far from every player, the game does away with them, and at once beyond a certain distance: whoever looks through a portal sees them from close by. */
	@ModifyExpressionValue(method = "checkDespawn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;distanceToSqr(Lnet/minecraft/world/entity/Entity;)D"))
	private double mcu$seenThroughAPortal(double away) {
		return away < mcu$NEAR * mcu$NEAR ? away : Math.min(away, PortalSight.nearestEyeSqr((Mob) (Object) this));
	}

	@ModifyVariable(method = "setTarget", at = @At("HEAD"), argsOnly = true)
	private LivingEntity mcu$notTheirMaster(LivingEntity target) {
		return target != null && !MindControl.mayAttack((Mob) (Object) this, target) ? null : target;
	}
}
