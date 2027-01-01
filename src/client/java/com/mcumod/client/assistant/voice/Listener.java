package com.mcumod.client.assistant.voice;

import com.mcumod.assistant.BaseUnderstanding;
import com.mcumod.assistant.Someone;
import com.mcumod.assistant.SpokenName;
import com.mcumod.assistant.ThingUnderstanding;
import com.mcumod.assistant.Understanding;
import com.mcumod.client.assistant.ThingNames;
import com.mcumod.assistant.travel.Travel;
import com.mcumod.client.assistant.Assistant;
import com.mcumod.client.assistant.AssistantClient;
import com.mcumod.client.assistant.BaseTalking;
import com.mcumod.client.assistant.mind.Mind;
import com.mcumod.client.assistant.travel.Spots;
import com.mcumod.client.config.ClientSettings;
import com.mcumod.client.config.ModLanguage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.TargetDataLine;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.vosk.Model;

/**
 * The microphone. Open only while the player asked for it and wears something to talk through or is heard by a base of theirs, or while they test it in the
 * settings; closed the rest of the time. What it hears is turned into words here, and nothing is kept or sent, but what the player's own language model is to answer once they have set one up.
 */
public final class Listener {

	private static final Logger LOGGER = LoggerFactory.getLogger("mcu");
	private static final float RATE = 16000;
	private static final AudioFormat FORMAT = new AudioFormat(RATE, 16, 1, true, false);
	private static final DataLine.Info LINE = new DataLine.Info(TargetDataLine.class, FORMAT);
	/** What sounds like a name and is not, so as not to be taken for it; and what is only understood in one piece. */
	private static final List<String> FRENCH_OTHERS = List.of("j'arrive", "j'avais", "service", "arrive", "qu'est ce que c'est"),
			ENGLISH_OTHERS = List.of("charlie", "service", "harvest", "drive", "carry", "every", "where am i");

	/** One opening of the microphone, from start to end. */
	private static final class Session {
		final boolean test, french;
		final String microphone, setting;
		final BaseTalking.Near near;
		volatile boolean stopped, open;
		volatile float level;
		volatile String heard = "";

		Session(boolean test) {
			ClientSettings settings = ClientSettings.get();
			this.test = test;
			french = ModLanguage.french();
			microphone = settings.microphone;
			near = BaseTalking.near();
			setting = setting();
		}
	}

	private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("MCU listening").factory());
	private static Session session;
	/** Not tried again until something changes. */
	private static volatile boolean failed;
	/** The library is not made for this computer. */
	private static volatile boolean impossible;
	private static volatile boolean loading;
	private static boolean testing;
	private static volatile List<String> names = List.of(), baseNames = List.of();
	private static final Expected EXPECTED = new Expected();
	/** Who may be spoken about: another list when the ear has to know other words. */
	private static volatile List<Someone> players = List.of();

	// Only on the worker.
	private static Model model;
	private static Path modelPath;

	private static volatile Dictionary dictionary;
	private static volatile Path dictionaryPath;

	private Listener() {
	}

	/** Every tick: opens or closes, as things stand. */
	public static void tick(boolean available) {
		ClientSettings settings = ClientSettings.get();
		boolean wanted = testing || settings.listening && available && ListeningModel.of(ModLanguage.french()).installed() != null;
		if (session != null && (!wanted || session.stopped || session.test != testing || !session.setting.equals(setting()))) {
			session.stopped = true;
			session = null;
		}
		if (!wanted) failed = false;
		if (!wanted || session != null || failed || impossible || Speaker.TEST) return;
		Session next = session = new Session(testing);
		WORKER.execute(() -> run(next));
	}

	/** Every few ticks. The microphone stays open: only the ear at the end of it is changed, between two sentences. @param here those who can be named now */
	public static void expect(List<Someone> here, int ticks) {
		EXPECTED.tick(here, ModLanguage.french(), ticks);
		players = EXPECTED.players();
	}

	private static String setting() {
		ClientSettings settings = ClientSettings.get();
		return ModLanguage.french() + "|" + Mind.isOn() + "|" + Spots.names() + "|" + settings.microphone + "|" + settings.name() + "|" + settings.own().heardAs
				+ (BaseTalking.near() instanceof BaseTalking.Near near ? "|" + near + "|" + settings.name(near.who()) + "|" + settings.own(near.who()).heardAs : "");
	}

	private static void run(Session mine) {
		if (mine.stopped) return;
		TargetDataLine line = null;
		Ear ear = null;
		FreeEar open = null;
		try {
			Path path = ListeningModel.of(mine.french).installed();
			List<Someone> known = players;
			if (path != null) ear = ear(path, mine.french, mine.near, known);
			if (ear != null && Mind.isOn() && !mine.test) open = new FreeEar(() -> Ear.open(model, RATE, null));
			if (mine.stopped) return;
			line = line(mine.microphone);
			line.open(FORMAT, 8192);
			line.start();
			mine.open = true;
			byte[] buffer = new byte[2048];
			while (!mine.stopped) {
				// Never stuck in a read: closing has to be prompt.
				if (line.available() < buffer.length) {
					if (!line.isOpen()) throw new IOException("the microphone went away");
					Thread.sleep(20);
					continue;
				}
				int read = line.read(buffer, 0, buffer.length);
				mine.level = loudness(buffer, read);
				if (ear == null || !mine.test && Speaker.busy()) continue;
				if (known != players && ear.isIdle()) {
					known = players;
					Ear other = ear(path, mine.french, mine.near, known);
					ear.close();
					ear = other;
				}
				if (open != null) open.hear(buffer, read, ear.isIdle(), AssistantClient.isAttentive() || ear.isSaying(names) || ear.isSaying(baseNames));
				String said = ear.hear(buffer, read);
				if (said == null) continue;
				String over = said;
				CompletableFuture<String> free = open == null ? null : open.end(!said.isBlank() && (AssistantClient.isAttentive() || Stream.concat(names.stream(), baseNames.stream()).anyMatch(over::contains)));
				if (said.isBlank() || mine.stopped) continue;
				if (mine.test) mine.heard = said.replace("[unk]", "...");
				else Minecraft.getInstance().execute(() -> {
					if (!mine.stopped) AssistantClient.heard(ThingUnderstanding.heard(said, mine.french), free);
				});
			}
		} catch (LinkageError e) {
			impossible = true;
			LOGGER.warn("Listening is not possible on this computer: {}", e.toString());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (IOException | LineUnavailableException | RuntimeException e) {
			failed = true;
			LOGGER.warn("Not listening: {}", e.toString());
		} finally {
			mine.open = false;
			mine.stopped = true;
			if (line != null) line.close();
			if (open != null) open.close();
			if (ear != null) ear.close();
		}
	}

	/** @param near what may be said in the base they are in, null away from any; players: those who may be named */
	private static Ear ear(Path path, boolean french, BaseTalking.Near near, List<Someone> players) throws IOException {
		if (!path.equals(modelPath)) {
			loading = true;
			try {
				if (model != null) model.close();
				model = null;
				modelPath = null;
				model = Ear.load(path);
				modelPath = path;
			} finally {
				loading = false;
			}
		}
		Dictionary words = dictionary(path);
		names = called(ClientSettings.get().assistant, words);
		baseNames = near == null ? List.of() : called(near.who(), words);
		Set<String> expected = new LinkedHashSet<>();
		Stream.concat(names.stream(), baseNames.stream()).filter(words::knowsAll).forEach(expected::add);
		if (near != null) {
			BaseUnderstanding.vocabulary(french).stream().filter(words::knows).forEach(expected::add);
			for (String name : Stream.concat(near.names().stream(), near.routines().stream()).toList()) SpokenName.words(name, french, words::knows).stream().filter(words::knows).forEach(expected::add);
		}
		if (Mind.isOn()) ThingUnderstanding.answers(french).stream().filter(words::knows).forEach(expected::add); // it asks before it acts
		if (near != null && near.crafts()) {
			ThingUnderstanding.vocabulary(french).stream().filter(words::knows).forEach(expected::add);
			for (String name : ThingNames.names()) ThingUnderstanding.spoken(name).stream().filter(words::knows).forEach(expected::add);
		}
		Understanding.vocabulary(french).stream().filter(words::knows).forEach(expected::add);
		Travel.vocabulary(french).stream().filter(words::knows).forEach(expected::add);
		for (String name : Spots.names()) SpokenName.words(name, french, words::knows).stream().map(word -> words.heardAs(word, french)).filter(Objects::nonNull).forEach(expected::add);
		for (Someone one : players) one.spoken(french, words::knows).stream().map(word -> words.heardAs(word, french)).filter(Objects::nonNull).forEach(expected::add);
		(french ? FRENCH_OTHERS : ENGLISH_OTHERS).stream().filter(words::knowsAll).forEach(expected::add);
		return Ear.open(model, RATE, expected);
	}

	/** What that one answers to, as the microphone writes it: what is listened for instead of its name comes first. */
	private static List<String> called(Assistant who, Dictionary words) {
		ClientSettings settings = ClientSettings.get();
		String name = settings.name(who).toLowerCase(Locale.ROOT), instead = settings.own(who).heardAs.toLowerCase(Locale.ROOT);
		if (instead.isBlank() && !words.knowsAll(name)) instead = words.closest(name);
		return instead == null || instead.isBlank() ? List.of(name) : List.of(instead, name);
	}

	/** The dictionary of that model if it was read already, null if not. */
	static Dictionary known(Path path) {
		return path.equals(dictionaryPath) ? dictionary : null;
	}

	/** Of a model that is there. Read once. */
	public static Dictionary dictionary(Path path) throws IOException {
		Dictionary known = dictionary;
		if (known != null && path.equals(dictionaryPath)) return known;
		known = Dictionary.read(path);
		dictionary = known;
		dictionaryPath = path;
		return known;
	}

	private static TargetDataLine line(String microphone) throws LineUnavailableException {
		if (!microphone.isBlank()) {
			for (Mixer.Info info : AudioSystem.getMixerInfo()) {
				Mixer mixer = AudioSystem.getMixer(info);
				if (info.getName().equals(microphone) && mixer.isLineSupported(LINE)) return (TargetDataLine) mixer.getLine(LINE);
			}
		}
		return (TargetDataLine) AudioSystem.getLine(LINE);
	}

	/** By name. Asks the system: not at every frame. */
	public static List<String> microphones() {
		List<String> all = new ArrayList<>();
		if (Speaker.TEST) return all;
		for (Mixer.Info info : AudioSystem.getMixerInfo()) if (AudioSystem.getMixer(info).isLineSupported(LINE)) all.add(info.getName());
		return all;
	}

	private static float loudness(byte[] buffer, int length) {
		double sum = 0;
		for (int i = 0; i + 1 < length; i += 2) {
			int sample = (short) (buffer[i + 1] << 8 | buffer[i] & 0xFF);
			sum += (double) sample * sample;
		}
		return (float) Math.min(1, 6 * Math.sqrt(sum / Math.max(1, length / 2)) / 32768);
	}

	/** Opens the microphone for the settings screen, whatever is worn; to be turned off when it closes. */
	public static void test(boolean on) {
		testing = on;
		failed = false;
	}

	public static boolean testing() {
		return testing;
	}

	public static boolean open() {
		return session != null && session.open;
	}

	public static float level() {
		return session == null ? 0 : session.level;
	}

	/** During a test: the last thing understood. */
	public static String heard() {
		return session == null ? "" : session.heard;
	}

	public static boolean failed() {
		return failed;
	}

	public static boolean impossible() {
		return impossible;
	}

	public static boolean loading() {
		return loading;
	}

	/** What the assistant answers to, as the microphone writes it. */
	public static List<String> names() {
		return names;
	}

	/** The same for the one in the base they are in; none away from any. */
	public static List<String> baseNames() {
		return baseNames;
	}

	public static void close() {
		testing = false;
		if (session != null) session.stopped = true;
		session = null;
	}
}
