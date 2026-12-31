package com.mcumod.client.assistant.voice;

import com.mcumod.assistant.Someone;
import com.mcumod.assistant.SpokenName;
import com.mcumod.assistant.Understanding;
import com.mcumod.client.config.ModLanguage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Function;
import org.slf4j.LoggerFactory;

/** Whether a relay, a sensor, a routine or a player can be called that, by voice: the microphone only hears the words of its dictionary, in the language of the mod. */
public final class NameCheck {

	public enum State {
		/** Every word of it is known, or for a player one that sounds the same. */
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
		return of(french, words -> of(name, french, words));
	}

	/** The same of a player, by the nickname they have, or else by their name. */
	public static Verdict of(Someone who) {
		boolean french = ModLanguage.french();
		return of(french, words -> of(who, french, words));
	}

	private static Verdict of(boolean french, Function<Dictionary, Verdict> judge) {
		Path path = ListeningModel.of(french).installed();
		if (path == null || path.equals(unreadable)) return new Verdict(State.NO_MODEL);
		Dictionary words = Listener.known(path);
		if (words == null) {
			read(path);
			return new Verdict(State.READING);
		}
		return judge.apply(words);
	}

	static Verdict of(String name, boolean french, Dictionary words) {
		return of(SpokenName.words(name, french, words::knows), words);
	}

	static Verdict of(Someone who, boolean french, Dictionary words) {
		// A word of it may be missing: one that sounds the same is listened for instead.
		Verdict verdict = of(who.spoken(french, words::knows).stream().map(word -> words.heardAs(word, french) instanceof String heard ? heard : word).toList(), words);
		return verdict.state == State.HEARD && !Understanding.canBeSaid(who, french) ? new Verdict(State.TAKEN) : verdict;
	}

	private static Verdict of(List<String> parts, Dictionary words) {
		List<String> unknown = parts.stream().filter(part -> !words.knows(part)).toList();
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
