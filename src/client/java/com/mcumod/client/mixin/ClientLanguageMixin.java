package com.mcumod.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mcumod.client.config.ModLanguage;
import java.util.List;
import java.util.Map;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Once the texts of the game are gathered, ours in the language chosen for the mod go over them ({@link ModLanguage}). */
@Mixin(ClientLanguage.class)
abstract class ClientLanguageMixin {

	@Inject(method = "loadFrom", at = @At(value = "INVOKE", target = "Ljava/util/Map;copyOf(Ljava/util/Map;)Ljava/util/Map;"))
	private static void mcu$modLanguage(ResourceManager resources, List<String> languages, boolean rightToLeft, CallbackInfoReturnable<ClientLanguage> cir,
			@Local Map<String, String> texts) {
		ModLanguage.overlay(resources, texts);
	}
}
