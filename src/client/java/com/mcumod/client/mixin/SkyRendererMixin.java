package com.mcumod.client.mixin;

import com.mcumod.client.render.AsteroidSky;
import com.mcumod.client.render.PlanetSky;
import com.mcumod.client.render.SpaceView;
import com.mcumod.client.render.hela.EmberSky;
import com.mcumod.client.render.outriders.DuskSky;
import com.mcumod.phases.phase3.asgard.Asgard;
import com.mcumod.phases.phase3.nidavellir.Nidavellir;
import com.mcumod.phases.phase3.space.Space;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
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
	@Unique
	private Vec3 mcu$space;

	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void mcu$whichWorld(ClientLevel level, float partialTick, Camera camera, SkyRenderState state, CallbackInfo ci) {
		((PlanetSky.Holder) state).mcu$setSky(PlanetSky.of(level));
		((PlanetSky.Holder) state).mcu$setSpace(Space.isSpace(level) || Nidavellir.isNidavellir(level) ? SpaceView.from(level, camera.position()) : null);
	}

	/** The sun, the moon and the stars go out with the day, as in the rain. */
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void mcu$dusk(ClientLevel level, float partialTick, Camera camera, SkyRenderState state, CallbackInfo ci) {
		float dusk = DuskSky.strength();
		if (dusk > 0) state.rainBrightness *= 1 - 0.94f * dusk;
	}

	@Inject(method = "render", at = @At("HEAD"))
	private void mcu$remember(GpuBufferSlice fog, SkyRenderState state, CallbackInfo ci) {
		mcu$current = ((PlanetSky.Holder) state).mcu$sky();
		if (mcu$current != null) PlanetSky.prepare(mcu$current);
		EmberSky.prepare();
		mcu$space = ((PlanetSky.Holder) state).mcu$space();
		if (mcu$space != null) SpaceView.prepare();
		if (mcu$space != null) AsteroidSky.prepare(mcu$space);
	}

	@Inject(method = "renderEndSky", at = @At("HEAD"), cancellable = true)
	private void mcu$ownSky(RenderPass pass, CallbackInfo ci) {
		if (mcu$current == null && mcu$space == null) return;
		if (mcu$current == null) SpaceView.sky(pass, mcu$space);
		else {
			PlanetSky.render(pass, mcu$current);
			if (mcu$current.equals(PlanetSky.of(Asgard.KEY))) EmberSky.render(pass);
			if (mcu$space != null) SpaceView.openSky(pass, mcu$space);
		}
		if (mcu$space != null) AsteroidSky.render(pass);
		ci.cancel();
	}
}
