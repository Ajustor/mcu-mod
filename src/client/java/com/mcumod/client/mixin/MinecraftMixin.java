package com.mcumod.client.mixin;

import com.mcumod.client.fx.InfraredScan;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Outlines what the infrared scan finds. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {

	@Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
	private void mcu$infrared(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (InfraredScan.shows(entity)) cir.setReturnValue(true);
	}
}
