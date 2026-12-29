package com.mcumod.assistant;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Numbers as they are said, from zero to a hundred. Only what they are really called: what a microphone writes instead is up to whoever
 * knows that a number is what is expected there. No Minecraft here.
 */
final class Numbers {

	private static final List<String> FRENCH = List.of("zéro", "un", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf", "dix", "onze", "douze", "treize", "quatorze", "quinze", "seize"),
			ENGLISH = List.of("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen");
	private static final Map<Integer, String> FRENCH_TENS = Map.of(20, "vingt", 30, "trente", 40, "quarante", 50, "cinquante", 60, "soixante"),
			ENGLISH_TENS = Map.of(20, "twenty", 30, "thirty", 40, "forty", 50, "fifty", 60, "sixty", 70, "seventy", 80, "eighty", 90, "ninety");

	/** @param length of it, in words */
	record Found(int value, int length) {
	}

	private Numbers() {
	}

	/** Every word it takes to say those from zero to a hundred, with their accents. */
	static List<String> words(boolean french) {
		List<String> all = new ArrayList<>(french ? FRENCH : ENGLISH);
		all.addAll((french ? FRENCH_TENS : ENGLISH_TENS).values());
		all.addAll(french ? List.of("et", "cent") : List.of("hundred"));
		return all;
	}

	/** How it is said, word by word; beyond a hundred, one digit after the other. */
	static List<String> say(int number, boolean french) {
		if (number > 100) {
			List<String> digits = new ArrayList<>();
			for (char digit : String.valueOf(number).toCharArray()) digits.addAll(say(digit - '0', french));
			return digits;
		}
		if (number == 100) return french ? List.of("cent") : List.of("one", "hundred");
		List<String> units = french ? FRENCH : ENGLISH;
		if (number < units.size()) return List.of(units.get(number));
		if (french && number < 20) return List.of("dix", units.get(number - 10));
		int tens = number / 10 * 10;
		if (french && tens == 70 || french && tens == 90) tens -= 10; // "soixante-dix-sept"
		List<String> said = new ArrayList<>(french && tens == 80 ? List.of("quatre", "vingt") : List.of((french ? FRENCH_TENS : ENGLISH_TENS).get(tens)));
		int left = number - tens;
		if (left == 0) return said;
		if (french && tens < 80 && left % 10 == 1) said.add("et");
		said.addAll(say(left, french));
		return said;
	}

	/** The number that begins there, in words as {@link Understanding#words} leaves them; null if none does. */
	static Found read(List<String> words, int at, boolean french) {
		if (at >= words.size()) return null;
		if (words.get(at).matches("\\d{1,3}")) return new Found(Integer.parseInt(words.get(at)), 1);
		// The longest wins: "quatre", "quatre vingt", "quatre vingt dix sept".
		Found best = null;
		for (int number = 0; number <= 100; number++) {
			int length = said(words, at, say(number, french));
			if (length > 0 && (best == null || length > best.length)) best = new Found(number, length);
		}
		if (best == null && words.get(at).equals("hundred") && !french) return new Found(100, 1);
		return best;
	}

	/** How many words of the sentence say that; 0 if they do not. */
	private static int said(List<String> words, int at, List<String> number) {
		if (at + number.size() > words.size()) return 0;
		for (int i = 0; i < number.size(); i++) {
			String word = words.get(at + i), wanted = Sound.plain(number.get(i));
			if (!word.equals(wanted) && !(wanted.equals("vingt") && word.equals("vingts"))) return 0;
		}
		return number.size();
	}
}
