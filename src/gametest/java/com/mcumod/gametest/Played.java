package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.config.ClientSettings;
import com.mcumod.core.McuConfig;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;

/**
 * What is being played. {@code MCU_SHOWCASE=shield} with {@code MCU_PART} is one scene, {@code MCU_SHOWCASE=guard:wear,ship,iron} plays several in
 * one start of the game, each in worlds of its own. Between two, everything the game keeps from one world to the next is put back as it was: a
 * scene cannot tell whether it is the first. One that leaves something that cannot be put back is marked "alone" in tools/scenes/list.txt.
 */
final class Played {

	private static final Path GAME = FabricLoader.getInstance().getGameDir();
	private static String scene = System.getenv("MCU_SHOWCASE"), part = System.getenv("MCU_PART");

	private Played() {
	}

	static String scene() {
		return scene;
	}

	/** Which part of it, null if nobody said anything. */
	static String part() {
		return part;
	}

	static String part(String otherwise) {
		return part == null ? otherwise : part;
	}

	/** The marks are what tools/scenes/scenes.py cuts the log at. */
	static void all(ClientGameTestContext ctx, Runnable play) {
		wakeFlywheel();
		List<String> asked = scene == null || !scene.contains(",") && !scene.contains(":") ? List.of() : Arrays.stream(scene.split(",")).filter(s -> !s.isEmpty()).toList();
		if (asked.isEmpty()) {
			Rough.begin(part == null || part.isEmpty() ? String.valueOf(scene) : scene + ":" + part);
			play.run();
			return;
		}
		for (int i = 0; i < asked.size(); i++) {
			String one = asked.get(i);
			if (i > 0) putBack(ctx);
			String[] words = one.split(":", 2);
			scene = words[0];
			part = words.length > 1 ? words[1] : "";
			McuMod.LOGGER.info("[scene] begin {}", one);
			Rough.begin(one);
			play.run();
			List<String> kept = ctx.computeOnClient(mc -> OldWorldScenes.seen());
			if (!kept.isEmpty()) McuMod.LOGGER.info("[check] note: the game still keeps something of the world it left: {}", kept);
			keepPictures(one);
			McuMod.LOGGER.info("[scene] end {}", one);
		}
	}

	/**
	 * Create draws with workers that Flywheel makes when it first needs them, at the latest as the game closes. It then stops them at once, and waits
	 * for ever for one that was just about to sleep: here they have been asleep for long by then.
	 */
	private static void wakeFlywheel() {
		if (!FabricLoader.getInstance().isModLoaded("create")) return;
		try {
			Class.forName("com.zurrtum.create.client.flywheel.impl.task.FlwTaskExecutor").getMethod("get").invoke(null);
		} catch (ReflectiveOperationException e) {
			McuMod.LOGGER.info("[check] note: the workers of Flywheel are not where they were, {}", e.toString());
		}
	}

	private static void putBack(ClientGameTestContext ctx) {
		// What the test framework itself does between two tests.
		ctx.restoreDefaultGameOptions();
		ctx.getInput().resizeWindow(854, 480);
		ctx.runOnClient(mc -> {
			for (KeyMapping key : mc.options.keyMappings) {
				key.setDown(false);
				key.setKey(key.getDefaultKey());
			}
			KeyMapping.resetMapping();
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			forgetSettings();
			McuConfig.setStartingPower(McuConfig.NONE);
			Silence.forget();
		});
		String english = "en_us";
		if (ctx.computeOnClient(mc -> mc.getLanguageManager().getSelected()).equals(english)) {
			ctx.runOnClient(mc -> mc.getLanguageManager().onResourceManagerReload(mc.getResourceManager()));
		} else {
			var loading = ctx.computeOnClient(mc -> {
				mc.getLanguageManager().setSelected(english);
				return mc.reloadResourcePacks();
			});
			ctx.waitFor(mc -> loading.isDone() && mc.gui.overlay() == null, 1200);
		}
		ctx.waitTicks(2);
	}

	/** The settings of the player are those of a game that starts for the first time. */
	private static void forgetSettings() {
		try {
			Files.deleteIfExists(FabricLoader.getInstance().getConfigDir().resolve("mcu-client.json"));
			Field current = ClientSettings.class.getDeclaredField("current");
			current.setAccessible(true);
			current.set(null, null);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Into a folder of its own: two scenes may give the same name to a picture. */
	private static void keepPictures(String one) {
		Path all = GAME.resolve("screenshots"), its = all.resolve(one.replace(':', '_'));
		if (!Files.isDirectory(all)) return;
		try (Stream<Path> pictures = Files.list(all)) {
			for (Path picture : pictures.filter(p -> p.toString().endsWith(".png")).toList()) {
				Files.createDirectories(its);
				Files.move(picture, its.resolve(picture.getFileName()));
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
