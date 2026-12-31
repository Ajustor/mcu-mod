package com.mcumod.assistant;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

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
	CALL_SUIT(say("mark|armure", "appelle|envoie|amène|apporte|enfile|mets|prépare|donne|déploie|équipe|viens armure|mark", "habille", "équipe moi", "mets|enferme moi dans armure|mark"),
			say("mark|suit|armor", "call|send|bring|get|give|deploy|prepare|ready|need|wear suit|mark|armor", "suit up", "dress", "put me in|into|inside suit|mark|armor"),
			"appelle la mark sept", "call the mark seven"),
	ENERGY(say("énergie|batterie|réacteur|puissance|charge", "reste énergie|batterie|puissance|charge"),
			say("energy|battery|reactor|power|charge", "energy|battery|reactor|power|charge left|remaining"),
			"combien d'énergie", "how much power"),
	ARMOR(say("état|comment|dégâts|intégrité|abîmée|diagnostic armure|mark", "dégâts|intégrité"),
			say("status|state|how|damage|damaged|integrity|condition suit|mark|armor", "damage|integrity"),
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
	HELLO(say("bonjour|bonsoir|salut", "es là", "tu là"), say("hello|hi|hey|morning|evening", "you there"), "bonjour", "hello"),
	/** A suit that is out goes back to its station, whatever it does. */
	STATION(say("renvoie|range|ramène|remets armure|mark station|base|maison", "renvoie|renvoyer|range|ranger|ramène|remets|rentre|rentrer|retourne|retourner station|base|maison", "va à|la|ta|sa station|base|maison",
			"armure|mark rentre|rentrer|retourne|retourner", "armure|mark rentre|rentrer|retourne|retourner|va station|base|maison", "arrête|cesse protéger|protège|défendre|escorter|attaquer|attaque|combattre", "libère|libérer|relâche"),
			say("send|take|bring|put|return suit|mark|armor station|base|dock", "send|take|bring|put|return suit|mark|armor back|home station|base|dock", "go|return|head|get|send|put back|home|station|base|dock",
			"suit|mark|armor go|return|head|get back|home|station|base|dock", "stop|cease protecting|guarding|defending|attacking|fighting", "release|free"),
			"renvoie la mark sept à sa station", "send the mark seven back to its station"),
	/** A suit goes after whoever is looked at, or named. The one that is steered from afar has its own order, {@link #REMOTE}. */
	ATTACK(say("attaque|attaquer|affronte|affronter|combats|combattre|tue|tuer|élimine|éliminer|neutralise|neutraliser|détruis|détruire|vise ma|mon|cet cible|ennemi|adversaire",
			"envoie|lance|envoyer armure|mark attaquer|attaque|affronter|affronte|combattre|combats|tuer|éliminer|neutraliser|détruire|contre", "envoie|lance attaquer|affronter|combattre|tuer|éliminer|neutraliser|détruire|contre",
			"armure|mark affronte|affronter|combats|combattre|tue|tuer|élimine|éliminer|neutralise|neutraliser|détruis|détruire", "affronte|combats|tue|élimine|neutralise|détruis cible|ennemi|le|la|les", "attaque|tire|frappe avec armure|mark"),
			say("attack|fight|engage|kill|destroy|eliminate|strike my target|enemy|foe|opponent", "send suit|mark|armor attack|fight|engage|kill|destroy|eliminate|after|against", "send attack|fight|engage|kill|destroy|eliminate|after|against",
			"suit|mark|armor fight|engage|kill|destroy|eliminate", "fight|engage|kill|destroy|eliminate target|enemy|it|him|her|them", "attack|shoot|fire|strike with suit|mark|armor"),
			"attaque ma cible", "attack my target"),
	/** A suit follows somebody, and fires at whoever attacks them. */
	PROTECT(say("protège|protéger|défends|défendre|escorte|escorter", "envoie|envoyer|lance armure|mark protéger|protège|défendre|escorter|couvrir", "envoie|lance protéger|défendre|escorter|couvrir",
			"armure|mark protège|protéger|défends|défendre|escorte|escorter|couvre", "couvre|couvrir le|la|les|moi", "veille|veiller sur"),
			say("protect|defend|guard|escort|shield", "send suit|mark|armor protect|defend|guard|escort|cover", "send protect|defend|guard|escort|cover", "suit|mark|armor protect|defend|guard|escort|cover",
			"cover|watch me|him|her|them", "watch|look over|after", "keep safe"), "protège le", "protect him"),
	/** A suit closes on somebody. */
	WEAR(say("mets|mettre|enferme|enfermer|place|glisse|installe|protège|protéger dans armure|mark", "enfile|mets|passe|donne|envoie|prête|confie lui armure|mark", "prête|prêter|confie|confier armure|mark", "habille|équipe le|lui", "habille|équipe le|lui avec|de|dans armure|mark", "enferme|enfermer", "referme|refermer sur|autour"),
			say("put|place|lock|seal|wrap|encase|protect in|into|inside suit|mark|armor", "give|lend him|her|them suit|mark|armor", "lend|loan suit|mark|armor", "suit him|her|them up", "close|wrap around|on|over", "encase"),
			"mets le dans la mark sept", "put him in the mark seven"),
	/** The suits in the stations, or one that has to come back first: see {@link Repairs}. */
	REPAIR(say("répare|réparer armure|armures|mark", "répare|réparer la|les|mon|mes armure|armures|mark", "répare|réparer", "envoie|renvoie|ramène réparer armure|armures|mark"),
			say("repair|fix|mend suit|suits|mark|armor", "repair|mend", "send|get|bring suit|suits|mark|armor repaired|fixed|repair"),
			"répare la mark sept", "repair the mark seven");

	/** The words of {@link #REMOTE} that are also said of any other suit. */
	private static final Set<String> BLOWS = Set.of("attaque", "attaquer", "tire", "tirer", "frappe", "frapper", "attack", "shoot", "fire", "strike");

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

	/** About somebody: whoever is named, or looked at. */
	public boolean isAboutSomebody() {
		return this == ATTACK || this == PROTECT || this == WEAR;
	}

	/** It is a fight that is asked for. @param words as {@link Understanding#words} leaves them */
	static boolean isBlow(List<String> words) {
		return words.stream().anyMatch(BLOWS::contains);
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
