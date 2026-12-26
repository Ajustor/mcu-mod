package com.mcumod.client.assistant.voice;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The speech of the computer itself: Windows, macOS ({@code say}) or Linux ({@code espeak-ng}). It writes a sound file, which is
 * read back. The text always goes through a file, never through the command line: nothing that is said can become a command.
 * Slow: never on the thread of the game.
 */
public interface SpeechEngine extends AutoCloseable {

	Logger LOGGER = LoggerFactory.getLogger("mcu");

	List<OsVoice> voices();

	/** As a WAV file. */
	byte[] synthesize(String text, OsVoice voice, OsVoice.Style style) throws IOException;

	@Override
	default void close() {
	}

	/** Null when this computer has none, or no voice in it. */
	static SpeechEngine detect() {
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		SpeechEngine engine = null;
		try {
			engine = os.contains("win") ? WindowsSpeech.start() : os.contains("mac") ? CommandSpeech.mac() : CommandSpeech.linux();
		} catch (IOException | RuntimeException e) {
			LOGGER.debug("No speech", e);
		}
		if (engine != null && engine.voices().isEmpty()) {
			engine.close();
			engine = null;
		}
		LOGGER.info("Assistant: {}", engine == null ? "no voice on this computer, the answers are only written" : engine.voices().size() + " voices found");
		return engine;
	}

	/** Runs a command to its end and returns what it wrote. */
	static String run(List<String> command, long seconds) throws IOException {
		Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
		process.getOutputStream().close();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		Thread reader = Thread.ofVirtual().start(() -> {
			try (InputStream in = process.getInputStream()) {
				in.transferTo(out);
			} catch (IOException ignored) {
				// It was stopped.
			}
		});
		try {
			if (!process.waitFor(seconds, TimeUnit.SECONDS)) throw new IOException(command.getFirst() + " does not answer");
			reader.join(1000);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException("interrupted", e);
		} finally {
			process.destroyForcibly();
		}
		if (process.exitValue() != 0) throw new IOException(command.getFirst() + " failed (" + process.exitValue() + ")");
		return out.toString(StandardCharsets.UTF_8);
	}

	/** What an engine does with the two files it is given. */
	interface Writing {
		void write(Path text, Path sound) throws IOException;
	}

	/** Two files for one sentence, gone as soon as they have been used. */
	static byte[] throughFiles(String text, Writing writing) throws IOException {
		Path in = Files.createTempFile("mcu-voice", ".txt"), out = Files.createTempFile("mcu-voice", ".wav");
		try {
			Files.writeString(in, text, StandardCharsets.UTF_8);
			writing.write(in.toAbsolutePath(), out.toAbsolutePath());
			return Files.readAllBytes(out);
		} finally {
			Files.deleteIfExists(in);
			Files.deleteIfExists(out);
		}
	}
}
