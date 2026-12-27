package com.mcumod.client.mixin;

import com.mcumod.client.render.energy.DomeVeil;
import com.mcumod.client.render.portal.ForeignWorlds;
import java.util.Map;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Particles all live around the player: those of a world seen through a portal would show up in the wrong place. */
@Mixin(ParticleEngine.class)
public class ParticleEngineMixin {

	@Shadow
	@Final
	private Map<ParticleRenderType, ParticleGroup<?>> particles;
	/** The {@link DomeVeil#version} whose particles were looked through. */
	@Unique
	private int mcu$veil;

	@Inject(method = "add", at = @At("HEAD"), cancellable = true)
	private void mcu$notHere(Particle particle, CallbackInfo ci) {
		if (ForeignWorlds.isActing() || DomeVeil.hides(particle.getBoundingBox().minX, particle.getBoundingBox().minY, particle.getBoundingBox().minZ)) ci.cancel();
	}

	/** A dome closes over a place, or the player walks out of it: what was in the air there goes at once. */
	@Inject(method = "tick", at = @At("HEAD"))
	private void mcu$leftOver(CallbackInfo ci) {
		if (mcu$veil == DomeVeil.version()) return;
		mcu$veil = DomeVeil.version();
		for (ParticleGroup<?> group : particles.values()) for (Particle particle : ((ParticleGroupAccessor) group).mcu$particles()) {
			AABB box = particle.getBoundingBox();
			if (DomeVeil.isLeftOver(box.minX, box.minY, box.minZ)) particle.remove();
		}
	}

	@Inject(method = "createTrackingEmitter*", at = @At("HEAD"), cancellable = true)
	private void mcu$noEmitter(CallbackInfo ci) {
		if (ForeignWorlds.isActing()) ci.cancel();
	}
}
