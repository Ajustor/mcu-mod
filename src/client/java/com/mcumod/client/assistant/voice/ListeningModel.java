package com.mcumod.client.assistant.voice;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * What it takes to understand a language: the small models of Vosk, fetched once into {@code mcu/voice/<language>} of the game
 * folder, and only when the player asks. This is the one thing that ever goes through the network, and only that way.
 */
public enum ListeningModel {

	FRENCH("fr", "vosk-model-small-fr-0.22", 42, "cabf6180e177eb9b3a9a9d43a437bd5e549f3a7d09525e5d69a3fed787be12ad"),
	ENGLISH("en", "vosk-model-small-en-us-0.15", 41, "30f26242c4eb449f948e42cb302dd7a686cb29a3423a8367f99ff41780942498");

	/** Not fetching. */
	public static final float IDLE = -1;
	/** Unpacked, both are under 80. */
	private static final long LARGEST = 400L << 20;
	private static final Logger LOGGER = LoggerFactory.getLogger("mcu");

	/** Where they are kept; the test scenes look elsewhere. */
	public static volatile Path folder = FabricLoader.getInstance().getGameDir().resolve("mcu").resolve("voice");

	public final String language;
	/** Of the file to fetch, in millions of bytes. */
	public final int size;
	private final String name, sha256;
	private volatile float progress = IDLE;
	private volatile boolean failed;

	ListeningModel(String language, String name, int size, String sha256) {
		this.language = language;
		this.name = name;
		this.size = size;
		this.sha256 = sha256;
	}

	public static ListeningModel of(boolean french) {
		return french ? FRENCH : ENGLISH;
	}

	/** Null if it is not there. */
	public Path installed() {
		Path at = folder.resolve(language).resolve(name);
		return Files.isDirectory(at.resolve("am")) && Files.isDirectory(at.resolve("conf")) && Files.isDirectory(at.resolve("graph")) ? at : null;
	}

	/** Between 0 and 1, or {@link #IDLE}. */
	public float progress() {
		return progress;
	}

	public boolean failed() {
		return failed;
	}

	public synchronized void fetch() {
		if (progress != IDLE || installed() != null) return;
		progress = 0;
		failed = false;
		Thread.ofPlatform().daemon().name("MCU listening model").start(() -> {
			Path at = folder.resolve(language), zip = at.resolve("model.zip.part"), half = at.resolve("unpacking");
			try {
				delete(half);
				Files.createDirectories(half);
				download(zip);
				unpack(zip, half);
				// Only whole ones are ever seen by the rest.
				try {
					Files.move(half.resolve(name), at.resolve(name), StandardCopyOption.ATOMIC_MOVE);
				} catch (AtomicMoveNotSupportedException e) {
					Files.move(half.resolve(name), at.resolve(name));
				}
			} catch (IOException | RuntimeException e) {
				failed = true;
				LOGGER.error("The listening model {} could not be fetched", name, e);
			} catch (InterruptedException e) {
				failed = true;
			} finally {
				try {
					Files.deleteIfExists(zip);
					delete(half);
				} catch (IOException e) {
					LOGGER.warn("Left behind: {}", at, e);
				}
				progress = IDLE;
			}
		});
	}

	private void download(Path zip) throws IOException, InterruptedException {
		MessageDigest digest;
		try {
			digest = MessageDigest.getInstance("SHA-256");
		} catch (NoSuchAlgorithmException e) {
			throw new IOException(e);
		}
		try (HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(20)).build()) {
			HttpResponse<InputStream> response = client.send(HttpRequest.newBuilder(URI.create("https://alphacephei.com/vosk/models/" + name + ".zip")).build(),
					HttpResponse.BodyHandlers.ofInputStream());
			try (InputStream in = response.body(); var out = Files.newOutputStream(zip)) {
				if (response.statusCode() != 200) throw new IOException("HTTP " + response.statusCode());
				byte[] buffer = new byte[64 * 1024];
				long read = 0;
				for (int n; (n = in.read(buffer)) > 0; ) {
					out.write(buffer, 0, n);
					digest.update(buffer, 0, n);
					progress = Math.min(0.95f, 0.95f * (read += n) / (size * 1_000_000f));
				}
			}
		}
		if (!HexFormat.of().formatHex(digest.digest()).equals(sha256)) throw new IOException("Not the file that was expected");
	}

	private static void unpack(Path zip, Path into) throws IOException {
		Path root = into.toAbsolutePath().normalize();
		long total = 0;
		try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zip))) {
			for (ZipEntry entry; (entry = in.getNextEntry()) != null; ) {
				Path out = root.resolve(entry.getName()).normalize();
				if (!out.startsWith(root)) throw new IOException("Bad entry: " + entry.getName());
				if (entry.isDirectory()) {
					Files.createDirectories(out);
					continue;
				}
				Files.createDirectories(out.getParent());
				if ((total += Files.copy(in, out)) > LARGEST) throw new IOException("Far too big");
			}
		}
	}

	private static void delete(Path at) throws IOException {
		if (!Files.exists(at)) return;
		List<Path> all;
		try (Stream<Path> walk = Files.walk(at)) {
			all = walk.sorted(Comparator.reverseOrder()).toList();
		}
		for (Path one : all) Files.delete(one);
	}
}
