package com.mcumod.client.mixin;

import com.mcumod.client.render.InfiniteSky;
import com.mcumod.client.render.outriders.DuskSky;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** All that is drawn of the sky and of its light is asked of the camera here: the one place where the day can go out ({@link DuskSky}). */
@Mixin(EnvironmentAttributeProbe.class)
public class EnvironmentAttributeProbeMixin {

	@Inject(method = "getValue", at = @At("RETURN"), cancellable = true)
	private void mcu$dusk(EnvironmentAttribute<?> attribute, float partialTick, CallbackInfoReturnable<Object> ci) {
		Object was = ci.getReturnValue(), now = InfiniteSky.tint(attribute, DuskSky.darken(attribute, was));
		if (now != was) ci.setReturnValue(now);
	}
}
