package com.mcumod.client.mixin;

import com.mcumod.client.render.ultron.RisingView;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The town under one's feet shakes and tilts. Only the picture does: where one looks and aims stays the same. */
@Mixin(Camera.class)
public abstract class RisingCameraMixin {

	@Shadow
	private Vec3 position;

	@Shadow
	@Final
	private Quaternionf rotation;

	@Shadow
	public abstract float xRot();

	@Shadow
	public abstract float yRot();

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;alignWithEntity(F)V", shift = At.Shift.AFTER))
	private void mcu$rise(DeltaTracker delta, CallbackInfo ci) {
		float[] by = RisingView.shake(Minecraft.getInstance(), position);
		if (by == null) return;
		setRotation(yRot() + by[0], xRot() + by[1]);
		rotation.rotateZ((float) Math.toRadians(by[2]));
	}
}
