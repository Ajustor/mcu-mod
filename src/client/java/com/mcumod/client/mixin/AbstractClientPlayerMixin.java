package com.mcumod.client.mixin;

import com.mcumod.phases.phase2.synth.Disguise;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.component.ResolvableProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vision in the looks of somebody: their skin, with its own arms and its own cape. */
@Mixin(AbstractClientPlayer.class)
public class AbstractClientPlayerMixin {

	@Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
	private void mcu$disguise(CallbackInfoReturnable<PlayerSkin> cir) {
		ResolvableProfile worn = Disguise.of((AbstractClientPlayer) (Object) this);
		if (worn != null) cir.setReturnValue(Minecraft.getInstance().playerSkinRenderCache().getOrDefault(worn).playerSkin());
	}
}
