package com.mcumod.assistant;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** What words sound like, roughly, whether read in French or in English. No Minecraft here. */
public final class Sound {

	private Sound() {
	}

	/** Lower case, without accents. */
	public static String plain(String text) {
		return Normalizer.normalize(text.toLowerCase(Locale.ROOT).replace("œ", "oe").replace("æ", "ae"), Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
	}

	/** Two words with the same key are said the same way, or nearly. */
	public static String key(String word) {
		String s = plain(word).replaceAll("[^a-z]", "");
		s = s.replace("sch", "s").replace("ch", "s").replace("sh", "s").replace("ph", "f").replace("dge", "j").replace("dj", "j")
				.replaceAll("g(?=[eiy])", "j").replaceAll("c(?=[eiy])", "s").replaceAll("ck|qu|q|c", "k").replace("x", "ks")
				.replace("eau", "o").replace("au", "o").replaceAll("ai|ei|ay|ey", "e").replaceAll("ee|ea", "i").replace("oo", "u").replace("ou", "u")
				.replace('y', 'i').replace('w', 'v').replace('z', 's').replace("h", "");
		s = s.replaceAll("(.)\\1+", "$1");
		return s.length() > 3 ? s.replaceAll("(?<=[^aeiou])e$", "") : s;
	}

	/** Letters to change, add or take away to make one into the other. */
	public static int distance(String a, String b) {
		int[] row = new int[b.length() + 1];
		for (int j = 0; j <= b.length(); j++) row[j] = j;
		for (int i = 1; i <= a.length(); i++) {
			int corner = row[0];
			row[0] = i;
			for (int j = 1; j <= b.length(); j++) {
				int up = row[j];
				row[j] = Math.min(Math.min(up, row[j - 1]) + 1, corner + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
				corner = up;
			}
		}
		return row[b.length()];
	}

	/** The words that sound closest to that one, best first. Those nothing like it are left out. */
	public static List<String> closest(String word, Collection<String> among, int most) {
		record Found(String word, int sound, int spelling) {
		}
		String key = key(word), plain = plain(word);
		List<Found> found = new ArrayList<>();
		if (key.isEmpty()) return List.of();
		int far = Math.max(1, key.length() / 2);
		for (String one : among) {
			if (one.length() < 3 || !one.chars().allMatch(Character::isLetter)) continue;
			String other = key(one);
			if (Math.abs(other.length() - key.length()) > far) continue;
			int sound = distance(key, other);
			// The way a word begins is what one hears best.
			if (!other.isEmpty() && other.charAt(0) != key.charAt(0)) sound++;
			if (sound <= far) found.add(new Found(one, sound, distance(plain, plain(one))));
		}
		found.sort(Comparator.comparingInt(Found::sound).thenComparingInt(Found::spelling).thenComparing(Found::word));
		return found.stream().limit(most).map(Found::word).toList();
	}
}
