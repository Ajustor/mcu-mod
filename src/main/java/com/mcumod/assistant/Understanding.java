package com.mcumod.assistant;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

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

	/**
	 * An order, and those it may be about when nobody can tell which: nothing is to be done before they are asked.
	 *
	 * @param which two or more, or none when the order says all there is to know
	 */
	public record Meant(Request request, List<Someone> which) {
		private static Meant of(Request request) {
			return request == null ? null : new Meant(request, List.of());
		}

		/** Somebody of these was named, and nobody else. */
		public boolean isAbout(List<Someone> players) {
			return !which.isEmpty() || !request.who.isEmpty() && players.stream().anyMatch(one -> one.name().equals(request.who));
		}
	}

	/** Whoever speaks: no player is called that. */
	public static final String ME = "@me";
	/** Somebody was named, and the microphone cannot tell who. */
	public static final String SOMEBODY = "@somebody";

	private static final int EXACT = 10, ALIKE = 6;
	/** What the microphone writes for a word it does not know. */
	private static final String NOISE = "unk";
	/** The name comes among the first words, or last. */
	private static final int NAME_WITHIN = 3;

	private static final Set<String> MARK = Set.of("mark", "marc", "marque", "marques", "marks", "mac", "marck", "mars");
	private static final Map<String, String> NAMED_SUITS = Map.of("hulkbuster", "mark44", "veronica", "mark44", "veronique", "mark44", "hulk", "mark44");
	/** The Mark VII comes in it. The Hulkbuster has one too: only when nothing else says which suit. */
	private static final String POD = "pod";
	private static final Map<String, Integer> FRENCH = Map.ofEntries(Map.entry("un", 1), Map.entry("une", 1), Map.entry("deux", 2), Map.entry("trois", 3),
			Map.entry("quatre", 4), Map.entry("cinq", 5), Map.entry("six", 6), Map.entry("sept", 7), Map.entry("huit", 8), Map.entry("neuf", 9), Map.entry("dix", 10),
			Map.entry("onze", 11), Map.entry("douze", 12), Map.entry("vingt", 20), Map.entry("trente", 30), Map.entry("quarante", 40), Map.entry("cinquante", 50), Map.entry("soixante", 60),
			// Heard instead of the right word.
			Map.entry("cette", 7), Map.entry("set", 7), Map.entry("sais", 7), Map.entry("cet", 7), // "sept à"
		 Map.entry("neuve", 9), Map.entry("de", 2), Map.entry("cinque", 5), Map.entry("wit", 8), Map.entry("dit", 10));
	private static final Map<String, Integer> ENGLISH = Map.ofEntries(Map.entry("one", 1), Map.entry("two", 2), Map.entry("three", 3), Map.entry("four", 4),
			Map.entry("five", 5), Map.entry("six", 6), Map.entry("seven", 7), Map.entry("eight", 8), Map.entry("nine", 9), Map.entry("ten", 10), Map.entry("eleven", 11),
			Map.entry("twelve", 12), Map.entry("twenty", 20), Map.entry("thirty", 30), Map.entry("forty", 40), Map.entry("fifty", 50), Map.entry("sixty", 60), Map.entry("seventy", 70), Map.entry("eighty", 80), Map.entry("ninety", 90),
			Map.entry("won", 1), Map.entry("to", 2), Map.entry("too", 2), Map.entry("tree", 3), Map.entry("for", 4), Map.entry("sex", 6), Map.entry("ate", 8), Map.entry("fourty", 40));
	private static final Map<String, Integer> ROMAN = Map.of("i", 1, "ii", 2, "iii", 3, "iv", 4, "v", 5, "vi", 6, "vii", 7, "viii", 8, "ix", 9, "x", 10);
	private static final Set<String> SUITS = Set.of("armure", "suit", "armor", "armour");
	private static final Set<String> MYSELF = Set.of("moi", "me", "myself");
	/** Said of somebody one looks at. */
	private static final Set<String> SEEN = Set.of("le", "la", "les", "lui", "ce", "cet", "cette", "ma", "mon", "cible", "ennemi", "adversaire", "him", "her", "it", "them", "this", "that", "the", "target", "enemy", "foe", "opponent");
	private static final Set<String> ARTICLES = Set.of("le", "la", "les", "mon", "ma", "the");
	private static final Set<String> NO = Set.of("pas", "jamais", "not", "dont", "never");
	/** A suit is handed over: to whoever is named, or to whoever speaks. */
	private static final Set<String> GIVING = Set.of("prete", "preter", "confie", "confier", "donne", "donner", "passe", "envoie", "envoyer", "mets", "mettre", "enfile", "apporte", "amene", "deploie",
			"give", "lend", "loan", "send", "bring", "get", "put", "deploy");
	/** The same, without a word about the suit. */
	private static final Set<String> DRESSING = Set.of("equipe", "equiper", "habille", "habiller", "dress", "equip");
	private static final Set<String> TO = Set.of("a", "au", "sur", "pour", "vers", "to", "on", "onto", "for");
	/** "Mets Tony dans la mark sept" may come out as "mes Tony dans". */
	private static final Set<String> INSIDE = Set.of("dans", "in", "into", "inside");
	private static final Set<String> THEM = Set.of("lui", "elle", "him", "her", "them");
	/** Said after one of {@link #TO}, and nobody. */
	private static final Set<String> NOWHERE = Set.of("cote", "bord", "distance", "nouveau", "place");
	private static final List<String> FRENCH_NUMBERS = List.of("un", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf", "dix", "trente", "quarante", "cinquante");
	private static final List<String> ENGLISH_NUMBERS = List.of("one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "thirty", "forty", "fifty", "eighty");
	private static final List<String> FRENCH_SMALL = List.of("vingt", "la", "le", "les", "l'", "mon", "ma", "mes", "moi", "de", "du", "d'", "à", "je", "tu", "il", "est", "ce", "que", "combien", "qu'est", "c'est", "s'il", "te", "plaît", "véronique", "hulk", POD);
	private static final List<String> ENGLISH_SMALL = List.of("the", "my", "me", "a", "to", "of", "i", "you", "is", "it", "this", "that", "much", "please", "for", "veronica", "hulk", POD);
	/** Of the orders, once all the above is there: never mistaken for a name that only sounds like them. */
	private static final Set<String> KNOWN_FRENCH = known(true), KNOWN_ENGLISH = known(false);

	private Understanding() {
	}

	private static Set<String> known(boolean french) {
		Set<String> all = new HashSet<>();
		vocabulary(french).forEach(word -> all.addAll(words(word)));
		return all;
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
	 * What is asked in a sentence without the name, typed; null if it makes no sense.
	 *
	 * @param players those who may be named, or null when nobody can be
	 */
	public static Request read(String sentence, boolean french, Collection<String> players) {
		if (players != null) return read(sentence, french, players.stream().map(name -> new Someone(name, "")).toList(), false) instanceof Meant meant ? meant.request : null;
		List<String> words = words(sentence);
		words.removeIf(NOISE::equals);
		if (words.isEmpty()) return new Request(Order.HELLO, "");
		Request request = understand(words, french, false);
		return isAboutMe(request, words) ? new Request(request.order, request.suit, ME) : request;
	}

	private static boolean isAboutMe(Request request, List<String> words) {
		return request != null && request.order.isAboutSomebody() && request.order != Order.ATTACK && words.stream().anyMatch(MYSELF::contains);
	}

	/**
	 * What is asked in a sentence without the name, and of whom; null if it makes no sense.
	 *
	 * @param heard out of the microphone, as {@link BaseUnderstanding#without} leaves it: a name may be nearly right, and whoever is named and cannot be told is
	 *              {@link #SOMEBODY}, never whoever is looked at. What is typed is taken at its word.
	 */
	public static Meant read(String sentence, boolean french, List<Someone> players, boolean heard) {
		List<String> whole = words(sentence), words = new ArrayList<>(whole);
		words.removeIf(NOISE::equals);
		if (words.isEmpty()) return new Meant(new Request(Order.HELLO, ""), List.of());
		List<Named> named = named(words, french, players, heard);
		if (!heard && named.size() > 1 && named.stream().anyMatch(one -> isWritten(sentence, one.who))) named.removeIf(one -> !isWritten(sentence, one.who));
		if (!named.isEmpty()) {
			Request request = named.getFirst().request;
			if (named.size() == 1) return Meant.of(new Request(request.order, request.suit, named.getFirst().who.name()));
			return new Meant(new Request(request.order, request.suit, SOMEBODY), named.stream().map(Named::who).toList());
		}
		Request request = understand(words, french, false);
		if (receiver(whole, request, french, heard) instanceof String receiver) return Meant.of(new Request(Order.WEAR, request.suit, receiver));
		boolean blow = request != null && request.order == Order.REMOTE && Order.isBlow(words);
		if (request == null || !blow && !request.order.isAboutSomebody()) return Meant.of(request);
		if (isAboutMe(request, words)) return Meant.of(new Request(request.order, request.suit, ME));
		String stranger = !heard ? stranger(words, french) : isLost(whole, request, french) ? SOMEBODY : "";
		// The Mark 42 does not strike whoever is looked at when it is told to attack somebody else.
		if (blow) return Meant.of(stranger.isEmpty() ? request : new Request(Order.ATTACK, request.suit, stranger));
		return Meant.of(new Request(request.order, request.suit, stranger));
	}

	/**
	 * Whoever a suit is to be handed to, when it is not whoever speaks: "envoie la mark sept à Tony" while no Tony plays, or "sur lui". Empty for whoever is
	 * looked at, null for nobody else.
	 */
	private static String receiver(List<String> words, Request request, boolean french, boolean heard) {
		if (request == null || request.order != Order.CALL_SUIT || words.stream().noneMatch(word -> GIVING.contains(word) || DRESSING.contains(word)) || words.stream().anyMatch(MYSELF::contains)) return null;
		for (int i = 0; i + 1 < words.size(); i++) {
			String next = words.get(i + 1);
			if (!TO.contains(words.get(i))) continue;
			if (THEM.contains(next)) return "";
			if (NOWHERE.contains(next) || TO.contains(next) || SEEN.contains(next) || BaseUnderstanding.isSmall(next) || explains(request, next, french)) continue;
			if (heard) return SOMEBODY;
			if (next.equals(stranger(words, french))) return next;
		}
		return null;
	}

	/**
	 * Somebody was named, for all one can tell: something was said that the order has no use for, once it had begun. The microphone writes a word it does
	 * not expect as noise, or as another one that sounds like it: "protège le patron" came out as "protège le batteries".
	 */
	private static boolean isLost(List<String> whole, Request request, boolean french) {
		if (isPointing(whole)) return false;
		boolean begun = false;
		for (String word : whole) {
			boolean wanted = !word.equals(NOISE) && (explains(request, word, french) || MARK.contains(word) || SUITS.contains(word));
			if (begun && !wanted && !BaseUnderstanding.isSmall(word)) return true;
			begun |= wanted;
		}
		return false;
	}

	// ------------------------------------------------------------------------------------------------ who is named

	/**
	 * Somebody whose name is in a sentence, and what is asked of them by the rest of it.
	 *
	 * @param exact how many of its words are as they are written
	 * @param own   how many mean nothing else to an assistant
	 * @param real  it is their real name as it is written, and nothing but
	 */
	private record Named(Someone who, Request request, int from, int to, int exact, int own, boolean real) {
		boolean isExact() {
			return exact == to - from;
		}

		boolean isWithin(Named other) {
			return other.from <= from && other.to >= to && other.to - other.from > to - from;
		}
	}

	/** Letter for letter: "Dark_Wolf" is not "DarkWolf_", though they are said the same. */
	private static boolean isWritten(String sentence, Someone who) {
		return Pattern.compile("(^|\\s)" + Pattern.quote(who.name()) + "(?=$|[\\s,;:!?.])", Pattern.CASE_INSENSITIVE).matcher(sentence).find();
	}

	/** Those a sentence may be about: more than one if nobody can tell which. A name may be any word, or a number: only believed when what is left is about somebody. */
	private static List<Named> named(List<String> words, boolean french, List<Someone> players, boolean heard) {
		List<Named> all = new ArrayList<>();
		for (Someone who : players) {
			List<String> real = words(who.name());
			for (List<String> call : who.calls(french)) {
				if ((isNobody(call) || isSuit(call, french)) && (heard || !call.equals(real))) continue;
				for (int at = 0; at + call.size() <= words.size(); at++) if (named(who, call, words, at, french, heard, call.equals(real)) instanceof Named one) all.add(one);
			}
		}
		// "Attaque Dark Wolf" is not about somebody called Wolf, nor "enferme Steve dans la Hulk" about one called Hulk.
		all.removeAll(all.stream().filter(one -> all.stream().anyMatch(one::isWithin)).toList());
		if (all.stream().anyMatch(one -> one.own > 0)) all.removeIf(one -> one.own == 0);
		if (!heard && all.stream().anyMatch(Named::real)) all.removeIf(one -> !one.real);
		// A suit is not sent after somebody, nor closed on them, because their name sounds like that of another.
		boolean careful = heard && all.stream().anyMatch(one -> one.request.order != Order.PROTECT);
		if (!careful) {
			int best = all.stream().mapToInt(one -> one.isExact() ? Integer.MAX_VALUE : one.exact).max().orElse(0);
			all.removeIf(one -> (one.isExact() ? Integer.MAX_VALUE : one.exact) < best);
		}
		all.sort(Comparator.comparingInt((Named one) -> one.isExact() ? 0 : 1).thenComparingInt(one -> -one.exact));
		Set<String> seen = new HashSet<>();
		all.removeIf(one -> !seen.add(one.who.name()));
		return all;
	}

	private static Named named(Someone who, List<String> call, List<String> words, int at, boolean french, boolean heard, boolean real) {
		int exact = 0, own = 0, to = at + call.size();
		for (int i = 0; i < call.size(); i++) {
			String said = words.get(at + i);
			if (said.equals(call.get(i))) exact++;
			else if (!heard || !isNearly(said, call.get(i), french)) return null;
			if (!(french ? KNOWN_FRENCH : KNOWN_ENGLISH).contains(said) && !MARK.contains(said) && !SUITS.contains(said) && !NAMED_SUITS.containsKey(said) && !said.matches("\\d+") && !(french ? FRENCH : ENGLISH).containsKey(said)) own++;
		}
		// That is a suit.
		if (MARK.contains(words.get(to - 1)) && number(words, to, french, true) > 0 || at > 0 && MARK.contains(words.get(at - 1)) && number(words, at, french, true) > 0) return null;
		List<String> rest = new ArrayList<>(words);
		rest.subList(at, to).clear();
		Request request = understand(rest, french, true);
		if (request == null || request.order == Order.CALL_SUIT) {
			// "Donne la mark sept à Tony", "équipe Tony". A name that means something else has to be where a name is: "envoie une armure" is not for somebody called Une.
			String before = at > 0 ? words.get(at - 1) : "";
			boolean dressed = rest.stream().anyMatch(DRESSING::contains) || !french && rest.contains("suit") && rest.contains("up"), given = request != null && rest.stream().anyMatch(word -> GIVING.contains(word) || INSIDE.contains(word));
			if (!dressed && !given || rest.stream().anyMatch(MYSELF::contains) || own == 0 && !TO.contains(before) && !DRESSING.contains(before) && !before.equals("up")) return null;
			if (rest.stream().anyMatch(NO::contains)) return null;
			request = new Request(Order.WEAR, request == null ? "" : request.suit);
		}
		return request != null && request.order.isAboutSomebody() ? new Named(who, request, at, to, exact, own, real) : null;
	}

	/** Whether the microphone may listen for that word instead of one of a name, which it does not know: it is taken for it, and for nothing else. */
	public static boolean standsFor(String word, String wanted, boolean french) {
		List<String> said = words(word), name = words(wanted);
		return said.size() == 1 && name.size() == 1 && !MARK.contains(said.getFirst()) && isNearly(said.getFirst(), name.getFirst(), french);
	}

	/** A microphone may have written that for this part of a name. */
	private static boolean isNearly(String said, String wanted, boolean french) {
		Map<String, Integer> numbers = french ? FRENCH : ENGLISH;
		if (numbers.containsKey(wanted)) return numbers.get(wanted).equals(numbers.get(said));
		if ((french ? KNOWN_FRENCH : KNOWN_ENGLISH).contains(said) && !MARK.contains(said) || (said + wanted).matches(".*\\d.*")) return false;
		// Names are written as one pleases: "Karl" and "Carl", "Filip" and "Philippe".
		return alike(said, wanted) > 0 || Sound.key(wanted).length() > 2 && Sound.key(said).equals(Sound.key(wanted));
	}

	/** One of these, when a sentence tells which and says nothing else; null if it does not. @param heard as for {@link #read} */
	public static Someone choose(String sentence, boolean french, List<Someone> choices, boolean heard) {
		int place = BaseUnderstanding.place(sentence, french, choices.size());
		if (place >= 0) return choices.get(place);
		List<String> words = words(sentence);
		if (words.stream().anyMatch(NO::contains)) return null;
		List<Someone> written = heard ? List.of() : choices.stream().filter(one -> isWritten(sentence, one)).toList();
		if (written.size() == 1) return written.getFirst();
		for (boolean nearly : heard ? new boolean[] {false, true} : new boolean[] {false}) {
			// "Tony deux" is not Tony, though "deux" alone may mean nothing.
			int longest = 0;
			Set<Someone> found = new HashSet<>();
			for (Someone who : choices) for (List<String> call : who.calls(french)) {
				if (call.size() < longest || !isOnly(words, call, french, nearly)) continue;
				if (call.size() > longest) found.clear();
				longest = call.size();
				found.add(who);
			}
			if (!found.isEmpty()) return found.size() == 1 ? found.iterator().next() : null;
		}
		return null;
	}

	/** Nothing but that name, and small words around it. */
	private static boolean isOnly(List<String> words, List<String> call, boolean french, boolean nearly) {
		for (int at = 0; at + call.size() <= words.size(); at++) {
			boolean said = true;
			for (int i = 0; i < words.size() && said; i++) {
				String word = words.get(i);
				said = i < at || i >= at + call.size() ? BaseUnderstanding.isFiller(word) : word.equals(call.get(i - at)) || nearly && isNearly(word, call.get(i - at), french);
			}
			if (said) return true;
		}
		return false;
	}

	/** Whether an assistant that hears that name in an order knows whom it is about, and takes it for nothing else. */
	public static boolean canBeSaid(Someone who, boolean french) {
		String name = String.join(" ", who.spoken(french, word -> false));
		return (french ? Stream.of("protège %s", "attaque %s", "mets %s dans la mark sept") : Stream.of("protect %s", "attack %s", "put %s in the mark seven"))
				.allMatch(order -> read(order.formatted(name), french, List.of(who), true) instanceof Meant meant && meant.request.who.equals(who.name()));
	}

	/** Whoever is looked at is meant, by a word that says so: "le" may be the beginning of a nickname. */
	private static boolean isPointing(List<String> words) {
		return words.stream().anyMatch(word -> SEEN.contains(word) && !ARTICLES.contains(word));
	}

	/** "Protège la mark sept" is about a suit, even with somebody called Mark_7 around. */
	private static boolean isSuit(List<String> call, boolean french) {
		for (int i = 0; i < call.size(); i++) if (call.get(i).matches("mark\\d+") || MARK.contains(call.get(i)) && number(call, i + 1, french, true) > 0) return true;
		return false;
	}

	/** Nobody can be called that and nothing else: one could not be told from whoever is looked at, or from whoever speaks. */
	private static boolean isNobody(List<String> call) {
		return call.stream().allMatch(word -> SEEN.contains(word) || MYSELF.contains(word));
	}

	/** Nobody is pointed at, and there is a word that has nothing to do there: somebody was named who is not playing. Empty if not. */
	private static String stranger(List<String> words, boolean french) {
		Set<String> known = french ? KNOWN_FRENCH : KNOWN_ENGLISH;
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
		// "La mark sept est prête" lends it to nobody.
		int lent = words.indexOf("prete");
		if (lent >= 0 && words.subList(0, lent).stream().anyMatch(word -> MARK.contains(word) || SUITS.contains(word) || word.equals("est") || word.equals("es"))) words.remove(lent);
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

	/** Said along with an order, and nothing by themselves. */
	private static final Set<String> POLITE = Set.of("vite", "vas", "svp", "stp", "merci", "maintenant", "tout", "toute", "suite", "immediatement", "vous", "nous", "ton", "ta", "tes", "votre", "vos", "mes", "une", "des", "avec", "sans", "encore", "bien", "aussi", "donc",
			"alors", "peut", "peux", "pourrais", "pourriez", "veux", "voudrais", "please", "now", "quickly", "right", "away", "your", "our", "can", "could", "would", "want", "with", "and", "again", "just", "thanks", "thank", "pret", "prete", "monsieur", "sir",
			"combien", "comment", "quel", "quelle", "quoi", "est", "reste", "how", "much", "many", "what", "where", "who", "have", "left", "are");

	/**
	 * Whether a sentence is rather meant for a talk than for the order that was made out of it: "quel est le sens de la vie" asks for nobody to be scanned. Only
	 * of use to whoever has somebody to talk to.
	 *
	 * @param heard what the microphone wrote with the words of orders alone, or null when it was typed: without a word it does not know, it is an order
	 */
	public static boolean isTalk(String sentence, String heard, Request request, boolean french) {
		if (request == null) return true;
		if (heard != null && !words(heard).contains(NOISE)) return false;
		int others = 0, told = 0;
		for (String word : words(sentence)) {
			if (word.length() < 3 || word.equals(NOISE) || POLITE.contains(word)) continue;
			if (explains(request, word, french)) told++;
			else if (!BaseUnderstanding.isFiller(word) && !SEEN.contains(word) && !MYSELF.contains(word)) others++;
		}
		return others >= 2 && others >= told;
	}

	/** Whether that word has anything to do with that request, however it was said. */
	static boolean explains(Request request, String word, boolean french) {
		if (!request.suit.isEmpty() && isOfSuit(word, french)) return true;
		return request.order.ways(french).stream().flatMap(way -> way.groups().stream()).flatMap(List::stream).anyMatch(wanted -> alike(word, bare(wanted)) > 0);
	}

	/** Whether that word can be part of what a suit is called. */
	static boolean isOfSuit(String word, boolean french) {
		return MARK.contains(word) || SUITS.contains(word) || NAMED_SUITS.containsKey(word) || word.equals(POD) || ROMAN.containsKey(word) || word.matches("(mark)?\\d+") || (french ? FRENCH : ENGLISH).containsKey(word);
	}

	/** The suit named in a sentence, {@code mark7}; empty if none is. */
	static String suitIn(String sentence, boolean french) {
		return suit(words(sentence), french) instanceof String suit ? suit : "";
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
			// There is no Mark 40: the microphone lost the end of it, and "deux" is the one it loses, or writes "du".
			if (number == 40 && !words.get(i + 1).equals("40")) number = 42;
			if (number > 0) return "mark" + number;
		}
		// "La quarante-trois": big enough not to be anything else.
		for (int i = 0; i < words.size(); i++) {
			int number = number(words, i, french, false);
			if (number == 40 && !words.get(i).equals("40")) number = 42;
			if (number >= 5 && (i == 0 || !Set.of("a", "et", "and", "at").contains(words.get(i - 1)))) return "mark" + number;
		}
		return words.contains(POD) ? "mark7" : null;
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
