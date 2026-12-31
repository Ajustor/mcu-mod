package com.mcumod.client.assistant.voice;

import com.mcumod.assistant.Sound;
import com.mcumod.assistant.Understanding;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Every word a listening model knows: it never hears any other. Vosk does not tell; the list is inside the model, as the table of
 * symbols of its language file (OpenFst format). No Minecraft here.
 */
public final class Dictionary {

	private static final int TABLE = 2125658996, MOST = 5_000_000;

	private static final int NEAREST = 8;

	private final Set<String> words;
	/** Looked for once: there are many words. */
	private final Map<String, String> nearest = new ConcurrentHashMap<>();

	private Dictionary(Set<String> words) {
		this.words = words;
	}

	static Dictionary read(Path model) throws IOException {
		ByteBuffer in = ByteBuffer.wrap(Files.readAllBytes(model.resolve("graph").resolve("Gr.fst"))).order(ByteOrder.LITTLE_ENDIAN);
		// Right after a short header.
		for (int at = 0; at < 4096 && at + 4 < in.limit(); at++) {
			if (in.getInt(at) != TABLE) continue;
			try {
				in.position(at + 4);
				text(in);
				in.getLong();
				long size = in.getLong();
				if (size <= 0 || size > MOST) continue;
				Set<String> words = HashSet.newHashSet((int) size);
				for (long i = 0; i < size; i++) {
					words.add(text(in));
					in.getLong();
				}
				return new Dictionary(words);
			} catch (RuntimeException e) {
				throw new IOException("Unreadable table of words", e);
			}
		}
		throw new IOException("No table of words");
	}

	private static String text(ByteBuffer in) {
		byte[] bytes = new byte[Math.min(in.getInt(), 4096)];
		in.get(bytes);
		return new String(bytes, StandardCharsets.UTF_8);
	}

	public boolean knows(String word) {
		return words.contains(word.toLowerCase(Locale.ROOT));
	}

	/** Every word of it. */
	public boolean knowsAll(String name) {
		List<String> parts = parts(name);
		return !parts.isEmpty() && parts.stream().allMatch(this::knows);
	}

	/** What to listen for so as to hear that word of the name of a player: itself, or one so near that it is taken for it; null if there is none. */
	public String heardAs(String part, boolean french) {
		if (knows(part)) return part;
		String found = nearest.computeIfAbsent((french ? "fr " : "en ") + part, key -> Sound.closest(part, words, NEAREST).stream().filter(word -> Understanding.standsFor(word, part, french)).findFirst().orElse(""));
		return found.isEmpty() ? null : found;
	}

	/** Said nearly the same, in words it knows; null if there is nothing like it. */
	public String closest(String name) {
		StringBuilder out = new StringBuilder();
		for (String part : parts(name)) {
			String best = knows(part) ? part : Sound.closest(part, words, 1).stream().findFirst().orElse(null);
			if (best == null) return null;
			out.append(out.isEmpty() ? "" : " ").append(best);
		}
		return out.isEmpty() ? null : out.toString();
	}

	private static List<String> parts(String name) {
		return Arrays.stream(name.toLowerCase(Locale.ROOT).split("[^\\p{L}']+")).filter(s -> !s.isEmpty()).toList();
	}
}
