package com.mcumod.assistant;

import com.mcumod.assistant.BaseRequest.Kind;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Makes a request for a base out of a sentence, with the names its owner gave to things. Asked before {@link Understanding}, whose orders are
 * about whoever speaks. A door that opens by mistake is worse than an order to be said again: every word has to have a meaning, or nothing is
 * done. No Minecraft here.
 */
public final class BaseUnderstanding {

	// ------------------------------------------------------------------------------------------------ words, with their accents: the microphone listens for these

	/** Ways to say it: groups of words worth the same, one of each needed, in any order. */
	private static final Map<Kind, List<Order.Way>> FRENCH = new LinkedHashMap<>(), ENGLISH = new LinkedHashMap<>();

	static {
		FRENCH.put(Kind.ON, ways("ouvre|ouvres|ouvrez|ouvrir|rouvre|rouvrir|allume|allumes|allumez|allumer|rallume|rallumer|active|actives|activez|activer|réactive|enclenche|enclencher|démarre|démarrez|démarrer|lance|lancez|lancer|déclenche|déclencher|branche|brancher",
				"mets|met|mettre|mettez marche|route|service", "fais|fait|faire tourner|marcher|fonctionner|sonner"));
		FRENCH.put(Kind.OFF, ways("ferme|fermes|fermez|fermer|referme|refermer|éteins|éteint|éteignez|éteindre|coupe|coupes|coupez|couper|désactive|désactivez|désactiver|arrête|arrêtes|arrêtez|arrêter|stoppe|stopper|stop|débranche|débrancher",
				"mets|met|mettre|mettez arrêt"));
		FRENCH.put(Kind.TOGGLE, ways("bascule|basculer|inverse|inverser|actionne|actionnez|actionner|appuie|appuyer|appuyez"));
		FRENCH.put(Kind.LEVEL, ways("mets|met|mettre|mettez|règle|réglez|régler|monte|montez|monter|baisse|baissez|baisser|augmente|augmenter|diminue|diminuer|réduis|réduire|pousse|pousser|passe|passer|ajuste|ajuster"));
		ENGLISH.put(Kind.ON, ways("open|activate|enable|start|launch|trigger|engage", "turn|switch|power|put|flip on", "power|start|fire up", "on"));
		ENGLISH.put(Kind.OFF, ways("close|shut|deactivate|disable|disengage|stop|cut|kill", "turn|switch|power|put|flip|shut off", "shut|power down", "off"));
		ENGLISH.put(Kind.TOGGLE, ways("toggle|flip|press|push|switch"));
		ENGLISH.put(Kind.LEVEL, ways("set|dim|raise|lower|adjust|increase|decrease|reduce|bring|put", "turn up|down"));
	}

	/** One wants to know. The first are all it takes to ask; those of the second list only go along with a name. */
	private static final List<String> FRENCH_ASKS = words("état|statut|rapport|bilan|diagnostic|comment|où|quelles|quels|quel|quelle|combien|donne|donner|dis|dire|montre|montrer|affiche|vérifie|vérifier|regarde|lis|lire|liste|niveau|vitesse|charge|sont|est"),
			FRENCH_TELLS = words("capacité|mesure|mesures|contient|contenu|tourne|tournent|marche|marchent|fonctionne|fonctionnent|reste|indique|ouvert|ouverte|ouvertes|fermée|fermées|allumée|allumées|éteinte|éteintes|activée|désactivée|plein|pleine|vide|tours|tour|minute|quantité|puissance|production|surcharge|température|va|vont|vas"),
			ENGLISH_ASKS = words("state|status|report|diagnostic|how|what|which|where|tell|show|check|read|list|level|speed|charge|is|are"),
			ENGLISH_TELLS = words("reading|much|many|fast|long|open|opened|closed|running|working|turning|spinning|full|empty|left|remaining|doing|amount|output|contents|inside|contain|contains|capacity|power|temperature|overloaded|going");
	/** Alone, they leave open what is asked. */
	private static final Set<String> NEUTRAL = plain("combien|quel|quelle|quels|quelles|reste|est|sont|how|much|many|what|which|left|remaining|is|are");
	private static final Set<String> COPULA = plain("est|sont|is|are"), MODAL = plain("peux|peut|pouvez|pourrais|pourriez|veux|voudrais|faut|can|could|would|will|want|need|please");
	private static final List<String> FRENCH_WRONG = words("problème|problèmes|souci|soucis|alerte|alertes|panne|pannes"), ENGLISH_WRONG = words("problem|problems|trouble|troubles|alert|alerts|wrong|failure|failures"),
			FRENCH_BASE = words("base|maison|bâtiment|repaire|laboratoire|installation|installations"), ENGLISH_BASE = words("base|house|home|building|lab|facility|place");
	private static final List<String> FRENCH_RUN = words("lance|lancez|lancer|exécute|exécuter|démarre|démarrer|active|activez|activer|enclenche|enclencher|déclenche|déclencher|passe|passer|passez|mets|met|mettre|fais|commence|commencer"),
			ENGLISH_RUN = words("run|start|launch|begin|execute|activate|trigger|engage|do|go|set|switch|enter");
	private static final List<String> FRENCH_ROUTINE = words("mode|routine|programme|séquence|protocole|scénario"), ENGLISH_ROUTINE = words("mode|routine|program|sequence|protocol|scenario");
	/** Along with {@link BaseRequest#MACHINES}. */
	private static final List<List<String>> FRENCH_MACHINES = List.of(words("générateur|générateurs|réacteur|réacteurs|centrale"), words("moteur|moteurs"), words("coffre|coffres|stock|stocks"), words("batterie|batteries|accumulateur|accumulateurs|réserve|réserves")),
			ENGLISH_MACHINES = List.of(words("generator|generators|reactor|reactors"), words("motor|motors|engine|engines"), words("chest|chests|stock|stocks"), words("battery|batteries|reserve|reserves"));
	/** Of a production line: to have a suit made, what that is called, to stop it, and what is asked about it. */
	private static final List<String> FRENCH_MAKE = words("fabrique|fabriques|fabriquez|fabriquer|construis|construisez|construire|produis|produire|forge|forger"), ENGLISH_MAKE = words("make|manufacture|produce|construct|build|forge"),
			FRENCH_MAKING = words("fabrication|production|chaîne|assemblage"), ENGLISH_MAKING = words("manufacturing|making|production|assembly|line"),
			FRENCH_CEASE = words("arrête|arrêtes|arrêtez|arrêter|stoppe|stopper|stop|annule|annulez|annuler|interromps|interrompre|cesse|cesser|abandonne|abandonner"), ENGLISH_CEASE = words("stop|cancel|abort|halt|end|cease"),
			FRENCH_FAR = words("temps|avancement|avance|finie|fini|terminée|prête|bientôt"), ENGLISH_FAR = words("far|progress|time|done|finished|ready|along|soon");
	/** A suit is to wait in a machine, which may be called what it is; and what comes before where. */
	private static final List<String> FRENCH_READY = words("prépare|prépares|préparez|préparer"), ENGLISH_READY = words("prepare|ready"),
			FRENCH_PLATFORM = words("plateforme|plateformes"), ENGLISH_PLATFORM = words("platform|platforms"), FRENCH_RING = words("anneau|passerelle"), ENGLISH_RING = words("ring|walkway");
	private static final Set<String> MACHINE = plain("enfilage|suit|armor|armour|station|get|the"), WHERE = plain("sur|dans|à|au|aux|vers|on|onto|in|at|to");
	/** What people have in their homes, named or not: one of these is never for the assistant in their ear. */
	private static final Set<String> THINGS = plain("porte|portes|portail|portails|lumière|lumières|lampe|lampes|éclairage|grille|grilles|volet|volets|store|stores|trappe|trappes|pont|ascenseur|ventilation|chauffage|alarme|sirène|pompe|pompes|door|doors|gate|gates|light|lights|lamp|lamps|lighting|blinds|trapdoor|bridge|elevator|lift|heating|alarm|siren|pump|pumps");
	private static final Set<String> SUITS = plain("armures|suits|armors|armours|marks"), SUIT = plain("armure|suit|armor|armour|mark|marc|marque|marks|pod"), MANY = plain("les|des|mes|nos|ces|tes|vos|aux"), EVERY = plain("tout|tous|toute|toutes|chaque|all|every|each|both");

	/** Before how much; what is said of it without a number, see {@link Sentence#much}. */
	private static final Set<String> TO = plain("à|au|sur|to|at|niveau|level|puissance|intensité|force"), AMOUNTS = plain("niveau|vitesse|puissance|intensité|force|luminosité|level|speed|power|brightness|intensity");
	private static final Map<String, Integer> MUCH = Map.ofEntries(Map.entry("maximum", 15), Map.entry("max", 15), Map.entry("fond", 15), Map.entry("full", 15), Map.entry("moitie", 8), Map.entry("half", 8), Map.entry("minimum", 1), Map.entry("min", 1));
	private static final List<String> FRENCH_LEVELS = words("maximum|fond|moitié|minimum|pour|cent|niveau|puissance"), ENGLISH_LEVELS = words("maximum|full|half|minimum|percent|level|power");

	private static final Set<String> REFUSALS = plain("ne|pas|jamais|plus|not|dont|never|without|sans");
	/** They mean nothing here. In both languages: things may be named in the other one. */
	private static final Set<String> FILLERS = plain("le|la|les|l|un|une|de|du|des|d|à|au|aux|en|et|sur|dans|pour|par|avec|mon|ma|mes|ton|ta|tes|notre|nos|votre|vos|son|sa|ses|leur|ce|cet|cette|ces|ça|cela|moi|toi|nous|vous|me|te|se|je|tu|il|elle|ils|elles|on|lui|y|que|qui|si"
			+ "|plaît|stp|svp|merci|maintenant|suite|vite|là|ici|aussi|encore|bien|alors|donc|bon|allez|ok|okay|euh|hein|oui|fais|faire|peux|peut|pouvez|pourrais|pourriez|veux|voudrais|faut|tout|tous|toute|toutes|chaque|relais|capteur"
			+ "|the|a|an|of|to|in|at|for|from|with|and|my|our|your|his|her|its|this|that|these|those|us|you|i|it|we|please|now|just|then|so|hey|yes|can|could|would|will|want|need|let|lets|up|down|out|over|there|here|all|every|each|both|some|any|if|whether|do|does|relay|sensor|thanks");
	private static final List<String> FRENCH_SMALL = words("des|dans|sur|pour|toutes|tous|les|mes|et|première|premier|deuxième|troisième|dernière|dernier|celle|celui|peux|veux"), ENGLISH_SMALL = words("the|in|on|off|of|all|both|and|first|second|third|last|one|can|could");
	private static final List<List<String>> PLACES = List.of(words("premier|première|first"), words("deuxième|second|seconde"), words("troisième|third"));
	private static final Set<String> LAST = plain("dernier|dernière|last"), THAT_ONE = plain("celle|celui|ceux|celles|one|ones|deux|two");

	/** What the microphone writes for a word it does not know. */
	private static final String NOISE = "unk", PERCENT = "pourcent";
	/** The name of the assistant comes among the first words, or last. */
	private static final int NAME_WITHIN = 3;

	/** Never mistaken for something that only looks like them. */
	private static final Set<String> KNOWN_FRENCH = everything(true), KNOWN_ENGLISH = everything(false);

	private BaseUnderstanding() {
	}

	private static List<String> words(String all) {
		return List.of(all.split("\\|"));
	}

	private static Set<String> plain(String all) {
		return plain(words(all));
	}

	private static Set<String> plain(Collection<String> all) {
		return Set.copyOf(all.stream().map(Sound::plain).toList());
	}

	private static List<Order.Way> ways(String... ways) {
		return Arrays.stream(ways).map(way -> new Order.Way(Arrays.stream(way.split(" ")).map(BaseUnderstanding::words).toList())).toList();
	}

	private static Set<String> everything(boolean french) {
		Set<String> all = new HashSet<>(plain(vocabulary(french)));
		all.addAll(FILLERS);
		all.addAll(REFUSALS);
		return all;
	}

	/** Every word it has to know to follow what is said to a base, as they are written in a dictionary; without the names. */
	public static Set<String> vocabulary(boolean french) {
		Set<String> all = new LinkedHashSet<>();
		(french ? FRENCH : ENGLISH).values().forEach(ways -> ways.forEach(way -> way.groups().forEach(all::addAll)));
		for (List<String> some : french ? List.of(FRENCH_ASKS, FRENCH_TELLS, FRENCH_WRONG, FRENCH_BASE, FRENCH_RUN, FRENCH_ROUTINE, FRENCH_LEVELS, FRENCH_SMALL, List.of("armures"), FRENCH_MAKE, FRENCH_MAKING, FRENCH_CEASE, FRENCH_FAR, FRENCH_READY, FRENCH_PLATFORM, FRENCH_RING)
				: List.of(ENGLISH_ASKS, ENGLISH_TELLS, ENGLISH_WRONG, ENGLISH_BASE, ENGLISH_RUN, ENGLISH_ROUTINE, ENGLISH_LEVELS, ENGLISH_SMALL, List.of("suits"), ENGLISH_MAKE, ENGLISH_MAKING, ENGLISH_CEASE, ENGLISH_FAR, ENGLISH_READY, ENGLISH_PLATFORM, ENGLISH_RING)) all.addAll(some);
		(french ? FRENCH_MACHINES : ENGLISH_MACHINES).forEach(all::addAll);
		all.addAll(Numbers.words(french));
		return all;
	}

	/** A few things a base can be asked, with names of its own if it has any. */
	public static List<String> examples(boolean french, List<String> devices, List<String> routines) {
		List<String> all = new ArrayList<>(french ? List.of("état de la base", "état des armures", "prépare la mark six sur la plateforme", "fabrique la mark quarante trois") : List.of("state of the base", "state of the suits", "prepare the mark six on the platform", "make the mark forty three"));
		if (!devices.isEmpty()) all.addFirst((french ? "état : " : "status: ") + devices.getFirst());
		if (!routines.isEmpty()) all.add(routines.getFirst());
		return all;
	}

	// ------------------------------------------------------------------------------------------------ one word at a time

	/** Small letters, accents kept, one word at a time, without what is only there for the ear: "n'ouvre" makes two, "l'atelier" one. */
	static List<String> cut(String sentence) {
		String s = sentence.toLowerCase(Locale.ROOT).replace('’', '\'').replace("[unk]", " " + NOISE + " ").replace("%", " " + PERCENT + " ").replace("don't", "dont").replace("n't", " not").replace("what's", "what is");
		s = s.replaceAll("(?<!\\p{L})n'\\s*", "ne ").replaceAll("(?<!\\p{L})qu'\\s*", "que ").replaceAll("(?<!\\p{L})[sldjmtc]'\\s*", "").replaceAll("'(s|re|ll|ve|d|m)(?!\\p{L})", "");
		return Arrays.stream(s.split("[^\\p{L}\\p{N}]+|(?<=\\p{N})(?=\\p{L})|(?<=\\p{L})(?=\\p{N})")).filter(word -> !word.isEmpty()).toList();
	}

	static List<String> plainWords(String sentence) {
		return cut(sentence).stream().map(Sound::plain).toList();
	}

	/** What is left of a sentence without the name of whoever it is said to, as {@link Understanding#addressed} finds it: written as it was, for {@link #read}. */
	public static String without(String sentence, Collection<String> names) {
		List<String> words = cut(sentence), said = plainWords(sentence);
		for (String name : names) {
			List<String> called = plainWords(name);
			for (int at = 0; !called.isEmpty() && at + called.size() <= words.size(); at++) {
				int end = at + called.size();
				if (at >= NAME_WITHIN && end != words.size() || !Understanding.isName(said.subList(at, end), called, words.size() > called.size())) continue;
				return String.join(" ", Stream.concat(words.subList(0, at).stream(), words.subList(end, words.size()).stream()).toList());
			}
		}
		return String.join(" ", words);
	}

	/** The words of a name that matter, numbers in figures: "Porte deux" is said as "la porte 2". */
	private static List<String> tokens(String name) {
		List<String> words = plainWords(name), tokens = new ArrayList<>();
		for (int i = 0; i < words.size(); ) {
			Numbers.Found number = number(words, i, tokens.isEmpty());
			if (number != null) tokens.add(String.valueOf(number.value()));
			else if (!FILLERS.contains(words.get(i)) || words.get(i).length() == 1 && i > 0 && i == words.size() - 1) tokens.add(words.get(i));
			i += number == null ? 1 : number.length();
		}
		return tokens.isEmpty() ? words : tokens;
	}

	/** In either language: nobody knows in which one things were named. */
	private static Numbers.Found number(List<String> words, int at, boolean first) {
		if (first && Set.of("un", "one", "a").contains(words.get(at))) return null;
		Numbers.Found number = Numbers.read(words, at, true);
		return number != null ? number : Numbers.read(words, at, false);
	}

	/** An assistant takes that name for something of its own, a helmet or thrusters: {@link #read} leaves it to that. */
	static boolean isTaken(String name, boolean french) {
		String said = String.join(" ", cut(name));
		return !said.isEmpty() && (french ? Stream.of("ouvre", "ferme", "coupe", "mets") : Stream.of("open", "close", "cut", "put on")).anyMatch(verb -> {
			String order = verb + " " + said;
			return Understanding.read(order, french) instanceof Understanding.Request request && Understanding.words(order).stream().allMatch(word -> FILLERS.contains(word) || Understanding.explains(request, word, french));
		});
	}

	/** Whether an assistant in somebody's ear understands all of it. */
	static boolean isOrder(String sentence, boolean french) {
		return Understanding.read(sentence, french) instanceof Understanding.Request order && new Sentence(sentence, french).isAll(order, NEUTRAL);
	}

	// ------------------------------------------------------------------------------------------------ a sentence

	private record Name(String given, List<String> tokens, boolean routine) {
		Name(String given, boolean routine) {
			this(given, BaseUnderstanding.tokens(given), routine);
		}
	}

	/** A name that was said, all of it. @param exact how many of its words were said as they are written */
	private record Hit(Name name, int from, int to, int exact) {
	}

	/** @param used the words that say so; first: where that begins */
	private record Command(Kind kind, BitSet used, int groups, int first) {
	}

	private static final class Sentence {

		final boolean french;
		final List<String> written, words;
		/** Those that have a meaning already. */
		final BitSet used = new BitSet();
		private final Set<String> known;

		Sentence(String sentence, boolean french) {
			this.french = french;
			written = cut(sentence);
			words = plainWords(sentence);
			known = french ? KNOWN_FRENCH : KNOWN_ENGLISH;
		}

		boolean has(Set<String> any) {
			return words.stream().anyMatch(any::contains);
		}

		private boolean isFree(int i) {
			return !used.get(i);
		}

		void use(int from, int to) {
			used.set(from, to);
		}

		// -------------------------------------------------------------------------------------------- names

		/** How many words say that part of a name from there on; 0 for none. Negative when they only sound like it. */
		private int says(String token, int at) {
			String word = words.get(at);
			if (token.matches("\\d{1,9}")) {
				Numbers.Found number = Numbers.read(words, at, french);
				if (number != null) return number.value() == Integer.parseInt(token) ? number.length() : 0;
				return token.length() == 1 && at == words.size() - 1 && Understanding.soundsLike(word, Integer.parseInt(token), french) ? -1 : 0;
			}
			if (word.equals(token)) return 1;
			if (word.length() > 2 && (word.equals(token + "s") || token.equals(word + "s") || word.equals(token + "x") || token.equals(word + "x"))) return -1;
			return !known.contains(word) && !THINGS.contains(word) && Understanding.alike(word, token) > 0 ? -1 : 0;
		}

		/** The longest name that is said, then the one said best, then the last: "ferme la ferme". More than one when nothing tells them apart. */
		List<Hit> whole(List<Name> names) {
			List<Hit> best = new ArrayList<>();
			Comparator<Hit> order = Comparator.comparingInt((Hit hit) -> hit.name.tokens.size()).thenComparingInt(Hit::exact).thenComparingInt(Hit::from);
			for (Name name : names) for (int from = 0; from < words.size(); from++) {
				if (!(whole(name, from) instanceof Hit hit)) continue;
				int better = best.isEmpty() ? 1 : order.compare(hit, best.getFirst());
				if (better < 0) continue;
				if (better > 0) best.clear();
				best.add(hit);
			}
			if (best.size() < 2) return best;
			String said = " " + String.join(" ", words) + " ";
			List<Hit> written = best.stream().filter(hit -> said.contains(" " + String.join(" ", plainWords(hit.name.given)) + " ")).toList();
			return written.isEmpty() ? best : written;
		}

		private Hit whole(Name name, int from) {
			int at = from, exact = 0;
			for (String token : name.tokens) {
				int said = 0;
				while (at < words.size() && isFree(at) && (said = says(token, at)) == 0 && at > from && (FILLERS.contains(words.get(at)) || words.get(at).equals(NOISE))) at++;
				if (said == 0) return null;
				at += Math.abs(said);
				if (said > 0) exact++;
			}
			return new Hit(name, from, at, exact);
		}

		/** Those all these words belong to, in any order; only the ones it says best. */
		List<Name> partly(List<Integer> rest, List<Name> names) {
			List<Name> found = new ArrayList<>();
			int best = 0;
			for (Name name : names) {
				int score = partly(rest, name);
				if (score < 0 || !found.isEmpty() && score < best) continue;
				if (score > best) found.clear();
				best = score;
				found.add(name);
			}
			return found;
		}

		/** Negative if one of these words is not of that name. */
		private int partly(List<Integer> rest, Name name) {
			BitSet taken = new BitSet();
			int exact = 0, next = 0;
			for (int i : rest) {
				if (i < next) continue; // the end of a number
				int which = -1, said = 0;
				for (int t = 0; t < name.tokens.size() && said <= 0; t++) {
					int now = taken.get(t) ? 0 : says(name.tokens.get(t), i);
					if (now == 0) continue;
					which = t;
					said = now;
				}
				if (which < 0) return -1;
				taken.set(which);
				next = i + Math.abs(said);
				if (said > 0) exact++;
			}
			return rest.isEmpty() ? -1 : 2 * exact + (taken.cardinality() == name.tokens.size() ? 1 : 0);
		}

		// -------------------------------------------------------------------------------------------- what is to be done

		/** Null if nothing is, or if two things are that cannot both be. */
		Command command() {
			Command best = null;
			boolean torn = false;
			for (Map.Entry<Kind, List<Order.Way>> kind : (french ? FRENCH : ENGLISH).entrySet()) for (Order.Way way : kind.getValue()) {
				if (!(command(kind.getKey(), way) instanceof Command now)) continue;
				int better = best == null ? 1 : now.groups != best.groups ? now.groups - best.groups : best.first - now.first;
				if (better < 0) continue;
				if (better == 0) torn |= best.kind != now.kind;
				else {
					best = now;
					torn = false;
				}
			}
			return torn ? null : best;
		}

		private Command command(Kind kind, Order.Way way) {
			BitSet said = new BitSet();
			int first = words.size();
			for (List<String> group : way.groups()) {
				Set<String> any = plain(group);
				int at = -1;
				for (int i = 0; i < words.size() && at < 0; i++) if (isFree(i) && !said.get(i) && isVerb(words.get(i), any)) at = i;
				if (at < 0) return null;
				said.set(at);
				first = Math.min(first, at);
			}
			return new Command(kind, said, way.groups().size(), first);
		}

		private boolean isVerb(String word, Set<String> any) {
			return any.contains(word) || !known.contains(word) && !THINGS.contains(word) && any.stream().anyMatch(one -> Understanding.alike(word, one) > 0);
		}

		/** Says that by itself: "ouvre la porte et allume la lumière" is one thing said twice. */
		boolean repeats(Kind kind, String word) {
			return (french ? FRENCH : ENGLISH).get(kind).stream().anyMatch(way -> way.groups().size() == 1 && plain(way.groups().getFirst()).contains(word));
		}

		/** How much was said, 0 to 15, or more if it was too much; {@link BaseRequest#NONE} for nothing. Those words are used from then on. */
		int much(boolean alone) {
			for (int i = 0; i < words.size(); i++) {
				if (!isFree(i)) continue;
				boolean to = alone || i > 0 && TO.contains(words.get(i - 1));
				if (MUCH.containsKey(words.get(i)) && (to || i > 0 && FILLERS.contains(words.get(i - 1)))) {
					use(i, i + 1);
					return MUCH.get(words.get(i));
				}
				Numbers.Found number = Numbers.read(words, i, french);
				if (number == null) continue;
				int end = i + number.length();
				boolean percent = end < words.size() && Set.of(PERCENT, "pourcents", "percent").contains(words.get(end)), apart = end + 1 < words.size() && Set.of("pour", "per").contains(words.get(end)) && words.get(end + 1).equals("cent");
				if (!to && !percent && !apart) continue;
				use(i, end + (percent ? 1 : apart ? 2 : 0));
				if (!percent && !apart || number.value() > 100) return number.value();
				return number.value() == 0 ? 0 : Math.max(1, Math.round(number.value() * 15 / 100f));
			}
			return BaseRequest.NONE;
		}

		/** Where the words are that have no meaning yet. @param also those that have one here */
		List<Integer> rest(Set<String> also) {
			List<Integer> rest = new ArrayList<>();
			for (int i = 0; i < words.size(); i++) {
				String word = words.get(i);
				// "La porte du [unk]": something was said there that matters.
				boolean nothing = word.equals(NOISE) ? i == 0 || !Set.of("de", "du", "des", "of").contains(words.get(i - 1)) : FILLERS.contains(word) || also.contains(word);
				if (!nothing && isFree(i)) rest.add(i);
			}
			return rest;
		}

		String written(List<Integer> which) {
			return String.join(" ", which.stream().map(written::get).toList());
		}

		/** Several are meant: "toutes les lumières", "les lumières", "the lights". */
		boolean isMany(List<Integer> rest, List<Name> names) {
			if (has(EVERY) && !words.contains("suite") || rest.getFirst() > 0 && MANY.contains(words.get(rest.getFirst() - 1))) return true;
			return rest.stream().map(words::get).anyMatch(word -> word.endsWith("s") && names.stream().allMatch(name -> name.tokens.contains(word.substring(0, word.length() - 1))));
		}

		/** Whether that order has a meaning for every word. @param but those that do not matter */
		boolean isAll(Understanding.Request order, Set<String> but) {
			return words.stream().allMatch(word -> word.equals(NOISE) || FILLERS.contains(word) || but.contains(word) || Understanding.explains(order, word, french));
		}
	}

	// ------------------------------------------------------------------------------------------------ what is wanted

	/**
	 * What a sentence asks of a base, without the name of its assistant; null when it is not for the base, and {@link Understanding} is to be asked.
	 *
	 * @param devices  names of its relays and sensors
	 * @param routines names of its routines
	 * @param equipped whoever speaks has an assistant of their own as well, that knows about them and what they wear
	 */
	public static BaseRequest read(String sentence, boolean french, List<String> devices, List<String> routines, boolean equipped) {
		Sentence said = new Sentence(sentence, french);
		if (said.words.stream().allMatch(NOISE::equals)) return null;
		Understanding.Request order = Understanding.read(sentence, french);
		List<Name> names = new ArrayList<>(devices.stream().filter(name -> !isTaken(name, french)).map(name -> new Name(name, false)).toList());
		names.addAll(routines.stream().map(name -> new Name(name, true)).toList());
		names.removeIf(name -> name.tokens.isEmpty());

		List<Hit> hits = said.whole(names);
		if (said.has(REFUSALS)) return hits.isEmpty() && (order != null || said.command() == null) ? null : BaseRequest.unknown();
		if (said.has(plain(french ? FRENCH_READY : ENGLISH_READY)) && prepare(said, hits, names, Understanding.suitIn(sentence, french)) instanceof BaseRequest one) return one;
		if (!hits.isEmpty()) return named(said, hits, names, order, equipped);

		if (line(said, Understanding.suitIn(sentence, french)) instanceof BaseRequest line) return line;
		if (suits(said, order) instanceof BaseRequest suits) return suits;
		if (base(said)) return BaseRequest.of(Kind.BASE);
		return partly(said, names, order, equipped);
	}

	/** At least one name was said, all of it. */
	private static BaseRequest named(Sentence said, List<Hit> hits, List<Name> names, Understanding.Request order, boolean equipped) {
		boolean french = said.french;
		// The same words may be a routine and a relay: what is to be done with it tells which.
		List<Hit> routines = hits.stream().filter(hit -> hit.name.routine).toList(), things = hits.stream().filter(hit -> !hit.name.routine).toList();
		if (!routines.isEmpty() && (things.isEmpty() || said.has(plain("lance|lancez|lancer|exécute|exécuter|run|launch|execute")))) {
			if (order != null && said.isAll(order, Set.of())) return null;
			said.use(routines.getFirst().from, routines.getFirst().to);
			Set<String> run = plain(french ? FRENCH_RUN : ENGLISH_RUN), also = new HashSet<>(run);
			also.addAll(plain(french ? FRENCH_ROUTINE : ENGLISH_ROUTINE));
			if (said.rest(also).isEmpty()) return BaseRequest.of(Kind.ROUTINE, given(routines), false);
			return order != null && !said.has(run) ? null : BaseRequest.unknown();
		}

		Hit first = things.getFirst();
		said.use(first.from, first.to);
		List<String> given = new ArrayList<>(given(things));
		boolean several = false, asks = said.has(COPULA) && !said.has(MODAL);
		Command command = asks ? null : said.command();
		if (command != null) said.used.or(command.used);
		int much = asks ? BaseRequest.NONE : said.much(false);
		// "La lumière du salon et celle de la cuisine": more names, if nothing else can be meant by them.
		if (given.size() == 1) for (List<Hit> more; (more = said.whole(names)).size() == 1 && !more.getFirst().name.routine; several = true) {
			said.use(more.getFirst().from, more.getFirst().to);
			if (!given.contains(more.getFirst().name.given)) given.add(more.getFirst().name.given);
		}

		Kind kind = command == null ? much == BaseRequest.NONE ? Kind.DEVICE : Kind.LEVEL : much != BaseRequest.NONE && command.kind == Kind.ON ? Kind.LEVEL : command.kind;
		Set<String> also = new HashSet<>();
		if (kind == Kind.DEVICE) {
			also.addAll(plain(french ? FRENCH_ASKS : ENGLISH_ASKS));
			also.addAll(plain(french ? FRENCH_TELLS : ENGLISH_TELLS));
			if (asks) (french ? FRENCH : ENGLISH).values().forEach(ways -> ways.forEach(way -> way.groups().forEach(group -> also.addAll(plain(group)))));
		} else {
			also.addAll(COPULA);
			if (kind == Kind.LEVEL) also.addAll(AMOUNTS);
		}
		List<Integer> rest = said.rest(also);
		if (command != null) rest.removeIf(i -> said.repeats(command.kind, said.words.get(i)));
		if (order != null) {
			// What the assistant in their ear understands to the last word is for that one. A question, only if there is one.
			if (said.isAll(order, kind == Kind.DEVICE ? NEUTRAL : Set.of()) && (kind != Kind.DEVICE || equipped)) return null;
			// "Envoie la Mark 7 au hangar".
			if (kind == Kind.DEVICE && !rest.isEmpty() && rest.stream().allMatch(i -> Understanding.explains(order, said.words.get(i), french))) return null;
		}
		if (much != BaseRequest.NONE && kind != Kind.LEVEL) return BaseRequest.unknown();
		if (!rest.isEmpty()) {
			if (kind == Kind.DEVICE && !said.has(also)) return BaseRequest.unknown();
			for (int i = first.from; i < first.to; i++) if (!FILLERS.contains(said.words.get(i))) rest.add(i);
			rest.sort(null);
			return nowhere(said, rest);
		}
		// Something was not heard, and there is a longer name it may have been.
		if (said.words.contains(NOISE) && kind != Kind.DEVICE && names.stream().anyMatch(name -> name.tokens.size() > first.name.tokens.size() && name.tokens.containsAll(first.name.tokens))) return BaseRequest.unknown();
		return new BaseRequest(kind, given, several, kind == Kind.LEVEL ? much : BaseRequest.NONE, "");
	}

	/** "Prépare la Mark 6 sur la terrasse": without a place, that is an order like any other. */
	private static BaseRequest prepare(Sentence said, List<Hit> hits, List<Name> names, String suit) {
		boolean french = said.french;
		if (suit.isEmpty() && !said.has(SUIT)) return null;
		Set<String> platform = plain(french ? FRENCH_PLATFORM : ENGLISH_PLATFORM), ring = plain(french ? FRENCH_RING : ENGLISH_RING), also = new HashSet<>(plain(french ? FRENCH_READY : ENGLISH_READY));
		also.addAll(SUIT);
		also.addAll(MACHINE);
		List<Hit> things = hits.stream().filter(hit -> !hit.name.routine).toList();
		if (!things.isEmpty()) said.use(things.getFirst().from, things.getFirst().to);
		int kind = !things.isEmpty() ? BaseRequest.NONE : said.has(ring) ? BaseRequest.RING : said.has(platform) ? BaseRequest.PLATFORM : BaseRequest.NONE;
		also.addAll(platform);
		also.addAll(ring);
		List<Integer> rest = said.rest(also);
		if (!suit.isEmpty()) rest.removeIf(i -> Understanding.isOfSuit(said.words.get(i), french));
		if (!things.isEmpty()) return rest.isEmpty() ? new BaseRequest(Kind.PREPARE, given(things), false, kind, suit) : BaseRequest.unknown();
		if (rest.isEmpty()) return kind == BaseRequest.NONE ? null : new BaseRequest(Kind.PREPARE, List.of(), false, kind, suit);
		List<String> found = said.partly(rest, names.stream().filter(name -> !name.routine).toList()).stream().map(Name::given).toList();
		if (!found.isEmpty()) return new BaseRequest(Kind.PREPARE, found, false, BaseRequest.NONE, suit);
		return said.words.subList(0, rest.getFirst()).stream().anyMatch(WHERE::contains) ? nowhere(said, rest) : null;
	}

	private static List<String> given(List<Hit> hits) {
		return hits.stream().map(hit -> hit.name.given).distinct().toList();
	}

	private static BaseRequest nowhere(Sentence said, List<Integer> rest) {
		// Two orders in one, or something that was not heard: that is no name.
		for (int i : rest) {
			String word = said.words.get(i);
			if (word.equals(NOISE) || Stream.of(Kind.ON, Kind.OFF, Kind.TOGGLE, Kind.LEVEL).anyMatch(kind -> said.repeats(kind, word))) return BaseRequest.unknown();
		}
		String name = said.written(rest);
		return BaseRequest.about(Kind.NOWHERE, name.length() > 32 ? name.substring(0, 32) : name);
	}

	/** "Fabrique la Mark 43", "où en est la fabrication ?", "arrête la production". */
	private static BaseRequest line(Sentence said, String suit) {
		boolean french = said.french;
		Set<String> make = plain(french ? FRENCH_MAKE : ENGLISH_MAKE), making = plain(french ? FRENCH_MAKING : ENGLISH_MAKING), cease = plain(french ? FRENCH_CEASE : ENGLISH_CEASE);
		if (!said.has(make) && !said.has(making)) return null;
		Set<String> also = new HashSet<>(make);
		also.addAll(making);
		also.addAll(SUIT);
		boolean stops = said.has(cease);
		Set<String> asks = new HashSet<>(plain(french ? FRENCH_ASKS : ENGLISH_ASKS));
		asks.addAll(plain(french ? FRENCH_FAR : ENGLISH_FAR));
		boolean asked = !stops && said.has(asks);
		if (asked) also.addAll(plain(french ? FRENCH_TELLS : ENGLISH_TELLS));
		also.addAll(stops ? cease : asked ? asks : plain(french ? FRENCH_RUN : ENGLISH_RUN));
		List<Integer> rest = said.rest(also);
		if (!suit.isEmpty()) rest.removeIf(i -> Understanding.isOfSuit(said.words.get(i), french));
		if (!rest.isEmpty()) return null;
		if (stops) return BaseRequest.of(Kind.STOP_MAKING);
		if (asked || suit.isEmpty() && !said.has(make) && !said.has(plain(french ? FRENCH_RUN : ENGLISH_RUN))) return BaseRequest.of(Kind.MAKING);
		return suit.isEmpty() && !said.has(SUIT) && !said.has(making) ? null : BaseRequest.about(Kind.MAKE_SUIT, suit);
	}

	/** Several suits, or one that is not said to be worn: "état des armures", "où est la Mark 43". */
	private static BaseRequest suits(Sentence said, Understanding.Request order) {
		Set<String> asks = plain(said.french ? FRENCH_ASKS : ENGLISH_ASKS);
		if (!said.has(asks) || !said.has(SUIT) && !said.has(SUITS)) return null;
		Set<String> also = new HashSet<>(asks);
		also.addAll(plain(said.french ? FRENCH_TELLS : ENGLISH_TELLS));
		also.addAll(SUIT);
		also.addAll(SUITS);
		String suit = order == null ? "" : order.suit();
		List<Integer> rest = said.rest(also);
		if (!suit.isEmpty()) rest.removeIf(i -> Understanding.explains(order, said.words.get(i), said.french));
		if (!rest.isEmpty()) return null;
		if (!suit.isEmpty()) return said.has(plain("donne|donner")) && !said.has(plain("état|statut|charge|rapport")) ? null : BaseRequest.about(Kind.SUITS, suit); // "donne-moi la Mark 43"
		boolean many = said.has(SUITS);
		for (int i = 1; i < said.words.size(); i++) many |= SUIT.contains(said.words.get(i)) && MANY.contains(said.words.get(i - 1));
		return many ? BaseRequest.of(Kind.SUITS) : null;
	}

	/** "État de la base", "des problèmes à la maison ?" */
	private static boolean base(Sentence said) {
		Set<String> base = plain(said.french ? FRENCH_BASE : ENGLISH_BASE), also = new HashSet<>(plain(said.french ? FRENCH_ASKS : ENGLISH_ASKS));
		also.addAll(plain(said.french ? FRENCH_WRONG : ENGLISH_WRONG));
		if (!said.has(also) || !said.has(base)) return false;
		also.addAll(base);
		also.addAll(plain(said.french ? FRENCH_TELLS : ENGLISH_TELLS));
		return said.rest(also).isEmpty();
	}

	/** No name was said to the end: part of one, a kind of machine, or nothing that is there. */
	private static BaseRequest partly(Sentence said, List<Name> names, Understanding.Request order, boolean equipped) {
		boolean french = said.french;
		Set<String> asks = plain(french ? FRENCH_ASKS : ENGLISH_ASKS);
		Command command = said.has(COPULA) && !said.has(MODAL) ? null : said.command();
		int much = BaseRequest.NONE;
		if (command != null) {
			said.used.or(command.used);
			much = said.much(false);
		}
		boolean question = command == null && said.has(asks);
		if (command == null && !question) return problems(said, order, equipped);
		Kind kind = command == null ? Kind.DEVICE : much != BaseRequest.NONE && command.kind == Kind.ON ? Kind.LEVEL : command.kind;
		if (order != null && said.isAll(order, question ? NEUTRAL : Set.of()) && (!question || equipped)) return null;

		Set<String> also = new HashSet<>(question ? asks : kind == Kind.LEVEL ? AMOUNTS : COPULA);
		if (question) also.addAll(plain(french ? FRENCH_TELLS : ENGLISH_TELLS));
		List<Integer> rest = said.rest(also);
		if (command != null) rest.removeIf(i -> said.repeats(command.kind, said.words.get(i)) && names.stream().noneMatch(name -> name.tokens.contains(said.words.get(i))));
		if (question && problems(said, order, equipped) instanceof BaseRequest all) return all;
		if (rest.isEmpty()) return null;
		if (order != null && (equipped || !question) && rest.stream().allMatch(i -> Understanding.explains(order, said.words.get(i), french))) return null; // "active mon armure"
		if (much != BaseRequest.NONE && kind != Kind.LEVEL) return BaseRequest.unknown();

		boolean runs = !question && said.has(plain(french ? FRENCH_RUN : ENGLISH_RUN));
		List<Name> found = said.partly(rest, names.stream().filter(name -> !name.routine).toList());
		if (found.isEmpty() && runs) found = said.partly(rest, names.stream().filter(Name::routine).toList());
		if (!found.isEmpty()) {
			if (said.words.contains(NOISE) && !question) return BaseRequest.unknown(); // the word that would tell which
			List<String> given = found.stream().map(Name::given).toList();
			if (found.getFirst().routine) return BaseRequest.of(Kind.ROUTINE, given, false);
			return new BaseRequest(kind, given, given.size() > 1 && said.isMany(rest, found), kind == Kind.LEVEL ? much : BaseRequest.NONE, "");
		}
		if (question) {
			List<List<String>> machines = french ? FRENCH_MACHINES : ENGLISH_MACHINES;
			for (int i = 0; i < machines.size(); i++) if (plain(machines.get(i)).containsAll(rest.stream().map(said.words::get).toList())) return BaseRequest.about(Kind.MACHINE, BaseRequest.MACHINES.get(i));
			return order != null && (equipped || order.order() != Order.STATUS) ? null : nowhere(said, rest);
		}
		// Something is to be done to a thing that is not there. "Ouvre la porte de l'armurerie" does not call a suit.
		if (order != null && rest.stream().map(said.words::get).noneMatch(word -> THINGS.contains(word) || names.stream().anyMatch(name -> name.tokens.contains(word)))) return null;
		return nowhere(said, rest);
	}

	/** "État", "un problème ?": how the base is, when there is nobody else to be asked. */
	private static BaseRequest problems(Sentence said, Understanding.Request order, boolean equipped) {
		Set<String> also = new HashSet<>(plain(said.french ? FRENCH_WRONG : ENGLISH_WRONG));
		boolean wrong = said.has(also);
		also.addAll(plain(said.french ? FRENCH_ASKS : ENGLISH_ASKS));
		also.addAll(plain(said.french ? FRENCH_TELLS : ENGLISH_TELLS));
		if (!said.rest(also).isEmpty()) return null;
		return wrong || !equipped && order != null && order.order() == Order.STATUS && order.suit().isEmpty() ? BaseRequest.of(Kind.BASE) : null;
	}

	// ------------------------------------------------------------------------------------------------ the answer to a question

	/** Which of these is meant, or all of them, when the sentence says nothing else; empty if it does not tell. */
	public static List<String> choose(String sentence, boolean french, List<String> choices) {
		Sentence said = new Sentence(sentence, french);
		if (said.has(REFUSALS) || choices.isEmpty()) return List.of();
		List<Name> names = choices.stream().map(name -> new Name(name, false)).toList();
		List<Hit> whole = said.whole(names);
		if (whole.size() == 1) {
			said.use(whole.getFirst().from, whole.getFirst().to);
			return said.rest(THAT_ONE).isEmpty() ? List.of(whole.getFirst().name.given) : List.of();
		}
		if (said.rest(placing()).isEmpty()) {
			int place = place(said, choices.size());
			if (place >= 0) return place < choices.size() ? List.of(choices.get(place)) : List.of();
			return said.has(EVERY) || choices.size() == 2 && said.words.contains("les") && said.words.contains("deux") ? choices : List.of();
		}
		List<Name> found = said.partly(said.rest(THAT_ONE), names);
		return found.size() == 1 ? List.of(found.getFirst().given) : List.of();
	}

	private static Set<String> placing() {
		Set<String> all = new HashSet<>(THAT_ONE);
		PLACES.forEach(words -> all.addAll(plain(words)));
		all.addAll(LAST);
		return all;
	}

	/** Negative when no place is said; it may be beyond the last. */
	private static int place(Sentence said, int among) {
		int place = said.has(LAST) ? among - 1 : -1;
		for (int i = 0; i < PLACES.size(); i++) if (said.has(plain(PLACES.get(i)))) place = i;
		return place;
	}

	/** Which of so many is meant by its place alone, "the second one"; -1 if none is, or if more is said. */
	static int place(String sentence, boolean french, int among) {
		Sentence said = new Sentence(sentence, french);
		int place = said.has(REFUSALS) || !said.rest(placing()).isEmpty() ? -1 : place(said, among);
		return place < among ? place : -1;
	}

	/** One of the small words that mean nothing here. @param word as {@link Understanding#words} leaves it */
	static boolean isSmall(String word) {
		return FILLERS.contains(word);
	}

	/** It adds nothing to a name. @param word as {@link Understanding#words} leaves it */
	static boolean isFiller(String word) {
		return FILLERS.contains(word) || THAT_ONE.contains(word) || COPULA.contains(word) || word.equals(NOISE);
	}

	/** How much is meant, 0 to 15, when the sentence says nothing else; {@link BaseRequest#NONE} if it does not tell. */
	public static int level(String sentence, boolean french) {
		Sentence said = new Sentence(sentence, french);
		int much = said.has(REFUSALS) ? BaseRequest.NONE : said.much(true);
		return much <= 15 && said.rest(AMOUNTS).isEmpty() ? much : BaseRequest.NONE;
	}
}
