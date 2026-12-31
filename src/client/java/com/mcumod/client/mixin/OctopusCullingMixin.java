package com.mcumod.client.mixin;

import com.mcumod.client.render.octopus.ArmsView;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Somebody just outside of the screen, but not their mechanical arms. */
@Mixin(LivingEntityRenderer.class)
public class OctopusCullingMixin {

	@Inject(method = "getBoundingBoxForCulling(Lnet/minecraft/world/entity/LivingEntity;F)Lnet/minecraft/world/phys/AABB;", at = @At("RETURN"), cancellable = true)
	private void mcu$reach(LivingEntity entity, float partial, CallbackInfoReturnable<AABB> cir) {
		double reach = ArmsView.reach(entity);
		if (reach > 0) cir.setReturnValue(cir.getReturnValue().inflate(reach));
	}
}
