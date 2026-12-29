package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.joml.Vector2i;

/**
 * One picture a tick, numbered, in a folder of its own among the screenshots: tools/work/gifs.sh makes a GIF of it that plays as fast as the
 * game does. The game waits while a picture is drawn and never for it to be written, so that nothing of the movement is missed. Only with
 * MCU_GIF=1: without it, the same ticks go by and nothing is drawn.
 */
final class Film {

	private static final boolean ON = "1".equals(System.getenv("MCU_GIF"));
	private static final int WIDTH = 1280, HEIGHT = 720;

	private final ClientGameTestContext ctx;
	private final Path folder;
	private final Vector2i window;
	private final List<CompletableFuture<Void>> pictures = new ArrayList<>();

	private Film(ClientGameTestContext ctx, String name) {
		this.ctx = ctx;
		folder = FabricLoader.getInstance().getGameDir().resolve("screenshots").resolve("film_" + name);
		window = ctx.computeOnClient(mc -> new Vector2i(mc.getWindow().getWidth(), mc.getWindow().getHeight()));
	}

	/** The camera must be in place. */
	static Film start(ClientGameTestContext ctx, String name) {
		Film film = new Film(ctx, name);
		if (ON) {
			try {
				Files.createDirectories(film.folder);
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
			film.resize(WIDTH, HEIGHT);
		}
		return film;
	}

	Film roll(int ticks) {
		for (int i = 0; i < ticks; i++) {
			ctx.waitTicks(1);
			if (ON) picture();
		}
		return this;
	}

	/** Until then, or for so many ticks. */
	Film until(int limit, BooleanSupplier then) {
		for (int i = 0; i < limit && !then.getAsBoolean(); i++) roll(1);
		return this;
	}

	void stop() {
		if (!ON) return;
		while (!pictures.stream().allMatch(CompletableFuture::isDone)) ctx.waitTicks(1);
		pictures.forEach(CompletableFuture::join);
		resize(window.x, window.y);
		McuMod.LOGGER.info("[film] {} pictures in {}", pictures.size(), folder.getFileName());
	}

	private void resize(int width, int height) {
		ctx.runOnClient(mc -> {
			mc.getWindow().setWidth(width);
			mc.getWindow().setHeight(height);
			mc.gameRenderer.resize(width, height);
			mc.resizeGui();
		});
	}

	private void picture() {
		Path file = folder.resolve("%04d.png".formatted(pictures.size()));
		pictures.add(ctx.computeOnClient(mc -> draw(mc, file)));
	}

	private static CompletableFuture<Void> draw(Minecraft mc, Path file) {
		mc.gameRenderer.update(DeltaTracker.ONE);
		mc.gameRenderer.extract(DeltaTracker.ONE, true);
		mc.gameRenderer.render();
		RenderSystem.getDevice().createCommandEncoder().submit();
		CompletableFuture<NativeImage> drawn = new CompletableFuture<>();
		Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), drawn::complete);
		return drawn.thenAcceptAsync(image -> {
			try (image) {
				image.writeToFile(file);
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		});
	}
}
