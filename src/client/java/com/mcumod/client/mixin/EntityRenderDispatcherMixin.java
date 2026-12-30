package com.mcumod.client.mixin;

import com.mcumod.client.anim.PodStep;
import com.mcumod.client.render.energy.DomeVeil;
import com.mcumod.core.attachment.McuAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Cloaked agents are not drawn at all for others: no floating armour, no name, no shadow. Nor are those under a dome that hides them. */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {

	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private void mcu$stealth(Entity entity, Frustum frustum, double x, double y, double z, float partialTick,
			CallbackInfoReturnable<Boolean> cir) {
		if (entity != Minecraft.getInstance().player && entity.getAttachedOrElse(McuAttachments.STEALTH, false)) cir.setReturnValue(false);
		else if (PodStep.isAround(entity)) cir.setReturnValue(true); // the pod is far from them at first
		else if (entity != Minecraft.getInstance().player && DomeVeil.hides(entity.getX(), entity.getY(), entity.getZ())) cir.setReturnValue(false);
	}
}
