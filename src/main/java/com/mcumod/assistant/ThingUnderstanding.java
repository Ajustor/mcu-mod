package com.mcumod.assistant;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * What is asked about things one can hold: to have so many made, or how many are left. Asked after {@link BaseUnderstanding}, which knows the
 * names its owner gave. The names of things are those of the game, in its language: only the game of whoever speaks knows them. No Minecraft here.
 */
public final class ThingUnderstanding {

	private static final List<String> FRENCH_MAKE = words("fabrique|fabriques|fabriquez|fabriquer|construis|construisez|construire|produis|produire|forge|forger|crafte|craftes|crafter|craft|cuis|cuire|taille|tailler"),
			ENGLISH_MAKE = words("make|manufacture|produce|construct|build|forge|craft|smelt|cook|bake"),
			FRENCH_LEFT = words("combien|reste|restent|stock|stocks|réserve"), ENGLISH_LEFT = words("many|much|left|remaining|stock"),
			FRENCH_ALONG = words("coffre|coffres|réseau|pièce|pièces|exemplaire|exemplaires|avons|avez|as|ai|base"), ENGLISH_ALONG = words("how|have|got|has|chest|chests|network|storage|base|pieces|are|is|more"),
			PILES = words("pile|piles|stack|stacks");
	private static final Set<String> REFUSALS = Set.of("ne", "pas", "jamais", "not", "dont", "never");
	private static final List<String> FRENCH_YES = words("oui|ouais|vas|vas-y|ok|okay|accord|confirme|confirmé|lance|go|parfait|bien"), ENGLISH_YES = words("yes|yeah|yep|ok|okay|sure|go|confirm|confirmed|do|ahead|please|fine"),
			FRENCH_NO = words("non|pas|annule|annuler|laisse|oublie|arrête|stop|attends"), ENGLISH_NO = words("no|nope|not|dont|cancel|forget|stop|nevermind|wait");
	private static final int PILE = 64;

	/**
	 * @param make  they are to be made; otherwise one wants to know how many there are
	 * @param count 1 when none was said
	 * @param ids   what may be meant, closest first; empty when nothing goes by that name
	 * @param said  that name
	 */
	public record Asked(boolean make, int count, List<String> ids, String said) {
	}

	/** Everything there is, by the words of its name. */
	public static final class Names {

		private final Map<String, List<Set<String>>> byId = new HashMap<>();
		private final Set<String> all = new LinkedHashSet<>();

		public void add(String id, String name) {
			Set<String> words = new LinkedHashSet<>();
			for (String word : BaseUnderstanding.plainWords(name)) if (!BaseUnderstanding.isSmall(word)) words.add(single(word));
			if (words.isEmpty()) return;
			byId.computeIfAbsent(id, key -> new ArrayList<>()).add(words);
			all.addAll(words);
		}

		/** Those all these words belong to: what is called just that, or else whatever has them in its name, the shortest first. */
		List<String> find(Collection<String> said, boolean exactly) {
			List<String> wanted = new ArrayList<>();
			for (String word : said) {
				String one = single(word);
				if (!all.contains(one) && word.endsWith("es")) one = word.substring(0, word.length() - 2); // torches
				if (!all.contains(one)) one = all.stream().filter(other -> Understanding.alike(word, other) > 0).min(Comparator.comparingInt((String other) -> Sound.distance(word, other)).thenComparing(other -> other)).orElse(null);
				if (one == null) return List.of();
				wanted.add(one);
			}
			record Found(String id, int more) {
			}
			List<Found> found = new ArrayList<>();
			byId.forEach((id, names) -> names.stream().filter(name -> name.containsAll(wanted)).mapToInt(name -> name.size() - Set.copyOf(wanted).size()).min().ifPresent(more -> found.add(new Found(id, more))));
			boolean exact = exactly && found.stream().anyMatch(one -> one.more == 0);
			return found.stream().filter(one -> !exact || one.more == 0).sorted(Comparator.comparingInt(Found::more).thenComparing(Found::id)).map(Found::id).toList();
		}
	}

	private ThingUnderstanding() {
	}

	private static List<String> words(String all) {
		return List.of(all.split("\\|"));
	}

	private static boolean has(List<String> some, String word) {
		return some.stream().anyMatch(one -> Sound.plain(one).equals(word));
	}

	private static String single(String word) {
		return word.length() > 3 && (word.endsWith("s") || word.endsWith("x")) ? word.substring(0, word.length() - 1) : word;
	}

	/** Every word it takes besides the names, as a dictionary writes them. */
	public static List<String> vocabulary(boolean french) {
		List<String> all = new ArrayList<>(PILES);
		for (List<String> some : french ? List.of(FRENCH_MAKE, FRENCH_LEFT, FRENCH_ALONG, FRENCH_YES, FRENCH_NO) : List.of(ENGLISH_MAKE, ENGLISH_LEFT, ENGLISH_ALONG, ENGLISH_YES, ENGLISH_NO)) all.addAll(some);
		return all;
	}

	/** Those of yes and no alone. */
	public static List<String> answers(boolean french) {
		return Stream.concat((french ? FRENCH_YES : ENGLISH_YES).stream(), (french ? FRENCH_NO : ENGLISH_NO).stream()).toList();
	}

	/** The words of a name, as they are written. */
	public static List<String> spoken(String name) {
		return BaseUnderstanding.cut(name);
	}

	/** What the microphone writes for these, now that it knows the name of every thing: they sound the same. Tried with the French model of Vosk. */
	private static final Map<Pattern, String> SOUNDS = Map.of(
			Pattern.compile("\\b(?:meule|mes|mais) rest(?:ent|es?)\\b"), "me reste",
			Pattern.compile("\\bcombien deux\\b"), "combien de",
			Pattern.compile("\\boù (?:harnais|enlève|en lait)(?= l)"), "où en est",
			Pattern.compile("\\b(fabriques?|craftes?|construis|cuis|fais) di[st]\\b"), "$1 dix");

	/** A sentence that was heard, as it was meant. */
	public static String heard(String said, boolean french) {
		if (!french) return said;
		for (Map.Entry<Pattern, String> one : SOUNDS.entrySet()) said = one.getKey().matcher(said).replaceAll(one.getValue());
		return said;
	}

	/** Null when that is about no such thing. */
	public static Asked read(String sentence, boolean french, Names names) {
		List<String> words = BaseUnderstanding.plainWords(sentence);
		if (words.stream().anyMatch(REFUSALS::contains)) return null;
		List<String> make = french ? FRENCH_MAKE : ENGLISH_MAKE, left = french ? FRENCH_LEFT : ENGLISH_LEFT, along = french ? FRENCH_ALONG : ENGLISH_ALONG;
		boolean asks = words.stream().anyMatch(word -> has(left, word)), makes = !asks && words.stream().anyMatch(word -> has(make, word));
		if (!asks && !makes || asks && BaseUnderstanding.isOrder(sentence, french)) return null;
		int count = 0;
		boolean piles = false;
		List<String> rest = new ArrayList<>(), whole = new ArrayList<>(); // along with "chest", which is a place or a thing
		for (int i = 0; i < words.size(); i++) {
			String word = words.get(i);
			if (makes && rest.isEmpty() && count == 0 && !BaseUnderstanding.isSmall(word) && number(words, i, french) instanceof Numbers.Found number) {
				count = number.value();
				i += number.length() - 1;
			} else if (has(PILES, word)) piles = true;
			else if (!BaseUnderstanding.isSmall(word) && !has(makes ? make : left, word) && !word.equals("unk")) {
				if (!has(along, word)) rest.add(word);
				if (!has(along, word) || names.all.contains(single(word))) whole.add(word);
			}
		}
		if (whole.isEmpty()) return null;
		List<String> found = names.find(whole, makes);
		if (found.isEmpty() && !rest.isEmpty()) found = names.find(rest, makes);
		if (rest.isEmpty()) rest = whole;
		return new Asked(makes, Math.max(1, count) * (piles ? PILE : 1), found, String.join(" ", rest));
	}

	/** "Deux cent cinquante" too. */
	private static Numbers.Found number(List<String> words, int at, boolean french) {
		if (words.get(at).matches("\\d{1,4}")) return new Numbers.Found(Integer.parseInt(words.get(at)), 1);
		Numbers.Found first = Numbers.read(words, at, french);
		if (first == null) return null;
		int next = at + first.length(), hundreds = first.value() == 100 ? 1 : first.value();
		if (first.value() != 100) {
			if (next >= words.size() || !Arrays.asList("cent", "cents", "hundred").contains(words.get(next)) || first.value() > 99) return first;
			next++;
		}
		if (!french && next < words.size() && words.get(next).equals("and")) next++;
		Numbers.Found more = next < words.size() ? Numbers.read(words, next, french) : null;
		boolean adds = more != null && more.value() < 100;
		return new Numbers.Found(hundreds * 100 + (adds ? more.value() : 0), next - at + (adds ? more.length() : 0));
	}

	/** Yes, no, or null when the sentence is about something else. */
	public static Boolean agrees(String sentence, boolean french) {
		List<String> words = BaseUnderstanding.plainWords(sentence);
		if (words.isEmpty() || words.size() > 5) return null;
		List<String> yes = french ? FRENCH_YES : ENGLISH_YES, no = french ? FRENCH_NO : ENGLISH_NO;
		if (!words.stream().allMatch(word -> has(yes, word) || has(no, word) || word.equals("est") || word.equals("is") || word.equals("thanks") || BaseUnderstanding.isSmall(word))) return null;
		if (words.stream().anyMatch(word -> has(no, word))) return false;
		return words.stream().anyMatch(word -> has(yes, word)) ? true : null;
	}
}
