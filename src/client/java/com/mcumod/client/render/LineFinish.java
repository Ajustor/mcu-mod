package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.function.IntUnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * What the plates of a suit look like on the production line before they are painted: made out of its own picture the first time it is made
 * somewhere. Only how light it is there is left, in the grey of steel; and the same, out of the furnace.
 *
 * @param hot drawn over the other, as long as it glows
 */
record LineFinish(RenderType bare, RenderType hot) {

	/** Null when there is no such picture: it is painted from the beginning, then. */
	static LineFinish of(String suit) {
		Identifier painted = McuMod.id("textures/entity/suit/" + suit + ".png");
		try (InputStream in = Minecraft.getInstance().getResourceManager().open(painted); NativeImage image = NativeImage.read(in)) {
			return new LineFinish(RenderTypes.entityCutout(made(suit + "_bare", image, LineFinish::steel)), RenderTypes.entityTranslucentEmissive(made(suit + "_hot", image, LineFinish::glowing)));
		} catch (IOException e) {
			McuMod.LOGGER.warn("No bare metal for {}", suit, e);
			return null;
		}
	}

	private static Identifier made(String name, NativeImage from, IntUnaryOperator colour) {
		Identifier id = McuMod.id("dynamic/line/" + name);
		NativeImage image = new NativeImage(from.getWidth(), from.getHeight(), false);
		for (int y = 0; y < from.getHeight(); y++) for (int x = 0; x < from.getWidth(); x++) image.setPixel(x, y, colour.applyAsInt(from.getPixel(x, y)));
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, image));
		image.close(); // the card has it, and nothing will change in it
		return id;
	}

	private static float grey(int argb) {
		return 62f + 0.62f * (0.3f * (argb >> 16 & 0xFF) + 0.59f * (argb >> 8 & 0xFF) + 0.11f * (argb & 0xFF));
	}

	static int steel(int argb) {
		float grey = grey(argb);
		return argb & 0xFF000000 | Math.round(grey * 0.96f) << 16 | Math.round(grey) << 8 | Math.min(255, Math.round(grey * 1.05f));
	}

	static int glowing(int argb) {
		float light = 0.62f + 0.38f * grey(argb) / 200f;
		return argb & 0xFF000000 | Math.min(255, Math.round(255 * light)) << 16 | Math.min(255, Math.round(150 * light)) << 8 | Math.min(255, Math.round(52 * light));
	}
}
