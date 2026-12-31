package com.mcumod.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mcumod.client.render.portal.LivePortals;
import com.mcumod.client.render.ShipCrossing;
import com.mcumod.client.render.SpaceCrossing;
import com.mcumod.client.render.portal.PortalCrossing;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Draws what portals show just before the level itself, through exactly the same lens (view bobbing included). */
@Mixin(GameRenderer.class)
public class GameRendererMixin {

	@Unique
	private final Matrix4f mcu$lens = new Matrix4f();

	@Inject(method = "mainRenderTarget", at = @At("HEAD"), cancellable = true)
	private void mcu$drawElsewhere(CallbackInfoReturnable<RenderTarget> cir) {
		RenderTarget target = LivePortals.target();
		if (target != null) cir.setReturnValue(target);
	}

	@Inject(method = "mainCamera", at = @At("HEAD"), cancellable = true)
	private void mcu$otherEye(CallbackInfoReturnable<Camera> cir) {
		if (LivePortals.eye() != null) cir.setReturnValue(LivePortals.eye());
	}

	@Inject(method = {"lightmap", "levelLightmap"}, at = @At("HEAD"), cancellable = true)
	private void mcu$otherLight(CallbackInfoReturnable<GpuTextureView> cir) {
		if (LivePortals.light() != null) cir.setReturnValue(LivePortals.light());
	}

	/** Between the moves of this tick and the placing of the camera: the frame that crosses is already on the other side. */
	@Inject(method = "update", at = @At("HEAD"))
	private void mcu$stepThrough(DeltaTracker delta, CallbackInfo ci) {
		ShipCrossing.beforeCamera();
		SpaceCrossing.beforeCamera();
		PortalCrossing.beforeCamera(delta);
	}

	@WrapOperation(method = "renderLevel", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/ProjectionMatrixBuffer;getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"))
	private GpuBufferSlice mcu$rememberLens(ProjectionMatrixBuffer buffer, Matrix4f projection, Operation<GpuBufferSlice> original) {
		mcu$lens.set(projection);
		return original.call(buffer, projection);
	}

	@WrapOperation(method = "renderLevel", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/LevelRenderer;render(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;ZLnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Lorg/joml/Vector4f;ZZ)V"))
	private void mcu$portalsFirst(LevelRenderer renderer, GraphicsResourceAllocator pool, boolean outline, CameraRenderState camera,
			GpuBufferSlice fog, Vector4f clear, boolean sky, boolean hud, Operation<Void> original) {
		LivePortals.draw(pool, camera, mcu$lens);
		original.call(renderer, pool, outline, camera, fog, clear, sky, hud);
	}
}
