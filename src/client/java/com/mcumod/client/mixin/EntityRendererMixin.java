package com.mcumod.client.mixin;

import com.mcumod.client.anim.OwnWeapons;
import com.mcumod.client.fx.InfraredScan;
import com.mcumod.client.light.DynamicLights;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Entities look their light up on their own: they need the dynamic lights too. */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin<T extends Entity> {

	/** One's own shots are seen leaving one's own weapon. */
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;F)V", at = @At("TAIL"))
	private void mcu$leaveTheWeapon(T entity, EntityRenderState state, float partialTick, CallbackInfo ci) {
		Vec3 stray = OwnWeapons.stray(entity, partialTick);
		state.x += stray.x;
		state.y += stray.y;
		state.z += stray.z;
		if (state.outlineColor != 0 && InfraredScan.isPrey(entity)) state.outlineColor = InfraredScan.PREY;
	}

	@Inject(method = "getPackedLightCoords", at = @At("RETURN"), cancellable = true)
	private void mcu$dynamicLight(T entity, float partialTick, CallbackInfoReturnable<Integer> cir) {
		int coords = cir.getReturnValueI();
		int lit = DynamicLights.apply(coords, BlockPos.containing(entity.getLightProbePosition(partialTick)));
		if (lit != coords) cir.setReturnValue(lit);
	}
}
