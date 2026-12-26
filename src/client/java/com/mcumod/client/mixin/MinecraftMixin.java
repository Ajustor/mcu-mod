package com.mcumod.client.mixin;

import com.mcumod.client.fx.InfraredScan;
import com.mcumod.client.render.portal.VoxyBridge;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.phase2.astral.AstralState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Outlines what the infrared scan finds, and puts back what was set aside before the game leaves a world. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {

	/** Leaving the game from space: Voxy closes its engine with the rest. */
	@Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V", at = @At("HEAD"))
	private void mcu$wholeAgain(CallbackInfo ci) {
		VoxyBridge.unpark();
	}

	@Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
	private void mcu$infrared(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (InfraredScan.shows(entity)) cir.setReturnValue(true);
		// Out of one's body: the way back to it, through any wall.
		LocalPlayer self = Minecraft.getInstance().player;
		if (self != null && self.getAttached(McuAttachments.ASTRAL) instanceof AstralState out && out.body().equals(entity.getUUID())) cir.setReturnValue(true);
	}
}
