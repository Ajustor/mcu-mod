package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.function.IntBinaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * How something that moves over a body looks where there is not enough of it: full of holes, with what crawls along their edges. It is
 * given two masks ({@link MatterMask}), a texture and a speed, and knows nothing else of what it draws. The masks are put together once
 * and for all when the resources are read, one for each level: nothing is sent to the graphics card in the middle of a frame, and the
 * game draws it all with its own shaders.
 */
public final class MatterLook {

	/** Lights are bigger pictures, and small ones on the body: they follow the holes by bigger steps. */
	private static final int LIT_EVERY = 4;

	/**
	 * What it is made of.
	 *
	 * @param settled what covers the body
	 * @param crawls  what is seen on the edge of the holes, always lit
	 * @param lights  of what covers the body
	 * @param wave    first mask: when each pixel is reached, as it spreads
	 * @param holes   second mask: how much of its part has to be covered for each pixel to be
	 * @param speed   of what crawls, in radians a tick
	 */
	public record Source(Identifier settled, Identifier crawls, Identifier lights, Identifier wave, Identifier holes, float speed) {
	}

	private final RenderType[] settled = new RenderType[MatterMask.LEVELS + 1], crawls = new RenderType[MatterMask.LEVELS + 1];
	private final RenderType[] lights = new RenderType[MatterMask.LEVELS / LIT_EVERY + 1];
	private final float speed;

	private MatterLook(String name, Source source, NativeImage wave, NativeImage holes, NativeImage lit, NativeImage body) {
		speed = source.speed;
		int size = body.getWidth() / holes.getWidth();
		for (int level = 0; level <= MatterMask.LEVELS; level++) {
			int at = level;
			Identifier mask = level == MatterMask.LEVELS ? source.wave : made(name + "_mask_" + level, wave.getWidth(), wave.getHeight(),
					(x, y) -> (isClear(body, x, y, size) ? MatterMask.NEVER : MatterMask.both(wave.getPixel(x, y) >>> 24, holes.getPixel(x, y) >>> 24, at)) << 24 | 0xFFFFFF);
			settled[level] = RenderTypes.entityCutoutDissolve(source.settled, mask);
			crawls[level] = RenderTypes.entityCutoutDissolve(source.crawls, mask);
		}
		int fine = lit.getWidth() / holes.getWidth();
		for (int step = 0; step < lights.length; step++) {
			int at = step * LIT_EVERY;
			lights[step] = RenderTypes.entityTranslucentEmissive(at == MatterMask.LEVELS ? source.lights : made(name + "_lights_" + step, lit.getWidth(), lit.getHeight(),
					(x, y) -> MatterMask.isBare(holes.getPixel(x / fine, y / fine) >>> 24, at) ? 0 : lit.getPixel(x, y)));
		}
	}

	/** Nothing ever covers the body there, whatever its shape says: nothing has to crawl there either. */
	private static boolean isClear(NativeImage body, int x, int y, int size) {
		for (int i = 0; i < size * size; i++) if (body.getPixel(x * size + i % size, y * size + i / size) >>> 24 != 0) return false;
		return true;
	}

	/** Called as the resources are read. Null when any of it is missing: it is then drawn whole. */
	public static MatterLook of(ResourceManager resources, String name, Source source) {
		try (NativeImage wave = read(resources, source.wave); NativeImage holes = read(resources, source.holes); NativeImage lit = read(resources, source.lights);
				NativeImage body = read(resources, source.settled)) {
			if (wave.getWidth() == holes.getWidth() && wave.getHeight() == holes.getHeight() && fits(lit, holes) && fits(body, holes)) return new MatterLook(name, source, wave, holes, lit, body);
			McuMod.LOGGER.warn("The masks of {} are not of the same size: it is drawn without holes", name);
		} catch (IOException e) {
			McuMod.LOGGER.warn("No masks for {}: it is drawn without holes", name, e);
		}
		return null;
	}

	private static boolean fits(NativeImage fine, NativeImage mask) {
		return fine.getWidth() % mask.getWidth() == 0 && fine.getHeight() == mask.getHeight() * (fine.getWidth() / mask.getWidth());
	}

	private static NativeImage read(ResourceManager resources, Identifier id) throws IOException {
		try (InputStream in = resources.open(id)) {
			return NativeImage.read(in);
		}
	}

	private static Identifier made(String name, int width, int height, IntBinaryOperator colour) {
		Identifier id = McuMod.id("dynamic/matter/" + name);
		NativeImage image = new NativeImage(width, height, false);
		for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) image.setPixel(x, y, colour.applyAsInt(x, y));
		// One of an earlier reading of the resources is closed by the manager.
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, image));
		image.close(); // the card has it, and nothing will change in it
		return id;
	}

	/** Drawn first and always lit: a little more than what has settled. */
	public RenderType crawls(float cover, float ticks) {
		return crawls[MatterMask.crawling(MatterMask.level(cover), ticks, speed)];
	}

	public RenderType settled(float cover) {
		return settled[MatterMask.level(cover)];
	}

	/** Never over a hole: rather a little less of them. */
	public RenderType lights(float cover) {
		return lights[MatterMask.level(cover) / LIT_EVERY];
	}
}
