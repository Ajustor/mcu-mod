package com.mcumod.client.mixin;

import com.mcumod.phases.phase2.astral.Astral;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.spectator.SpectatorGui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A mind out of its body has no use for the menu of spectators. */
@Mixin(SpectatorGui.class)
public abstract class SpectatorGuiMixin {

	@Inject(method = {"onHotbarSelected", "onHotbarActionKeyPressed"}, at = @At("HEAD"), cancellable = true)
	private void mcu$noMenu(CallbackInfo ci) {
		if (Minecraft.getInstance().player != null && Astral.is(Minecraft.getInstance().player)) ci.cancel();
	}
}
