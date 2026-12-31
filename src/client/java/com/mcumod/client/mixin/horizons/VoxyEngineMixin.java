package com.mcumod.client.mixin.horizons;

import com.mcumod.client.render.energy.VoxyVeil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

/** What is hidden in a world is kept with what Voxy keeps of that world, and goes with it. */
@Pseudo
@Mixin(targets = "me.cortex.voxy.common.world.WorldEngine", remap = false)
public class VoxyEngineMixin implements VoxyVeil.Engine {

	@Unique
	private final VoxyVeil.State mcu$veil = new VoxyVeil.State();

	@Override
	public VoxyVeil.State mcu$veil() {
		return mcu$veil;
	}
}
