package com.mcumod.client.mixin;

import com.mcumod.client.render.energy.DomeVeil;
import com.mcumod.client.render.portal.ForeignWorlds;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Particles all live around the player: those of a world seen through a portal would show up in the wrong place. */
@Mixin(ParticleEngine.class)
public class ParticleEngineMixin {

	@Inject(method = "add", at = @At("HEAD"), cancellable = true)
	private void mcu$notHere(Particle particle, CallbackInfo ci) {
		if (ForeignWorlds.isActing() || DomeVeil.hides(particle.getBoundingBox().minX, particle.getBoundingBox().minY, particle.getBoundingBox().minZ)) ci.cancel();
	}

	@Inject(method = "createTrackingEmitter*", at = @At("HEAD"), cancellable = true)
	private void mcu$noEmitter(CallbackInfo ci) {
		if (ForeignWorlds.isActing()) ci.cancel();
	}
}
