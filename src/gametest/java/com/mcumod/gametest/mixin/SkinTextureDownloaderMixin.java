package com.mcumod.gametest.mixin;

import com.mcumod.gametest.Strangers;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The skin of the one of {@link Strangers}: one of those the game has. */
@Mixin(SkinTextureDownloader.class)
abstract class SkinTextureDownloaderMixin {

	@Inject(method = "downloadSkin", at = @At("HEAD"), cancellable = true)
	private void mcu$strangers(Path kept, String url, CallbackInfoReturnable<NativeImage> cir) throws IOException {
		if (!url.equals(Strangers.SKIN)) return;
		try (InputStream in = Minecraft.getInstance().getResourceManager().open(Identifier.withDefaultNamespace("textures/entity/player/wide/zuri.png"))) {
			cir.setReturnValue(NativeImage.read(in));
		}
	}
}
