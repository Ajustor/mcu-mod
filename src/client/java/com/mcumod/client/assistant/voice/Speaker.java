package com.mcumod.client.assistant.voice;

import com.mcumod.client.assistant.Assistant;
import com.mcumod.client.config.ClientSettings;
import com.mcumod.client.config.ModLanguage;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Says the answers out loud with a voice of the computer, one after the other. All but {@link #WORKER} is on the thread of the game. */
public final class Speaker {

	private static final Logger LOGGER = LoggerFactory.getLogger("mcu");
	/** Test clients never make a sound nor open a microphone. */
	static final boolean TEST = System.getProperty("fabric.client.gametest") != null;
	private static final int MOST = 3;
	private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("MCU speech").factory());

	/** @param from where it is heard from; null for right in the ear */
	private record Speech(WavFile.Sound sound, Place from) {
	}

	private static final Queue<Speech> READY = new ArrayDeque<>();
	private static Playback playing;
	/** Sentences being made. */
	private static int pending;
	/** What was asked before a silence is not said after it. */
	private static int turn;
	private static long quietSince;

	private static volatile SpeechEngine engine;
	private static volatile List<OsVoice> voices;
	private static boolean asked;
	private static volatile boolean closed;

	private Speaker() {
	}

	/** Those of the language in use; null as long as the computer has not told. The first call asks it. */
	public static List<OsVoice> voices() {
		if (!asked) {
			asked = true;
			if (TEST) voices = List.of();
			else WORKER.execute(() -> {
				engine = SpeechEngine.detect();
				voices = engine == null ? List.of() : engine.voices();
				if (closed && engine != null) engine.close();
			});
		}
		List<OsVoice> all = voices;
		String language = ModLanguage.french() ? "fr" : "en";
		return all == null ? null : all.stream().filter(v -> v.language().equals(language)).toList();
	}

	/** By what they wear. */
	public static void say(String words) {
		say(words, ClientSettings.get().assistant, null);
	}

	/** @param from the speaker of a base, null for right in the ear */
	public static void say(String words, Assistant who, Place from) {
		String wanted = ClientSettings.get().own(who).voice;
		if (TEST || wanted.equals(ClientSettings.NO_VOICE) || gain(Minecraft.getInstance()) <= 0 || pending + READY.size() >= MOST) return;
		voices();
		String language = ModLanguage.french() ? "fr" : "en", text = SpeechText.clean(words);
		int mine = turn;
		pending++;
		WORKER.execute(() -> {
			WavFile.Sound sound = null;
			try {
				SpeechEngine speech = engine;
				if (speech != null && !closed) {
					OsVoice voice = speech.voices().stream().filter(v -> v.name().equals(wanted) && v.language().equals(language)).findFirst().orElseGet(() -> OsVoice.pick(speech.voices(), language, who.style));
					if (voice != null) sound = WavFile.read(speech.synthesize(text, voice, who.style));
				}
			} catch (IOException | RuntimeException e) {
				LOGGER.warn("Nothing said: {}", e.toString());
			}
			WavFile.Sound made = sound;
			Minecraft.getInstance().execute(() -> {
				pending--;
				if (made != null && mine == turn) READY.add(new Speech(made, from));
			});
		});
	}

	/** The microphone does not listen meanwhile: it would hear itself. */
	public static boolean busy() {
		return playing != null || !READY.isEmpty() || System.nanoTime() - quietSince < 300_000_000L;
	}

	public static void tick(Minecraft mc) {
		if (playing != null && !playing.goesOn(gain(mc), mc)) {
			playing.release();
			playing = null;
			quietSince = System.nanoTime();
		}
		if (playing == null && READY.poll() instanceof Speech next) playing = Playback.start(next.sound, next.from, gain(mc), mc);
	}

	public static void silence() {
		turn++;
		READY.clear();
		if (playing != null) playing.release();
		playing = null;
	}

	public static void close() {
		closed = true;
		silence();
		SpeechEngine speech = engine;
		if (speech != null) speech.close();
	}

	private static float gain(Minecraft mc) {
		return mc.options.getFinalSoundSourceVolume(SoundSource.MASTER) * ClientSettings.get().volume / 100f;
	}
}
