package com.mcumod.assistant.travel;

import com.mcumod.assistant.Sound;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Makes a destination out of a sentence: a place by its name, or coordinates, written or said. French or English. No Minecraft here. */
public final class Travel {

	public enum Kind {
		GO, STOP,
		/** Which places there are. */
		WHERE
	}

	/**
	 * @param name  what the place was called, empty for coordinates
	 * @param at    x and z, or x, y and z; null for a place by its name
	 * @param sure  only a pilot is asked that way: a place nobody knows is worth saying so
	 */
	public record Wish(Kind kind, String name, int[] at, boolean sure) {
		private static Wish of(Kind kind) {
			return new Wish(kind, "", null, true);
		}
	}

	private static final int FAR = 30_000_000;
	private static final Pattern WRITTEN = Pattern.compile("(?<![\\p{L}\\d.])([-−]?\\s?\\d{1,8})(?:[.,]\\d+)?(?![\\p{L}\\d])");
	private static final Pattern STOP = Pattern.compile("(arrete|arreter|coupe|couper|annule|annuler|desactive|desactiver|stoppe|stop|cancel|disengage|disable|abort|end)( \\w+){0,2} (pilote automatique|pilotage automatique|autopilote|autopilot|auto pilot|auto pilote|trajet|voyage|cap|course|trip|travel|route|journey)");
	private static final Pattern WHERE = Pattern.compile("(quels?|quelles?|liste|donne|dis|which|what|list)( \\w+){0,3} (destinations?|points? d ?interets?|points? interets?|lieux|waypoints?|places)( \\w+){0,4}|ou (peux|peut|pouvons) (tu|on|nous|vous) (m |nous |me )?(emmener|aller)|where can (you|we) (take|go|fly)( \\w+)?");
	/** Only said to a pilot, and what comes next is where to. */
	private static final Pattern SURE = Pattern.compile("(?:(?:active|activer|enclenche|mets|engage|enable|start|set) )?(?:le |the )?(?:pilote automatique|pilotage automatique|autopilote|autopilot|auto pilot|auto pilote)(?: |$)"
			+ "|(?:mets |met |mettre |set )?(?:le |a |the )?(?:cap|course|heading)(?= )|(?:destination|direction)(?= )"
			+ "|(?:emmene|emmenez|emmener|conduis|conduisez|conduire|amene|amenez|ramene|ramenez|menez|guide|guidez|transporte|depose|deposez|take|fly|bring|guide|get)(?: moi| nous| me| us)(?= )"
			+ "|(?:peux tu |tu peux |can you |could you |please )?(?:m |nous )(?:emmener|emmene|conduire|amener|ramener|deposer)(?= )");
	/** Said of other things too: only with a place that is known. */
	private static final Pattern MAYBE = Pattern.compile("(?:on )?(?:va|vas|vole|voler|aller|allons|volons|rentre|rentrons|retourne|retournons|go|fly|head|return|let us go|lets go)(?= )");
	private static final Set<String> TO = Set.of("a", "au", "aux", "vers", "jusqu", "jusque", "chez", "sur", "en", "pour", "to", "for", "towards", "toward", "at", "until");
	private static final Set<String> SMALL = Set.of("le", "la", "les", "l", "d", "de", "du", "des", "mon", "ma", "mes", "notre", "nos", "the", "my", "our", "of", "point", "waypoint", "lieu", "place", "interet", "nomme", "appele", "called", "named", "coordonnees", "coordonnee",
			"coordinates", "coords", "position", "s", "il", "te", "vous", "plait", "please", "stp", "svp", "maintenant", "now", "x", "y", "z", "unk");
	/** None of these is a place: somebody else understands them. */
	private static final Set<String> SUITS = Set.of("mark", "marc", "marque", "armure", "armures", "suit", "suits", "armor", "armour", "hulkbuster");
	/** What a map calls it, and what one says. */
	private static final List<Set<String>> SAME = List.of(Set.of("bed", "lit"), Set.of("home", "maison", "house", "moi", "domicile"), Set.of("death", "mort", "tombe"), Set.of("village", "town"), Set.of("mine", "mines"), Set.of("portal", "portail"));

	private static final Map<String, Integer> FRENCH = Map.ofEntries(Map.entry("zero", 0), Map.entry("un", 1), Map.entry("une", 1), Map.entry("deux", 2), Map.entry("trois", 3), Map.entry("quatre", 4), Map.entry("cinq", 5), Map.entry("six", 6), Map.entry("sept", 7),
			Map.entry("huit", 8), Map.entry("neuf", 9), Map.entry("dix", 10), Map.entry("onze", 11), Map.entry("douze", 12), Map.entry("treize", 13), Map.entry("quatorze", 14), Map.entry("quinze", 15), Map.entry("seize", 16),
			Map.entry("vingt", 20), Map.entry("vingts", 20), Map.entry("trente", 30), Map.entry("quarante", 40), Map.entry("cinquante", 50), Map.entry("soixante", 60));
	private static final Map<String, Integer> ENGLISH = Map.ofEntries(Map.entry("zero", 0), Map.entry("one", 1), Map.entry("two", 2), Map.entry("three", 3), Map.entry("four", 4), Map.entry("five", 5), Map.entry("six", 6), Map.entry("seven", 7), Map.entry("eight", 8),
			Map.entry("nine", 9), Map.entry("ten", 10), Map.entry("eleven", 11), Map.entry("twelve", 12), Map.entry("thirteen", 13), Map.entry("fourteen", 14), Map.entry("fifteen", 15), Map.entry("sixteen", 16), Map.entry("seventeen", 17), Map.entry("eighteen", 18),
			Map.entry("nineteen", 19), Map.entry("twenty", 20), Map.entry("thirty", 30), Map.entry("forty", 40), Map.entry("fifty", 50), Map.entry("sixty", 60), Map.entry("seventy", 70), Map.entry("eighty", 80), Map.entry("ninety", 90));

	/** What {@link #isHalt} means. */
	public static final Wish HALT = Wish.of(Kind.STOP);

	private Travel() {
	}

	/** Only with a pilot at work: anybody else may be told so too. */
	public static boolean isHalt(String sentence) {
		return plain(sentence).matches("(stop|arrete|arrete toi|arretez|halte|halt|on s arrete|stoppe|stop there|stop here|arrete la)");
	}

	/** Every word a microphone has to expect for it, names of places aside. */
	public static List<String> vocabulary(boolean french) {
		return french ? List.of("pilote", "automatique", "emmène", "conduis", "ramène", "cap", "direction", "destination", "destinations", "coordonnées", "vers", "jusqu'à", "au", "aux", "chez", "annule", "arrête", "trajet", "quelles", "lieux",
				"moins", "zéro", "onze", "douze", "treize", "quatorze", "quinze", "seize", "vingt", "trente", "quarante", "cinquante", "soixante", "cent", "cents", "mille", "et", "maison", "lit", "village", "mine", "portail", "mort")
				: List.of("autopilot", "pilot", "course", "heading", "head", "towards", "destination", "destinations", "coordinates", "cancel", "abort", "trip", "minus", "negative", "zero", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen",
				"seventeen", "eighteen", "nineteen", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety", "hundred", "thousand", "and", "house", "bed", "village", "mine", "portal", "death", "places");
	}

	/** @param sentence without the name of the assistant; null if it is about something else */
	public static Wish read(String sentence, boolean french) {
		String said = plain(sentence);
		if (STOP.matcher(said).find()) return Wish.of(Kind.STOP);
		if (WHERE.matcher(said).find()) return Wish.of(Kind.WHERE);
		Matcher sure = SURE.matcher(said), maybe = MAYBE.matcher(said);
		boolean isSure = sure.find() && (sure.start() == 0 || said.substring(0, sure.start()).split(" ").length <= 3), isMaybe = !isSure && maybe.find() && maybe.start() == 0;
		if (!isSure && !isMaybe) return null;
		List<String> rest = new ArrayList<>(List.of(said.substring(isSure ? sure.end() : maybe.end()).strip().split(" ")));
		rest.removeIf(String::isEmpty);
		if (rest.stream().anyMatch(SUITS::contains)) return null;
		int[] at = written(sentence);
		if (at == null) at = spoken(rest, french);
		// "Deux cents" and "descends" sound the same: the numbers around it tell.
		if (at == null && french) at = spoken(List.of(String.join(" ", rest).replaceAll("\\b(descends?|de cents?|des cents?)\\b", "deux cent").split(" ")), true);
		if (at != null) return new Wish(Kind.GO, "", at, true);
		// "Amène moi la mark sept", "take me out": to a place, or not at all.
		boolean to = !rest.isEmpty() && TO.contains(rest.getFirst()) || isSure && (said.contains("pilot") || said.contains("destination") || said.contains("direction"));
		if (!to) return null;
		while (!rest.isEmpty() && (TO.contains(rest.getFirst()) || SMALL.contains(rest.getFirst()))) rest.removeFirst();
		while (!rest.isEmpty() && SMALL.contains(rest.getLast()) && !rest.getLast().equals("moi")) rest.removeLast();
		String name = String.join(" ", rest);
		if (name.isEmpty()) name = said.contains("chez moi") ? "moi" : "";
		return new Wish(Kind.GO, name, null, isSure);
	}

	static String plain(String sentence) {
		return Sound.plain(sentence).replaceAll("[^a-z0-9]+", " ").strip();
	}

	// ------------------------------------------------------------------------------------------------ coordinates

	/** Two or three numbers written one after the other. */
	private static int[] written(String sentence) {
		List<Integer> all = new ArrayList<>();
		Matcher matcher = WRITTEN.matcher(sentence.replaceAll("(?i)\\b([xyz])\\s*[:=]?\\s*(?=[-−]?\\s?\\d)", " "));
		while (matcher.find()) all.add(Integer.parseInt(matcher.group(1).replace('−', '-').replace(" ", "")));
		return place(all);
	}

	private static int[] place(List<Integer> all) {
		if (all.size() != 2 && all.size() != 3 || Math.abs((long) all.getFirst()) > FAR || Math.abs((long) all.getLast()) > FAR) return null;
		return all.stream().mapToInt(i -> i).toArray();
	}

	/** The same out of words: "mille deux cents moins trois cents". A number ends where the next word cannot belong to it. */
	static int[] spoken(List<String> words, boolean french) {
		List<Integer> all = new ArrayList<>();
		for (int at = 0; at < words.size(); ) {
			boolean below = words.get(at).equals("moins") || words.get(at).equals("minus") || words.get(at).equals("negative");
			int[] number = number(words, below ? at + 1 : at, french);
			if (number == null) {
				if (!all.isEmpty() && !SMALL.contains(words.get(at)) && !words.get(at).equals("et") && !words.get(at).equals("and")) return null;
				at++;
				continue;
			}
			all.add(below ? -number[0] : number[0]);
			at = number[1];
		}
		return place(all);
	}

	/** Value, and where it ends; null if none begins there. */
	private static int[] number(List<String> words, int from, boolean french) {
		Map<String, Integer> known = french ? FRENCH : ENGLISH;
		String hundred = french ? "cent" : "hundred", thousand = french ? "mille" : "thousand";
		// Of thousands, and what is under a hundred of the part being said.
		int thousands = 0, hundreds = 0, small = 0, at = from;
		boolean any = false, inThousands = false, inHundreds = false, closed = false;
		for (; at < words.size(); at++) {
			String word = words.get(at);
			if (word.equals("cents")) word = "cent";
			if (word.matches("\\d{1,8}")) {
				if (any) break;
				return new int[]{Integer.parseInt(word), at + 1};
			}
			if (word.equals(thousand)) {
				if (inThousands) break;
				thousands = any ? hundreds + small : 1;
				hundreds = small = 0;
				inThousands = any = true;
				inHundreds = closed = false;
			} else if (word.equals(hundred)) {
				if (inHundreds || small > 9) break;
				hundreds = 100 * Math.max(1, small);
				small = 0;
				inHundreds = any = true;
				closed = false;
			} else if (known.containsKey(word)) {
				int value = known.get(word);
				if (closed) break;
				if (small == 0) {
					small = value;
					// "Dix-sept", "vingt et un": more may come.
					closed = value == 0 || value > 10 && value < 20;
				} else if (french && small == 4 && value == 20) small = 80;
				else if (small == 10 && french && value >= 7 && value <= 9) {
					small += value;
					closed = true;
				} else if (small >= 20 && value < 10 || french && (small == 60 || small == 80) && value < 20) {
					small += value;
					closed = value != 10;
				} else if (french && (small == 70 || small == 90) && value >= 7 && value <= 9) {
					small += value;
					closed = true;
				} else break;
				any = true;
			} else if ((word.equals("et") || word.equals("and")) && any && at + 1 < words.size() && known.containsKey(words.get(at + 1)) && (word.equals("et") ? small >= 20 && known.get(words.get(at + 1)) % 10 == 1 : inHundreds && small == 0)) {
				continue;
			} else break;
		}
		return any ? new int[]{thousands * 1000 + hundreds + small, at} : null;
	}

	// ------------------------------------------------------------------------------------------------ places

	/** The one that was meant, the nearest one of that name in that world before any other; null if none is called so. */
	public static Spot choose(String name, Collection<Spot> spots, String world, double x, double z) {
		String wanted = plain(name);
		if (wanted.isEmpty()) return null;
		int best = 0;
		List<Spot> found = new ArrayList<>();
		for (Spot spot : spots) {
			int like = like(wanted, plain(spot.name()));
			if (like == 0 || like < best) continue;
			if (like > best) found.clear();
			best = like;
			found.add(spot);
		}
		return found.stream().min(Comparator.comparing((Spot spot) -> !spot.world().equals(world)).thenComparingDouble(spot -> spot.from(x, z))).orElse(null);
	}

	/** How sure it is that this is that place, 0 if it is not. */
	private static int like(String wanted, String name) {
		if (name.isEmpty()) return 0;
		if (name.equals(wanted)) return 5;
		List<String> said = meaning(wanted), called = meaning(name);
		if (called.isEmpty() || said.isEmpty()) return 0;
		if (said.equals(called)) return 5;
		if (same(said, called)) return 4;
		if (called.containsAll(said)) return 3;
		if (said.size() == called.size()) {
			for (int i = 0; i < said.size(); i++) if (!nearly(said.get(i), called.get(i))) return 0;
			return 2;
		}
		return 0;
	}

	private static List<String> meaning(String name) {
		List<String> words = new ArrayList<>(List.of(name.split(" ")));
		if (words.size() > 1) words.removeIf(word -> (SMALL.contains(word) || TO.contains(word)) && word.length() > 1 || word.equals("l") || word.equals("d"));
		return words;
	}

	private static boolean same(List<String> a, List<String> b) {
		if (a.size() != b.size()) return false;
		for (int i = 0; i < a.size(); i++) {
			String one = a.get(i), other = b.get(i);
			if (!one.equals(other) && SAME.stream().noneMatch(words -> words.contains(one) && words.contains(other))) return false;
		}
		return true;
	}

	private static boolean nearly(String said, String name) {
		if (said.equals(name)) return true;
		if ((said + name).matches(".*\\d.*") || name.length() < 4) return false;
		return Sound.distance(said, name) <= (name.length() > 6 ? 2 : 1) || Sound.key(name).length() > 2 && Sound.key(said).equals(Sound.key(name));
	}
}
