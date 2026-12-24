package com.mcumod.client.mixin;

import com.mcumod.client.render.PlanetSky;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Remembers which world this sky is over: seen through a portal, it is not the player's. */
@Mixin(SkyRenderState.class)
public class SkyRenderStateMixin implements PlanetSky.Holder {

	@Unique
	private Identifier mcu$sky;

	@Override
	public Identifier mcu$sky() {
		return mcu$sky;
	}

	@Override
	public void mcu$setSky(Identifier sky) {
		mcu$sky = sky;
	}
}
