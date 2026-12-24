package com.mcumod.client.mixin;

import com.mcumod.client.render.PlanetSky;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Worlds with the skybox of the End may have a picture of their own instead ({@link PlanetSky}). */
@Mixin(SkyRenderer.class)
public class SkyRendererMixin {

	@Unique
	private Identifier mcu$current;

	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void mcu$whichWorld(ClientLevel level, float partialTick, Camera camera, SkyRenderState state, CallbackInfo ci) {
		((PlanetSky.Holder) state).mcu$setSky(PlanetSky.of(level));
	}

	@Inject(method = "render", at = @At("HEAD"))
	private void mcu$remember(GpuBufferSlice fog, SkyRenderState state, CallbackInfo ci) {
		mcu$current = ((PlanetSky.Holder) state).mcu$sky();
		if (mcu$current != null) PlanetSky.prepare(mcu$current);
	}

	@Inject(method = "renderEndSky", at = @At("HEAD"), cancellable = true)
	private void mcu$ownSky(RenderPass pass, CallbackInfo ci) {
		if (mcu$current == null) return;
		PlanetSky.render(pass, mcu$current);
		ci.cancel();
	}
}
