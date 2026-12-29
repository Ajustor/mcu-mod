package com.mcumod.assistant;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Makes an order out of a sentence, typed or heard, with the mistakes of a small speech model in it. French or English, one at a
 * time. No Minecraft here.
 */
public final class Understanding {

	/**
	 * An order, and what it is about.
	 *
	 * @param suit {@code mark7}, empty if none was named
	 * @param who  the player who was named, {@link #ME}, or empty for whoever is looked at
	 */
	public record Request(Order order, String suit, String who) {
		public Request(Order order, String suit) {
			this(order, suit, "");
		}
	}

	/** Whoever speaks: no player is called that. */
	public static final String ME = "@me";

	private static final int EXACT = 10, ALIKE = 6;
	/** What the microphone writes for a word it does not know. */
	private static final String NOISE = "unk";
	/** The name comes among the first words, or last. */
	private static final int NAME_WITHIN = 3;

	private static final Set<String> MARK = Set.of("mark", "marc", "marque", "marques", "marks", "mac", "marck", "mars");
	private static final Map<String, String> NAMED_SUITS = Map.of("hulkbuster", "mark44", "veronica", "mark44", "veronique", "mark44", "hulk", "mark44");
	private static final Map<String, Integer> FRENCH = Map.ofEntries(Map.entry("un", 1), Map.entry("une", 1), Map.entry("deux", 2), Map.entry("trois", 3),
			Map.entry("quatre", 4), Map.entry("cinq", 5), Map.entry("six", 6), Map.entry("sept", 7), Map.entry("huit", 8), Map.entry("neuf", 9), Map.entry("dix", 10),
			Map.entry("onze", 11), Map.entry("douze", 12), Map.entry("vingt", 20), Map.entry("trente", 30), Map.entry("quarante", 40), Map.entry("cinquante", 50), Map.entry("soixante", 60),
			// Heard instead of the right word.
			Map.entry("cette", 7), Map.entry("set", 7), Map.entry("neuve", 9), Map.entry("de", 2), Map.entry("cinque", 5), Map.entry("wit", 8), Map.entry("dit", 10));
	private static final Map<String, Integer> ENGLISH = Map.ofEntries(Map.entry("one", 1), Map.entry("two", 2), Map.entry("three", 3), Map.entry("four", 4),
			Map.entry("five", 5), Map.entry("six", 6), Map.entry("seven", 7), Map.entry("eight", 8), Map.entry("nine", 9), Map.entry("ten", 10), Map.entry("eleven", 11),
			Map.entry("twelve", 12), Map.entry("twenty", 20), Map.entry("thirty", 30), Map.entry("forty", 40), Map.entry("fifty", 50), Map.entry("sixty", 60), Map.entry("seventy", 70), Map.entry("eighty", 80), Map.entry("ninety", 90),
			Map.entry("won", 1), Map.entry("to", 2), Map.entry("too", 2), Map.entry("tree", 3), Map.entry("for", 4), Map.entry("sex", 6), Map.entry("ate", 8), Map.entry("fourty", 40));
	private static final Map<String, Integer> ROMAN = Map.of("i", 1, "ii", 2, "iii", 3, "iv", 4, "v", 5, "vi", 6, "vii", 7, "viii", 8, "ix", 9, "x", 10);
	private static final Set<String> SUITS = Set.of("armure", "suit", "armor", "armour");
	private static final Set<String> MYSELF = Set.of("moi", "me", "myself");
	/** Said of somebody one looks at. */
	private static final Set<String> SEEN = Set.of("le", "la", "les", "lui", "ce", "cet", "cette", "ma", "mon", "cible", "ennemi", "adversaire", "him", "her", "it", "them", "this", "that", "the", "target", "enemy", "foe", "opponent");
	private static final Set<String> NO = Set.of("pas", "jamais", "not", "dont", "never");
	private static final List<String> FRENCH_NUMBERS = List.of("un", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf", "dix", "trente", "quarante", "cinquante");
	private static final List<String> ENGLISH_NUMBERS = List.of("one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "thirty", "forty", "fifty", "eighty");
	private static final List<String> FRENCH_SMALL = List.of("vingt", "la", "le", "les", "l'", "mon", "ma", "mes", "moi", "de", "du", "d'", "à", "je", "tu", "il", "est", "ce", "que", "combien", "qu'est", "c'est", "s'il", "te", "plaît", "véronique", "hulk");
	private static final List<String> ENGLISH_SMALL = List.of("the", "my", "me", "a", "to", "of", "i", "you", "is", "it", "this", "that", "much", "please", "for", "veronica", "hulk");

	private Understanding() {
	}

	// ------------------------------------------------------------------------------------------------ whom it is for

	/**
	 * What is left of a sentence once the name of the assistant is taken off, empty if there was nothing else; null if it was
	 * not said to the assistant.
	 *
	 * @param names how the assistant is called, and what the microphone writes instead
	 */
	public static String addressed(String sentence, Collection<String> names) {
		List<String> words = words(sentence);
		for (String name : names) {
			List<String> called = words(name);
			if (called.isEmpty()) continue;
			for (int at = 0; at + called.size() <= words.size(); at++) {
				boolean last = at + called.size() == words.size();
				if (at >= NAME_WITHIN && !last) continue;
				List<String> rest = new ArrayList<>(words.subList(0, at));
				rest.addAll(words.subList(at + called.size(), words.size()));
				rest.removeIf(NOISE::equals);
				// A name nearly right is only believed along with something else to do.
				if (isName(words.subList(at, at + called.size()), called, !rest.isEmpty())) return String.join(" ", rest);
			}
		}
		return null;
	}

	static boolean isName(List<String> said, List<String> name, boolean nearly) {
		for (int i = 0; i < name.size(); i++) {
			String a = said.get(i), b = name.get(i);
			if (a.equals(b)) continue;
			if (!nearly || a.equals(NOISE) || !Sound.key(a).equals(Sound.key(b)) && (b.length() < 5 || Sound.distance(a, b) > 1)) return false;
		}
		return true;
	}

	// ------------------------------------------------------------------------------------------------ what is wanted

	/** The same, out of the microphone, which knows no player by name. */
	public static Request read(String sentence, boolean french) {
		return read(sentence, french, null);
	}

	/**
	 * What is asked in a sentence without the name; null if it makes no sense.
	 *
	 * @param players those who may be named, or null when nobody can be
	 */
	public static Request read(String sentence, boolean french, Collection<String> players) {
		List<String> words = words(sentence);
		words.removeIf(NOISE::equals);
		if (words.isEmpty()) return new Request(Order.HELLO, "");
		// A name may be any word, or a number: only believed when what is left is about somebody.
		if (players != null) for (String name : players.stream().sorted(Comparator.comparingInt(String::length).reversed()).toList()) {
			List<String> called = words(name);
			int at = called.isEmpty() ? -1 : Collections.lastIndexOfSubList(words, called);
			if (at < 0 || MARK.contains(called.getLast()) && number(words, at + called.size(), french, true) > 0 || at > 0 && MARK.contains(words.get(at - 1)) && number(words, at, french, true) > 0) continue; // that is a suit
			List<String> rest = new ArrayList<>(words);
			rest.subList(at, at + called.size()).clear();
			Request request = understand(rest, french, true);
			if (request != null && request.order.isAboutSomebody()) return new Request(request.order, request.suit, name);
		}
		Request request = understand(words, french, false);
		if (request == null || !request.order.isAboutSomebody()) return request;
		if (request.order != Order.ATTACK && words.stream().anyMatch(MYSELF::contains)) return new Request(request.order, request.suit, ME);
		return players == null ? request : new Request(request.order, request.suit, stranger(words, french));
	}

	/** Nobody is pointed at, and there is a word that has nothing to do there: somebody was named who is not playing. Empty if not. */
	private static String stranger(List<String> words, boolean french) {
		Set<String> known = new HashSet<>();
		vocabulary(french).forEach(word -> known.addAll(words(word)));
		String unknown = "";
		for (int i = 0; i < words.size(); i++) {
			String word = words.get(i), next = i + 1 < words.size() ? words.get(i + 1) : "";
			boolean suit = MARK.contains(next) || SUITS.contains(next) || number(words, i + 1, french, false) > 0;
			if (SEEN.contains(word) && !suit) return "";
			if (unknown.isEmpty() && word.length() > 2 && !known.contains(word) && !MARK.contains(word) && !SUITS.contains(word) && !NAMED_SUITS.containsKey(word)
					&& !word.matches("(mark)?\\d+") && !(i > 0 && MARK.contains(words.get(i - 1))) && !(french ? FRENCH : ENGLISH).containsKey(word)) unknown = word;
		}
		return unknown;
	}

	/** @param named somebody was, whose name is not in there any more */
	private static Request understand(List<String> said, boolean french, boolean named) {
		List<String> words = new ArrayList<>(said);
		if (words.isEmpty()) return null;
		String suit = suit(words, french);
		if (suit != null) words.add("mark");
		boolean refused = words.stream().anyMatch(NO::contains);
		Order best = null;
		int most = 0;
		for (Order order : Order.values()) {
			for (Order.Way way : order.ways(french)) {
				if (refused && way.groups().stream().flatMap(List::stream).map(Understanding::bare).noneMatch(NO::contains)) continue;
				int score = score(way, words);
				if (score <= most) continue;
				most = score;
				best = order;
			}
		}
		// Only the Mark 42 is steered from afar, and it is told nobody's name.
		if (best == Order.REMOTE && (named || suit != null && !suit.equals("mark42")) && Order.isBlow(words)) best = Order.ATTACK;
		return best == null ? null : new Request(best, suit == null ? "" : suit);
	}

	private static int score(Order.Way way, List<String> words) {
		int sum = 0;
		boolean[] used = new boolean[words.size()];
		for (List<String> group : way.groups()) {
			int best = 0, which = -1;
			for (String wanted : group) {
				String plain = bare(wanted);
				for (int i = 0; i < words.size(); i++) {
					int value = used[i] ? 0 : alike(words.get(i), plain);
					if (value <= best) continue;
					best = value;
					which = i;
				}
			}
			if (which < 0) return 0;
			used[which] = true;
			sum += best;
		}
		return sum;
	}

	/** As {@link #words} leaves it. */
	private static String bare(String word) {
		return Sound.plain(word).replace("'", "");
	}

	static int alike(String said, String wanted) {
		if (said.equals(wanted)) return EXACT;
		int length = Math.min(said.length(), wanted.length());
		if (length < 4 || said.charAt(0) != wanted.charAt(0)) return 0;
		if (length >= 5 && Sound.distance(said, wanted) <= (length >= 8 ? 2 : 1)) return ALIKE;
		return Sound.key(said).equals(Sound.key(wanted)) ? ALIKE : 0;
	}

	/** Whether that word has anything to do with that request, however it was said. */
	static boolean explains(Request request, String word, boolean french) {
		if (!request.suit.isEmpty() && (MARK.contains(word) || SUITS.contains(word) || NAMED_SUITS.containsKey(word) || ROMAN.containsKey(word) || word.matches("(mark)?\\d+") || (french ? FRENCH : ENGLISH).containsKey(word))) return true;
		return request.order.ways(french).stream().flatMap(way -> way.groups().stream()).flatMap(List::stream).anyMatch(wanted -> alike(word, bare(wanted)) > 0);
	}

	/** What a microphone may write instead of that number. */
	static boolean soundsLike(String word, int number, boolean french) {
		return (french ? FRENCH : ENGLISH).getOrDefault(word, -1) == number;
	}

	/** The suit named in there, {@code mark7}, whether or not there is one like that; null if none. */
	private static String suit(List<String> words, boolean french) {
		for (String word : words) if (NAMED_SUITS.containsKey(word)) return NAMED_SUITS.get(word);
		for (int i = 0; i < words.size(); i++) {
			String word = words.get(i);
			if (word.matches("mark\\d+")) return word;
			if (!MARK.contains(word)) continue;
			int number = number(words, i + 1, french, true);
			if (number > 0) return "mark" + number;
		}
		// "La quarante-trois": big enough not to be anything else.
		for (int i = 0; i < words.size(); i++) {
			int number = number(words, i, french, false);
			if (number >= 5 && (i == 0 || !Set.of("a", "et", "and", "at").contains(words.get(i - 1)))) return "mark" + number;
		}
		return null;
	}

	private static int number(List<String> words, int at, boolean french, boolean afterMark) {
		if (at >= words.size()) return 0;
		String first = words.get(at);
		if (first.matches("\\d{1,3}")) return Integer.parseInt(first);
		if (afterMark && ROMAN.containsKey(first)) return ROMAN.get(first);
		Map<String, Integer> names = french ? FRENCH : ENGLISH;
		if (!afterMark && !(french ? FRENCH_NUMBERS : ENGLISH_NUMBERS).contains(first)) return 0;
		int number = names.getOrDefault(first, 0), next = at + 1;
		if (french && number == 4 && next < words.size() && words.get(next).startsWith("vingt")) { // "quatre-vingt-cinq"
			number = 80;
			next++;
		}
		if (number < 20 || next >= words.size()) return number;
		if (Set.of("et", "and").contains(words.get(next)) && next + 1 < words.size()) next++;
		int unit = names.getOrDefault(words.get(next), 0);
		return unit > 0 && unit < 10 ? number + unit : number;
	}

	/** Lower case, no accents, one word at a time: "qu'est-ce" makes three. "Don't" stays one. */
	static List<String> words(String sentence) {
		List<String> out = new ArrayList<>();
		String plain = Sound.plain(sentence).replace('’', '\'').replace("[unk]", " " + NOISE + " ").replace("don't", "dont");
		for (String word : plain.split("[^a-z0-9]+")) {
			if (word.isEmpty()) continue;
			out.add(switch (word) {
				case "qu" -> "que";
				case "s", "l", "d", "j", "m", "t", "n", "c" -> "";
				default -> word;
			});
		}
		out.removeIf(String::isEmpty);
		return out;
	}

	// ------------------------------------------------------------------------------------------------ for the microphone

	/** Every word it has to know to follow the orders, as they are written in a dictionary. */
	public static Set<String> vocabulary(boolean french) {
		Set<String> all = new LinkedHashSet<>();
		for (Order order : Order.values()) {
			for (Order.Way way : order.ways(french)) way.groups().forEach(all::addAll);
			all.addAll(Arrays.asList(order.example(french).split(" ")));
		}
		all.addAll(french ? FRENCH_NUMBERS : ENGLISH_NUMBERS);
		all.addAll(french ? FRENCH_SMALL : ENGLISH_SMALL);
		return all;
	}
}
