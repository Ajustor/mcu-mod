package com.mcumod.client.assistant.voice;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.sun.jna.Native;
import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Collection;
import org.vosk.LibVosk;
import org.vosk.LogLevel;
import org.vosk.Model;
import org.vosk.Recognizer;

/**
 * Makes words out of sound with Vosk, on this computer alone. It is told which words to expect, which makes a small model far
 * surer of itself; anything else comes out as {@code [unk]}. No Minecraft here, and no microphone.
 */
public final class Ear implements AutoCloseable {

	private final Recognizer recognizer;

	private Ear(Recognizer recognizer) {
		this.recognizer = recognizer;
	}

	/** Takes a second or two and some hundred megabytes. */
	static Model load(Path path) throws IOException {
		LibVosk.setLogLevel(LogLevel.WARNINGS);
		// From the folder of the game when it is in there: whatever that one is called, the rest is plain ASCII.
		Path whole = path.toAbsolutePath(), here = Path.of("").toAbsolutePath();
		String name = (whole.startsWith(here) ? here.relativize(whole) : whole).toString();
		// Windows does not open files by UTF-8 names, unlike the others.
		return new Model(File.separatorChar == '\\' ? name : toNative(name));
	}

	/** @param rate samples a second of what it will be given; expected: null for anything at all */
	static Ear open(Model model, float rate, Collection<String> expected) throws IOException {
		if (expected == null) return new Ear(new Recognizer(model, rate));
		JsonArray words = new JsonArray();
		expected.forEach(words::add);
		words.add("[unk]");
		return new Ear(new Recognizer(model, rate, toNative(words.toString())));
	}

	/** 16 bits, one channel, lowest byte first. What was said, once a sentence is over; null until then. */
	String hear(byte[] sound, int length) {
		return recognizer.acceptWaveForm(sound, length) ? text(recognizer.getResult()) : null;
	}

	/** Nothing is being said: nothing would be lost by giving the rest to another ear. */
	boolean isIdle() {
		return isNothing(recognizer.getPartialResult());
	}

	/** Whether one of these is among what is being said, as far as it is heard. */
	boolean isSaying(Collection<String> names) {
		JsonElement said = JsonParser.parseString(fromNative(recognizer.getPartialResult())).getAsJsonObject().get("partial");
		return said != null && names.stream().anyMatch(name -> (" " + said.getAsString() + " ").contains(" " + name + " "));
	}

	/** Before the first sound, and between two sentences, there is no "partial" in it at all. */
	static boolean isNothing(String partial) {
		JsonElement said = JsonParser.parseString(partial).getAsJsonObject().get("partial");
		return said == null || said.getAsString().isEmpty();
	}

	/** What was being said, over or not. */
	String rest() {
		return text(recognizer.getFinalResult());
	}

	@Override
	public void close() {
		recognizer.close();
	}

	private static String text(String json) {
		return JsonParser.parseString(fromNative(json)).getAsJsonObject().get("text").getAsString();
	}

	/**
	 * Vosk reads and writes UTF-8, but JNA converts strings with the default encoding of the system, Windows-1252 on a French
	 * Windows: accented words arrived mangled and were ignored. This makes a string which JNA turns into the right bytes.
	 */
	private static String toNative(String text) {
		Charset charset = charset();
		return charset.equals(StandardCharsets.UTF_8) ? text : new String(text.getBytes(StandardCharsets.UTF_8), charset);
	}

	private static String fromNative(String text) {
		Charset charset = charset();
		return charset.equals(StandardCharsets.UTF_8) ? text : new String(text.getBytes(charset), StandardCharsets.UTF_8);
	}

	private static Charset charset() {
		try {
			return Charset.forName(Native.getDefaultStringEncoding());
		} catch (RuntimeException e) {
			return StandardCharsets.UTF_8;
		}
	}
}
