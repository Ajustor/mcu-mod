package com.mcumod.client.mixin;

import com.mcumod.client.render.DisguisedFaces;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The face of a disguised Vision in the player list. */
@Mixin(PlayerInfo.class)
public class PlayerInfoMixin {

	@Shadow
	@Final
	private GameProfile profile;

	@Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
	private void mcu$disguise(CallbackInfoReturnable<PlayerSkin> cir) {
		PlayerSkin borrowed = DisguisedFaces.of(profile.id());
		if (borrowed != null) cir.setReturnValue(borrowed);
	}
}
