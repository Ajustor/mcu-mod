package com.mcumod.client.mixin;

import com.mcumod.client.render.portal.PortalCrossing;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In third person the camera may still be on one side of a portal while its player is on the other. */
@Mixin(Camera.class)
public abstract class CameraMixin {

	@Shadow
	private Entity entity;

	@Shadow
	protected abstract void setPosition(Vec3 position);

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;alignWithEntity(F)V", shift = At.Shift.AFTER))
	private void mcu$stayOnTheOtherSide(DeltaTracker delta, CallbackInfo ci) {
		Camera self = (Camera) (Object) this;
		if (!self.isDetached() && PortalCrossing.threshold() != null) {
			setPosition(PortalCrossing.threshold());
			return;
		}
		if (!self.isDetached() || entity == null) return;
		PortalCrossing.Passage passage = PortalCrossing.between(entity.level(),
				entity.getEyePosition(self.getCameraEntityPartialTicks(delta)), self.position());
		if (passage == null) return;
		setPosition(passage.here().map(self.position(), passage.there()));
		setRotation(self.yRot() + passage.here().turn(passage.there()), self.xRot());
	}
}
