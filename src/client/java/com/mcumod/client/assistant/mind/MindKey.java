package com.mcumod.client.assistant.mind;

import com.mcumod.McuMod;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** The key of a paid model. Apart from the other settings: a folder of settings is handed around with a modpack, this one is nobody else's business. */
public final class MindKey {

	private static String key;

	private MindKey() {
	}

	private static Path file() {
		return FabricLoader.getInstance().getGameDir().resolve("mcu").resolve("assistant").resolve("key.txt");
	}

	/** Empty for none. */
	public static synchronized String get() {
		if (key == null) {
			try {
				key = Files.exists(file()) ? Files.readString(file()).strip() : "";
			} catch (IOException e) {
				McuMod.LOGGER.warn("The key of the assistant cannot be read: {}", e.getClass().getSimpleName());
				key = "";
			}
		}
		return key;
	}

	public static synchronized void set(String value) {
		if (value.strip().equals(get())) return;
		key = value.strip();
		try {
			if (key.isEmpty()) Files.deleteIfExists(file());
			else {
				Files.createDirectories(file().getParent());
				Files.writeString(file(), key + "\n");
			}
		} catch (IOException e) {
			McuMod.LOGGER.warn("The key of the assistant cannot be kept: {}", e.getClass().getSimpleName());
		}
	}
}
