package com.mcumod.assistant;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Somebody who may be named to an assistant. No Minecraft here.
 *
 * @param name     what they are really called: the only one a server ever hears of
 * @param nickname what whoever speaks calls them, empty if they never said
 */
public record Someone(String name, String nickname) {

	/** What the microphone is to expect, as {@link SpokenName#words} writes it: the nickname, or else the name. */
	public List<String> spoken(boolean french, Predicate<String> known) {
		return SpokenName.words(nickname.isEmpty() ? SpokenName.apart(name) : nickname, french, known);
	}

	/** Whether nobody could tell one of these names from the other once said: "Tony 2", "Tony deux" and "Tony2". */
	public static boolean isSame(String one, String other, boolean french) {
		String said = together(one, french);
		return !said.isEmpty() && said.equals(together(other, french));
	}

	private static String together(String name, boolean french) {
		return Sound.plain(String.join("", SpokenName.words(name, french, word -> false))).replaceAll("[^\\p{L}\\p{N}]", "");
	}

	/** What they may be called, each as {@link Understanding#words} leaves it, without what nobody can say. */
	List<List<String>> calls(boolean french) {
		List<List<String>> all = new ArrayList<>();
		for (String call : nickname.isEmpty() ? List.of(name) : List.of(nickname, name)) {
			String apart = call.equals(name) ? SpokenName.apart(name) : call;
			for (String written : List.of(call, String.join(" ", SpokenName.words(apart, french, word -> false)), apart.replaceAll("(?<=\\p{N})(?=\\p{L})|(?<=\\p{L})(?=\\p{N})", " "))) {
				List<String> words = Understanding.words(written);
				if (!words.isEmpty() && !all.contains(words)) all.add(words);
			}
		}
		return all;
	}
}
