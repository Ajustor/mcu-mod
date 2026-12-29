package com.mcumod.client.mixin;

import com.mcumod.client.fx.InfraredScan;
import com.mcumod.client.input.ThrowClick;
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

/** Outlines what the infrared scan finds, puts back what was set aside before the game leaves a world, and ends a click with the throw it led to. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {

	/** Leaving the game from space: Voxy closes its engine with the rest. */
	@Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V", at = @At("HEAD"))
	private void mcu$wholeAgain(CallbackInfo ci) {
		VoxyBridge.unpark();
	}

	/** Right click is still down from spinning the hammer that has just left: the empty hand opens no door with it. */
	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void mcu$thrown(CallbackInfo ci) {
		if (Minecraft.getInstance().player instanceof LocalPlayer player && ThrowClick.isSpent(player)) ci.cancel();
	}

	@Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
	private void mcu$infrared(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (InfraredScan.shows(entity)) cir.setReturnValue(true);
		// Out of one's body: the way back to it, through any wall.
		LocalPlayer self = Minecraft.getInstance().player;
		if (self != null && self.getAttached(McuAttachments.ASTRAL) instanceof AstralState out && out.body().equals(entity.getUUID())) cir.setReturnValue(true);
	}
}
