package com.mcumod.client.mixin.horizons;

import com.mcumod.client.render.PlanetSky;
import com.mcumod.client.render.SpaceView;
import com.mcumod.phases.phase3.space.Space;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Living Horizons lays its ground fog over any world with sky light: the void around our other worlds became a white floor,
 * and so did the Earth seen from above.
 * They are added to those its own settings leave alone. Without that mod, this does nothing.
 */
@Pseudo
@Mixin(targets = "dev.thekryzzz.livinghorizons.client.Exclusions", remap = false)
public class ExclusionsMixin {

	@Inject(method = {"active", "dimension"}, at = @At("HEAD"), cancellable = true)
	private static void mcu$otherWorlds(CallbackInfoReturnable<Boolean> cir) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level != null && (PlanetSky.of(minecraft.level) != null || Space.isSpace(minecraft.level) || SpaceView.hidden() > 0)) cir.setReturnValue(true);
	}
}
