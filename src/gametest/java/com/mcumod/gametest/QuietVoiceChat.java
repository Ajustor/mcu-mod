package com.mcumod.gametest;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

/**
 * No test ever opens the microphone. Along with Simple Voice Chat, muting it is not enough: it still opens the device, once
 * connected. So its own setting keeps it from starting in the worlds of the tests: nothing to connect to, hence no microphone and
 * no voice. Written before any mod starts, in the folder of the test game alone; if it cannot be, the game does not start.
 */
public final class QuietVoiceChat implements PreLaunchEntrypoint {

	private static final String SETTING = "run_local_server";

	@Override
	public void onPreLaunch() {
		if (!FabricLoader.getInstance().isModLoaded("voicechat")) return;
		try {
			Files.createDirectories(file().getParent());
			Properties settings = read();
			settings.setProperty(SETTING, "false");
			try (OutputStream out = Files.newOutputStream(file())) {
				settings.store(out, null);
			}
		} catch (IOException e) {
			throw new UncheckedIOException("Simple Voice Chat could open the microphone", e);
		}
	}

	/** Still set, now that it has read its settings and written them again, and none of its threads there. */
	static boolean quiet() {
		try {
			return "false".equals(read().getProperty(SETTING))
					&& Thread.getAllStackTraces().keySet().stream().noneMatch(thread -> thread.getName().equals("MicrophoneThread") || thread.getName().equals("VoiceChatConnectionThread"));
		} catch (IOException e) {
			return false;
		}
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("voicechat/voicechat-client.properties");
	}

	private static Properties read() throws IOException {
		Properties settings = new Properties();
		if (Files.exists(file())) try (InputStream in = Files.newInputStream(file())) {
			settings.load(in);
		}
		return settings;
	}
}
