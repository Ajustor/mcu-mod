package com.mcumod.assistant;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/** The name of a relay, a sensor, a routine or a player as it is said: "Porte 2" is "porte deux". No Minecraft here. */
public final class SpokenName {

	private SpokenName() {
	}

	/**
	 * Its words, as they are written in a dictionary: small letters, accents, numbers in words. "L'atelier" makes two, unless it is one
	 * there, as "aujourd'hui".
	 *
	 * @param known whether the dictionary has that word
	 */
	public static List<String> words(String name, boolean french, Predicate<String> known) {
		List<String> all = new ArrayList<>();
		for (String part : name.toLowerCase(Locale.ROOT).replace('’', '\'').split("[^\\p{L}\\p{N}']+|(?<=\\p{N})(?=\\p{L})|(?<=\\p{L})(?=\\p{N})")) {
			String word = part.replaceAll("^'+|'+$", "");
			if (word.isEmpty()) continue;
			int cut = word.indexOf('\'');
			if (word.matches("\\d{1,6}")) all.addAll(Numbers.say(Integer.parseInt(word), french));
			else if (french && cut > 0 && cut < word.length() - 1 && !known.test(word)) {
				all.add(word.substring(0, cut + 1));
				all.add(word.substring(cut + 1));
			} else all.add(word);
		}
		return all;
	}

	/** The name of a player, which has no spaces, cut where a capital begins another word: "DarkWolf" is "Dark Wolf". */
	public static String apart(String name) {
		return name.replaceAll("(?<=\\p{Ll})(?=\\p{Lu})|(?<=\\p{Lu})(?=\\p{Lu}\\p{Ll})", " ");
	}

	/** An assistant takes that name for something else, whatever is done to it. */
	public static boolean isTaken(String name, boolean french) {
		return BaseUnderstanding.isTaken(name, french);
	}
}
