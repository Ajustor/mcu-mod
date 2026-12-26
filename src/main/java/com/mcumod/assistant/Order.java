package com.mcumod.assistant;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * What an assistant can be asked. To add one: a line here, how it is said and one example for each language; what it does in
 * {@link Orders}; what the assistants answer in {@code AssistantTexts}. The microphone, the help and the tests follow.
 *
 * <p>How it is said: each string is a set of words that must all be there, in any order, with {@code |} between those that are
 * worth the same. The one with the most words found wins, the first of the list if two are even. Words are written as they are
 * spoken, accents included: the microphone listens for these.
 */
public enum Order {

	SEND_SUIT(say("retire|enlève|renvoie|range|ôte armure|mark", "renvoie|range", "enlève|retire ça|tout", "sortir armure|mark"),
			say("send|take|put suit|mark|armor back|away|off|home", "remove|store suit|mark|armor", "dismiss|undress"),
			"renvoie mon armure", "send my suit away"),
	CALL_SUIT(say("mark|armure", "appelle|envoie|amène|apporte|enfile|mets|prépare|donne|déploie|équipe|viens armure|mark", "habille", "équipe moi"),
			say("mark|suit|armor", "call|send|bring|get|give|deploy|ready|need|wear suit|mark|armor", "suit up", "dress"),
			"appelle la mark sept", "call the mark seven"),
	ENERGY(say("énergie|batterie|réacteur|puissance|charge", "reste énergie|batterie|puissance|charge"),
			say("energy|battery|reactor|power|charge", "energy|battery|reactor|power|charge left|remaining"),
			"combien d'énergie", "how much power"),
	ARMOR(say("état|comment|dégâts|intégrité|abîmée|diagnostic|réparer armure|mark", "dégâts|intégrité"),
			say("status|state|how|damage|damaged|integrity|condition|repair suit|mark|armor", "damage|integrity"),
			"état de l'armure", "armor status"),
	OXYGEN(say("oxygène|air|respirer|respire"), say("oxygen|air|breathe|breath"), "combien d'oxygène", "how much oxygen"),
	POSITION(say("position|coordonnées", "où suis|sommes|est"), say("position|coordinates|location", "where am|are"), "où suis je", "where am i"),
	STATUS(say("état|statut|rapport|diagnostic|bilan", "comment va|vas|allons"), say("status|report|diagnostic|diagnostics", "how are|is we|everything|it"),
			"rapport", "status report"),
	LAND(say("atterris|atterrir|atterrissage", "pose|poser|descends nous|moi|toi", "arrête|coupe|stop voler|vol|propulseurs"),
			say("land|landing", "stop|cut|kill|end flying|flight|thrusters", "put|set me|us down"), "atterris", "land"),
	TAKE_OFF(say("décolle|décollage|décoller|envole|vole|voler|vol|propulseurs"), say("fly|flight|flying|thrusters|airborne", "take off", "lift off|us"), "décolle", "take off"),
	ANALYSE(say("analyse|analyser|scanne|scan|identifie|identifier", "qui|quoi|quel est|ça|cette", "que est ça|ce", "regarde ça"),
			say("analyze|analyse|scan|identify", "what|who is|are this|that|it|he|she|they", "what am looking"), "analyse la cible", "scan the target"),
	REMOTE(say("pilote|pilotage|contrôle|commande distance", "pilotage|distance", "va|avance là|bas", "attaque|tire|frappe", "armure|mark va|avance|attaque|tire"),
			say("remote", "go|move there|over|ahead", "attack|shoot|fire|strike", "suit|mark|armor go|attack|shoot|fire"), "pilotage à distance", "remote control"),
	OPEN_HELMET(say("ouvre|relève|lève|ouvrir casque|masque|visière"), say("open|raise|lift helmet|mask|faceplate|visor"), "ouvre le casque", "open the helmet"),
	CLOSE_HELMET(say("ferme|baisse|fermer casque|masque|visière"), say("close|shut|lower helmet|mask|faceplate|visor"), "ferme le casque", "close the helmet"),
	/** Kept by the player's own game: the server never hears of it. */
	STOP_LISTENING(say("arrête|cesse écouter|écoute|micro", "écoute|écouter plus|pas", "coupe micro", "tais toi", "silence"),
			say("stop|quit listening|microphone", "do not listen", "don't listen", "mute", "silence", "be quiet"), "arrête d'écouter", "stop listening"),
	/** Likewise. */
	HELP(say("aide|aider|ordres|commandes", "que|quoi peux|sais faire|dire", "que tu peux|sais faire|dire", "que peux|sais"), say("help|commands|orders", "what can you|do|say"), "aide moi", "what can you do"),
	/** Likewise: only the name, or a greeting. */
	HELLO(say("bonjour|bonsoir|salut", "es là", "tu là"), say("hello|hi|hey|morning|evening", "you there"), "bonjour", "hello");

	/** One way to say it: groups of words worth the same. */
	record Way(List<List<String>> groups) {
	}

	final List<Way> french, english;
	public final String frenchExample, englishExample;

	Order(List<Way> french, List<Way> english, String frenchExample, String englishExample) {
		this.french = french;
		this.english = english;
		this.frenchExample = frenchExample;
		this.englishExample = englishExample;
	}

	private static List<Way> say(String... ways) {
		return Arrays.stream(ways).map(way -> new Way(Arrays.stream(way.split(" ")).map(group -> List.of(group.split("\\|"))).toList())).toList();
	}

	List<Way> ways(boolean inFrench) {
		return inFrench ? french : english;
	}

	public String example(boolean inFrench) {
		return inFrench ? frenchExample : englishExample;
	}

	/** Nothing the server has to decide. */
	public boolean isLocal() {
		return this == STOP_LISTENING || this == HELP || this == HELLO;
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** Null if there is none. */
	public static Order byId(String id) {
		for (Order order : values()) if (order.id().equals(id)) return order;
		return null;
	}
}
