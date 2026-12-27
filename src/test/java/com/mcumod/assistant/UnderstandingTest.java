package com.mcumod.assistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class UnderstandingTest {

	private static void french(Order order, String suit, String... sentences) {
		for (String sentence : sentences) assertEquals(new Understanding.Request(order, suit), Understanding.read(sentence, true), sentence);
	}

	private static void english(Order order, String suit, String... sentences) {
		for (String sentence : sentences) assertEquals(new Understanding.Request(order, suit), Understanding.read(sentence, false), sentence);
	}

	@Test
	void everyExampleMeansItsOrder() {
		for (Order order : Order.values()) {
			assertEquals(order, Understanding.read(order.frenchExample, true).order(), order.frenchExample);
			assertEquals(order, Understanding.read(order.englishExample, false).order(), order.englishExample);
		}
	}

	@Test
	void callsASuitInFrench() {
		french(Order.CALL_SUIT, "", "appelle mon armure", "Envoie l'armure !", "armure", "équipe-moi", "habille moi");
		french(Order.CALL_SUIT, "mark7", "Appelle la Mark VII", "mark sept", "la mark 7 s'il te plaît", "envoie la marque cette", "j'ai besoin de la Mark7", "sors-moi la mark sept");
		french(Order.CALL_SUIT, "mark42", "appelle la mark quarante-deux", "appelle la quarante deux", "Mark 42");
		french(Order.CALL_SUIT, "mark43", "marc quarante trois");
		french(Order.CALL_SUIT, "mark50", "enfile la mark cinquante", "mark 50");
		french(Order.CALL_SUIT, "mark44", "appelle Véronique", "envoie la Hulkbuster", "Veronica");
		french(Order.CALL_SUIT, "mark5", "mark v", "donne moi la mark cinq");
		french(Order.CALL_SUIT, "mark85", "appelle la mark 85", "enfile la mark quatre-vingt-cinq", "la quatre vingt cinq");
		french(Order.CALL_SUIT, "mark4", "appelle la mark quatre");
	}

	@Test
	void callsASuitInEnglish() {
		english(Order.CALL_SUIT, "", "call my suit", "suit up", "I need my armor", "bring me the armour");
		english(Order.CALL_SUIT, "mark7", "Mark VII", "send the mark seven", "deploy mark 7");
		english(Order.CALL_SUIT, "mark42", "call the mark forty-two", "mark forty to");
		english(Order.CALL_SUIT, "mark4", "mark for", "bring the mark four");
		english(Order.CALL_SUIT, "mark85", "call the mark eighty-five", "mark 85");
		english(Order.CALL_SUIT, "mark44", "send in Veronica", "deploy the hulkbuster");
	}

	@Test
	void sendsItBack() {
		french(Order.SEND_SUIT, "", "renvoie mon armure", "retire l'armure", "enlève-moi ça", "range l'armure");
		french(Order.SEND_SUIT, "mark7", "renvoie la mark sept");
		english(Order.SEND_SUIT, "", "send the suit back", "take off the suit", "put the suit away", "dismiss");
		english(Order.SEND_SUIT, "mark42", "send mark forty two away");
	}

	@Test
	void tellsHowThingsAre() {
		french(Order.STATUS, "", "statut", "fais-moi un rapport", "état", "diagnostic complet", "comment ça va");
		french(Order.ENERGY, "", "combien d'énergie il reste", "état du réacteur", "niveau de la batterie");
		french(Order.ARMOR, "", "état de l'armure", "comment va l'armure", "quels sont les dégâts");
		french(Order.OXYGEN, "", "combien d'oxygène me reste-t-il", "il me reste de l'air ?");
		french(Order.POSITION, "", "où suis-je", "donne ma position", "coordonnées");
		english(Order.STATUS, "", "status", "give me a status report", "how are we doing");
		english(Order.ENERGY, "", "how much power is left", "energy level", "reactor status");
		english(Order.ARMOR, "", "armor status", "how is the suit", "damage report");
		english(Order.OXYGEN, "", "how much oxygen do I have", "how much air is left");
		english(Order.POSITION, "", "where am I", "what is my location");
	}

	@Test
	void flies() {
		french(Order.TAKE_OFF, "", "décolle", "vole", "active les propulseurs", "décollage");
		french(Order.LAND, "", "atterris", "arrête de voler", "coupe les propulseurs", "pose-moi");
		english(Order.TAKE_OFF, "", "take off", "fly", "flight mode", "lift off");
		english(Order.LAND, "", "land", "stop flying", "cut the thrusters", "put me down");
	}

	@Test
	void looksAndSteers() {
		french(Order.ANALYSE, "", "analyse", "scanne la cible", "qu'est-ce que c'est", "qu'est-ce que c'est que ça", "c'est quoi ça", "identifie cette chose");
		french(Order.REMOTE, "", "pilotage à distance", "va là-bas", "attaque", "attaque la cible");
		english(Order.ANALYSE, "", "scan that", "what is this", "who is that", "what am I looking at", "analyse the target");
		english(Order.REMOTE, "", "remote control", "go there", "attack", "attack that target");
	}

	@Test
	void helmetAndTheRest() {
		french(Order.OPEN_HELMET, "", "ouvre le casque", "relève la visière", "ouvre mon masque");
		french(Order.CLOSE_HELMET, "", "ferme le casque", "baisse la visière");
		french(Order.STOP_LISTENING, "", "arrête d'écouter", "n'écoute plus", "coupe le micro", "tais-toi", "ne m'écoute pas");
		french(Order.HELP, "", "aide-moi", "que peux-tu faire", "qu'est-ce que tu sais faire", "quelles sont les commandes");
		french(Order.HELLO, "", "", "bonjour", "tu es là ?");
		english(Order.OPEN_HELMET, "", "open the helmet", "raise the faceplate", "open my mask");
		english(Order.CLOSE_HELMET, "", "close the helmet", "close helmet", "lower the visor");
		english(Order.STOP_LISTENING, "", "stop listening", "don't listen", "mute", "be quiet");
		english(Order.HELP, "", "help", "what can you do", "what can I say");
		english(Order.HELLO, "", "", "hello", "are you there", "good morning");
	}

	@Test
	void forgivesSmallMistakes() {
		french(Order.TAKE_OFF, "", "decole", "décollez");
		french(Order.ANALYSE, "", "analise", "analysez la cible");
		french(Order.OPEN_HELMET, "", "ouvrez le casques");
		french(Order.LAND, "", "atterrit", "aterris");
		english(Order.CLOSE_HELMET, "", "close the helmets");
		english(Order.OXYGEN, "", "oxigen");
	}

	@Test
	void doesNothingWhenItMakesNoSenseOrIsForbidden() {
		for (String sentence : List.of("j'ai mangé du fromage hier", "il pleut", "[unk]x blabla", "ne décolle pas", "n'ouvre pas le casque", "ne renvoie jamais mon armure")) assertNull(Understanding.read(sentence, true), sentence);
		for (String sentence : List.of("the weather was lovely yesterday", "do not take off", "don't open the helmet", "never attack")) assertNull(Understanding.read(sentence, false), sentence);
	}

	@Test
	void onlyAnswersToItsName() {
		List<String> jarvis = List.of("Jarvis");
		assertEquals("decolle", Understanding.addressed("Jarvis, décolle !", jarvis));
		assertEquals("ok appelle la mark sept", Understanding.addressed("ok jarvis appelle la mark sept", jarvis));
		assertEquals("decolle", Understanding.addressed("décolle Jarvis", jarvis));
		assertEquals("", Understanding.addressed("Jarvis ?", jarvis));
		assertEquals("", Understanding.addressed("[unk] jarvis [unk]", jarvis));
		assertEquals("decolle", Understanding.addressed("jarviss décolle", jarvis));
		assertNull(Understanding.addressed("décolle", jarvis));
		assertNull(Understanding.addressed("j'ai hier regardé jarvis décoller tout seul", jarvis));
		assertNull(Understanding.addressed("", jarvis));
		assertNull(Understanding.addressed("[unk] décolle", jarvis));
		assertNull(Understanding.addressed("edit", List.of("Edith")));
	}

	@Test
	void takesOtherNames() {
		assertEquals("statut", Understanding.addressed("dis monsieur robot statut", List.of("Monsieur Robot")).replace("dis ", ""));
		assertEquals("statut", Understanding.addressed("charly statut", List.of("Zorblax", "charly")));
		assertNull(Understanding.addressed("monsieur statut", List.of("Monsieur Robot")));
	}

	@Test
	void findsWordsThatSoundAlike() {
		List<String> dictionary = List.of("jardin", "charlie", "véronique", "ultra", "photo", "cathy", "jervis", "maison", "ultime");
		assertEquals("cathy", Sound.closest("Kathi", dictionary, 3).getFirst());
		assertEquals("photo", Sound.closest("Fauto", dictionary, 1).getFirst());
		assertEquals("jervis", Sound.closest("Jarvis", dictionary, 1).getFirst());
		assertTrue(Sound.closest("Xyzzyx", dictionary, 3).isEmpty());
		assertFalse(Sound.closest("Ultron", dictionary, 3).isEmpty());
	}

	@Test
	void warnsOnceUntilItIsBetter() {
		Alarm alarm = new Alarm(0.2f, 0.4f);
		assertFalse(alarm.rings(1f));
		assertTrue(alarm.rings(0.19f));
		assertFalse(alarm.rings(0.05f));
		assertFalse(alarm.rings(0.3f));
		assertFalse(alarm.rings(0.1f));
		assertFalse(alarm.rings(0.5f));
		assertTrue(alarm.rings(0.1f));
	}
}
