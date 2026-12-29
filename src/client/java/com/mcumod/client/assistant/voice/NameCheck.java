package com.mcumod.client.assistant.voice;

import com.mcumod.assistant.SpokenName;
import com.mcumod.client.config.ModLanguage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.slf4j.LoggerFactory;

/** Whether a relay, a sensor or a routine can be called that, by voice: the microphone only hears the words of its dictionary, in the language of the mod. */
public final class NameCheck {

	public enum State {
		/** Every word of it is known. */
		HEARD,
		/** One word or more is not: it can only be typed. */
		UNHEARD,
		/** An assistant takes it for something else, "helmet" for instance: that order goes first. */
		TAKEN,
		/** The model of that language was not fetched, or cannot be read: nobody can tell. */
		NO_MODEL,
		/** The dictionary is being read: to be asked again in a moment. */
		READING
	}

	/**
	 * @param unknown the words that are not in the dictionary, only for {@link State#UNHEARD}
	 * @param instead the same name with words that are, and sound nearly the same; null if there is nothing like it
	 */
	public record Verdict(State state, List<String> unknown, String instead) {
		public Verdict {
			unknown = List.copyOf(unknown);
		}

		private Verdict(State state) {
			this(state, List.of(), null);
		}
	}

	/** Being read, or could not be. */
	private static volatile Path reading, unreadable;

	private NameCheck() {
	}

	/** Never waits: may be asked at each letter typed. An empty name is {@link State#UNHEARD}. */
	public static Verdict of(String name) {
		boolean french = ModLanguage.french();
		if (SpokenName.isTaken(name, french)) return new Verdict(State.TAKEN);
		Path path = ListeningModel.of(french).installed();
		if (path == null || path.equals(unreadable)) return new Verdict(State.NO_MODEL);
		Dictionary words = Listener.known(path);
		if (words == null) {
			read(path);
			return new Verdict(State.READING);
		}
		return of(name, french, words);
	}

	static Verdict of(String name, boolean french, Dictionary words) {
		List<String> parts = SpokenName.words(name, french, words::knows), unknown = parts.stream().filter(part -> !words.knows(part)).toList();
		if (!parts.isEmpty() && unknown.isEmpty()) return new Verdict(State.HEARD);
		return new Verdict(State.UNHEARD, unknown, parts.isEmpty() ? null : words.closest(String.join(" ", parts)));
	}

	private static synchronized void read(Path path) {
		if (path.equals(reading)) return;
		reading = path;
		Thread.ofPlatform().daemon().name("MCU dictionary").start(() -> {
			try {
				Listener.dictionary(path);
			} catch (IOException | RuntimeException e) {
				unreadable = path;
				LoggerFactory.getLogger("mcu").warn("The words of {} cannot be read: {}", path.getFileName(), e.toString());
			} finally {
				reading = null;
			}
		});
	}
}
