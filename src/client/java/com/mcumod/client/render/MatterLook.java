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
import net.minecraft.util.LightCoordsUtil;

/**
 * How something that moves over a body looks where there is not enough of it: a few holes with a dark edge, through which something else
 * is seen first, then the body. It is given its pictures and its masks ({@link MatterMask}) and knows nothing else of what it draws. At
 * rest all of it is still. Along the edges, what it is made of is only seen while some comes or goes. Nothing is sent to the graphics
 * card in the middle of a frame, and the game draws it all with its own shaders.
 *
 * <p>The masks may be several times as high as the pictures of what covers: these are then repeated downwards, so that limbs that look
 * the same have holes of their own.
 */
public final class MatterLook {

	/**
	 * What it is made of.
	 *
	 * @param settled     what covers the body
	 * @param lights      of what covers the body
	 * @param under       what is seen first through the holes; as high as the masks
	 * @param underLights what is lit in it
	 * @param crawls      what is seen along the edges as it moves, always lit
	 * @param wave        first mask: when each pixel is reached, as it spreads
	 * @param holes       second mask: how much of its part has to be covered for each pixel to be
	 * @param rim         the same, one pixel further: the edge of the holes
	 * @param speed       of what crawls, in radians a tick
	 */
	public record Source(Identifier settled, Identifier lights, Identifier under, Identifier underLights, Identifier crawls, Identifier wave,
			Identifier holes, Identifier rim, float speed) {
	}

	/** One of the two shapes it is drawn on. */
	@FunctionalInterface
	public interface Shape {
		/** @param order over whatever has a smaller one, at the same place */
		void draw(int order, RenderType type, int light, int colour, int outline);
	}

	/** What is on the edge is the same thing, in its own shadow. */
	private static final int DARK = 0x464646, PLAIN = 0xFFFFFF;

	private final RenderType settled, rim, lights, under, underRim, underLights, crawls;
	/** While it spreads, for each level. */
	private final RenderType[] spreads = new RenderType[MatterMask.LEVELS + 1], underSpreads = new RenderType[MatterMask.LEVELS + 1], crawlsAhead = new RenderType[MatterMask.LEVELS + 1];
	private final float speed;

	private MatterLook(String name, Source source, NativeImage wave, NativeImage holes, NativeImage lit, NativeImage body, NativeImage swarm) {
		speed = source.speed;
		int width = holes.getWidth(), height = holes.getHeight();
		Identifier covering = repeated(name + "_body", body, height * body.getWidth() / width), made = repeated(name + "_crawls", swarm, height * swarm.getWidth() / width);
		settled = RenderTypes.entityCutoutDissolve(covering, source.holes);
		rim = RenderTypes.entityCutoutDissolve(covering, source.rim);
		lights = RenderTypes.entityCutoutDissolve(repeated(name + "_lights", lit, height * lit.getWidth() / width), source.holes);
		under = RenderTypes.entityCutoutDissolve(source.under, source.holes);
		underRim = RenderTypes.entityCutoutDissolve(source.under, source.rim);
		underLights = RenderTypes.entityCutoutDissolve(source.underLights, source.holes);
		crawls = RenderTypes.entityCutoutDissolve(made, source.holes);
		int fine = width / wave.getWidth();
		for (int level = 0; level <= MatterMask.LEVELS; level++) {
			float cover = level / (float) MatterMask.LEVELS;
			Identifier over = made(name + "_wave_" + level, wave.getWidth(), height / fine, (x, y) -> both(wave, holes, x, y, fine, cover));
			spreads[level] = RenderTypes.entityCutoutDissolve(covering, over);
			crawlsAhead[level] = RenderTypes.entityCutoutDissolve(made, over);
			underSpreads[level] = RenderTypes.entityCutoutDissolve(source.under, made(name + "_wave_under_" + level, wave.getWidth(), height / fine, (x, y) -> both(wave, holes, x, y, fine, MatterMask.under(cover))));
		}
	}

	private static int both(NativeImage wave, NativeImage holes, int x, int y, int fine, float cover) {
		return MatterMask.both(wave.getPixel(x, y % wave.getHeight()) >>> 24, holes.getPixel(x * fine, y * fine) >>> 24, cover) << 24 | PLAIN;
	}

	/** Called as the resources are read. Null when any of it is missing: it is then drawn whole. */
	public static MatterLook of(ResourceManager resources, String name, Source source) {
		try (NativeImage wave = read(resources, source.wave); NativeImage holes = read(resources, source.holes); NativeImage lit = read(resources, source.lights);
				NativeImage body = read(resources, source.settled); NativeImage swarm = read(resources, source.crawls)) {
			for (Identifier other : new Identifier[]{source.rim, source.under, source.underLights}) if (resources.getResource(other).isEmpty()) throw new IOException(other + " is missing");
			if (holes.getWidth() % wave.getWidth() == 0 && fits(wave, holes) && fits(lit, holes) && fits(body, holes) && fits(swarm, holes)) return new MatterLook(name, source, wave, holes, lit, body, swarm);
			McuMod.LOGGER.warn("The masks of {} do not go with its pictures: it is drawn without holes", name);
		} catch (IOException e) {
			McuMod.LOGGER.warn("No masks for {}: it is drawn without holes", name, e);
		}
		return null;
	}

	/** Whether it goes a whole number of times down the masks, once as wide as they are. */
	private static boolean fits(NativeImage picture, NativeImage mask) {
		return mask.getHeight() * picture.getWidth() % (mask.getWidth() * picture.getHeight()) == 0;
	}

	private static NativeImage read(ResourceManager resources, Identifier id) throws IOException {
		try (InputStream in = resources.open(id)) {
			return NativeImage.read(in);
		}
	}

	private static Identifier repeated(String name, NativeImage image, int height) {
		return made(name, image.getWidth(), height, (x, y) -> image.getPixel(x, y % image.getHeight()));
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

	/**
	 * Draws a part that has holes.
	 *
	 * @param over   the shape of what covers it
	 * @param below  that of what is under it, closer to the body
	 * @param spread how far the wave has gone, 1 once it is all there
	 * @param cover  how much of it there is, less than 1
	 * @param stirs  how much of it comes or goes just then, exactly 0 at rest
	 */
	public void draw(Shape over, Shape below, float spread, float cover, float stirs, float ticks, int light, int outline) {
		if (spread < 1f) {
			int level = MatterMask.level(cover), behind = MatterMask.reach(spread * 1.12f - 0.12f);
			below.draw(0, underSpreads[level], light, behind, 0);
			over.draw(0, crawlsAhead[level], LightCoordsUtil.FULL_BRIGHT, MatterMask.reach(spread), 0);
			over.draw(1, spreads[level], light, behind, outline);
			return;
		}
		float shown = MatterMask.under(cover);
		below.draw(0, underRim, light, MatterMask.share(shown, DARK), 0);
		below.draw(1, under, light, MatterMask.share(shown, PLAIN), 0);
		below.draw(2, underLights, LightCoordsUtil.FULL_BRIGHT, MatterMask.share(shown, PLAIN), 0);
		over.draw(0, rim, light, MatterMask.share(cover, DARK), 0);
		if (stirs > 0f) over.draw(1, crawls, LightCoordsUtil.FULL_BRIGHT, MatterMask.share(MatterMask.crawling(cover, stirs, ticks, speed), PLAIN), 0);
		over.draw(2, settled, light, MatterMask.share(cover, PLAIN), outline);
		over.draw(3, lights, LightCoordsUtil.FULL_BRIGHT, MatterMask.share(cover, PLAIN), 0);
	}
}
