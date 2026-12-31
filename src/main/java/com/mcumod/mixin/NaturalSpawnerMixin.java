package com.mcumod.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mcumod.core.portal.PortalSight;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.NaturalSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** As many creatures appear around the players as if no portal were open. */
@Mixin(NaturalSpawner.class)
public abstract class NaturalSpawnerMixin {

	@ModifyExpressionValue(method = "createState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;isPersistenceRequired()Z"))
	private static boolean mcu$notCounted(boolean stays, @Local Entity one) {
		return stays || one instanceof Mob mob && PortalSight.isOnlyKeptByPortal(mob);
	}
}
