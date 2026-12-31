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
	void sendsASuitAfterSomebody() {
		french(Order.ATTACK, "", "attaque ma cible", "affronte ma cible", "envoie une armure attaquer ma cible", "élimine-le", "neutralise la cible", "envoie une armure combattre cet ennemi");
		french(Order.ATTACK, "mark43", "envoie la Mark 43 affronter ma cible", "la mark quarante-trois attaque", "que la mark 43 attaque la cible", "envoie la mark 43 contre ma cible");
		french(Order.ATTACK, "mark42", "envoie la mark 42 affronter ma cible");
		english(Order.ATTACK, "", "attack my target", "send a suit after my target", "destroy him", "kill my target");
		english(Order.ATTACK, "mark43", "send the mark 43 after my target", "send the mark forty-three to attack my target", "mark 43 attack that target");
	}

	/** Whoever steers a Mark 42 says the same words: they stay theirs, and only theirs. */
	@Test
	void doesNotStealFromTheOneThatIsSteered() {
		french(Order.REMOTE, "", "attaque", "attaque la cible", "tire", "frappe", "l'armure attaque", "va là-bas", "avance là-bas");
		french(Order.REMOTE, "mark42", "la mark 42 attaque", "la mark 42 avance");
		english(Order.REMOTE, "", "attack", "attack that target", "fire", "shoot", "the suit attack", "go over there");
		english(Order.REMOTE, "mark42", "mark 42 attack", "mark 42 shoot");
	}

	@Test
	void protectsSomebody() {
		french(Order.PROTECT, "", "protège-le", "protège cette personne", "défends-le", "couvre-le", "escorte-le", "veille sur lui", "envoie une armure le protéger");
		french(Order.PROTECT, "mark7", "envoie la Mark 7 le protéger", "que la mark sept le protège");
		english(Order.PROTECT, "", "protect him", "guard her", "cover him", "keep them safe", "watch over him", "send a suit to protect him");
		english(Order.PROTECT, "mark7", "send the mark 7 to protect him", "mark seven guard him");
	}

	@Test
	void closesOnSomebody() {
		french(Order.WEAR, "mark46", "mets-le dans la Mark 46", "enferme-le dans la Mark 46", "enfile-lui la mark 46", "donne-lui la mark 46");
		french(Order.WEAR, "", "mets-le dans une armure", "habille-le", "enferme-le", "referme-toi sur lui");
		english(Order.WEAR, "mark46", "put him in the mark 46", "lock her inside the mark 46", "give him the mark 46");
		english(Order.WEAR, "", "suit him up", "put him in a suit", "close around him");
	}

	@Test
	void sendsASuitHome() {
		french(Order.STATION, "mark43", "renvoie la Mark 43 à sa station", "la mark 43 rentre à la base", "ramène la mark 43 à la maison", "mark 43 rentre");
		french(Order.STATION, "", "rentre à la station", "renvoie l'armure à sa station", "retourne à la base", "arrête de le protéger", "libère-le");
		english(Order.STATION, "mark43", "send the mark 43 back to its station", "return the mark 43 to its station", "mark 43 go home");
		english(Order.STATION, "", "go home", "send the suit back to its station", "return to your station", "stop protecting him", "release him");
		// Without its station it is the one that is worn, as before.
		french(Order.SEND_SUIT, "mark43", "renvoie la mark 43");
		english(Order.SEND_SUIT, "mark43", "send the mark 43 home");
	}

	@Test
	void repairsASuit() {
		french(Order.REPAIR, "mark43", "répare la Mark 43", "réparer la mark quarante-trois", "tu peux réparer la mark 43", "envoie la mark 43 se faire réparer");
		french(Order.REPAIR, "mark7", "Répare la Mark VII");
		french(Order.REPAIR, "", "répare mes armures", "répare mon armure", "répare toutes les armures", "répare");
		english(Order.REPAIR, "mark43", "repair the Mark 43", "fix the mark forty-three", "get the mark 43 repaired");
		english(Order.REPAIR, "", "repair my suits", "repair my armor", "fix my suit");
		assertNull(Understanding.read("ne répare pas la mark 43", true));
		// How it fares is still another question, and so is getting it ready.
		french(Order.ARMOR, "mark43", "état de la mark 43");
		french(Order.CALL_SUIT, "mark43", "prépare la mark 43");
		french(Order.CALL_SUIT, "", "prépare l'armure", "prépare mon armure");
		french(Order.CALL_SUIT, "mark3", "prépare la mark 3");
		french(Order.CALL_SUIT, "mark7", "prépare le pod", "Prépare le pod !", "appelle le pod", "envoie le pod", "prépare le pod de la mark sept");
		french(Order.CALL_SUIT, "mark44", "envoie le pod de la Hulkbuster");
		english(Order.CALL_SUIT, "mark7", "prepare the pod", "call the pod", "send the pod", "get the pod ready");
		english(Order.CALL_SUIT, "", "prepare the suit", "prepare my armor");
		english(Order.CALL_SUIT, "mark3", "prepare the mark 3");
		english(Order.ARMOR, "", "how is the armor");
	}

	@Test
	void hearsWhoIsNamed() {
		List<String> here = List.of("Steve", "Alex_42", "Mark", "Le_Roi", "hulk");
		String[][] french = {{"protège Steve", "PROTECT", "", "Steve"}, {"envoie la Mark 7 protéger Steve", "PROTECT", "mark7", "Steve"}, {"enferme Steve dans la Mark 46", "WEAR", "mark46", "Steve"},
				{"mets alex_42 dans la mark 46", "WEAR", "mark46", "Alex_42"}, {"envoie la mark 7 protéger Mark", "PROTECT", "mark7", "Mark"}, {"protège hulk", "PROTECT", "", "hulk"}, {"protège Le_Roi", "PROTECT", "", "Le_Roi"},
				{"attaque Steve", "ATTACK", "", "Steve"}, {"envoie la mark 43 affronter Steve", "ATTACK", "mark43", "Steve"},
				{"protège-moi", "PROTECT", "", Understanding.ME}, {"envoie la mark 7 me protéger", "PROTECT", "mark7", Understanding.ME},
				{"protège Steve avec la Mark 7", "PROTECT", "mark7", "Steve"}, {"enferme Steve dans une armure", "WEAR", "", "Steve"}, {"mets-le dans la Mark 46", "WEAR", "mark46", ""}, {"renvoie la Mark 7 à sa station", "STATION", "mark7", ""},
				{"protège Bob", "PROTECT", "", "bob"}, {"mets Bob dans la mark 46", "WEAR", "mark46", "bob"}, {"protège-le", "PROTECT", "", ""}, {"protège le villageois", "PROTECT", "", ""}, {"attaque ma cible", "ATTACK", "", ""},
				{"mets-le dans la mark 46", "WEAR", "mark46", ""}, {"appelle la mark 7", "CALL_SUIT", "mark7", ""}, {"envoie la hulkbuster", "CALL_SUIT", "mark44", ""}, {"mets-moi dans la mark 46", "CALL_SUIT", "mark46", ""}};
		for (String[] it : french) assertEquals(new Understanding.Request(Order.valueOf(it[1]), it[2], it[3]), Understanding.read(it[0], true, here), it[0]);
		String[][] english = {{"protect Steve", "PROTECT", "", "Steve"}, {"send the mark 7 to protect Alex_42", "PROTECT", "mark7", "Alex_42"}, {"put Steve in the mark 46", "WEAR", "mark46", "Steve"}, {"attack Steve", "ATTACK", "", "Steve"},
				{"protect me", "PROTECT", "", Understanding.ME}, {"protect Bob", "PROTECT", "", "bob"}, {"put Bob in the mark 46", "WEAR", "mark46", "bob"}, {"put him in the mark 46", "WEAR", "mark46", ""}, {"protect the villager", "PROTECT", "", ""},
				{"call the mark 7", "CALL_SUIT", "mark7", ""}, {"put me in the mark 46", "CALL_SUIT", "mark46", ""}};
		for (String[] it : english) assertEquals(new Understanding.Request(Order.valueOf(it[1]), it[2], it[3]), Understanding.read(it[0], false, here), it[0]);
	}

	@Test
	void lendsASuitToWhoeverIsNamed() {
		List<Someone> here = List.of(new Someone("Dark_Wolf", "Valentin"), new Someone("Une", ""));
		String[] french = {"prête %s à Valentin", "donne %s à Valentin", "donne à Valentin %s", "envoie %s à Valentin", "envoie %s sur Valentin", "passe %s à Valentin", "confie %s à Valentin", "mets %s sur Valentin", "équipe Valentin avec %s", "mets Valentin dans %s"};
		for (String way : french) for (boolean heard : new boolean[] {false, true}) {
			lent("mark7", "Dark_Wolf", way.formatted("la mark sept"), true, here, heard);
			lent("", "Dark_Wolf", way.formatted("une armure"), true, here, heard);
		}
		for (String way : List.of("équipe Valentin", "habille Valentin")) lent("", "Dark_Wolf", way, true, here, true);
		for (String way : List.of("lend %s to Dark Wolf", "give %s to Dark Wolf", "send %s to Dark Wolf", "put %s on Dark Wolf", "lend Dark Wolf %s")) lent("mark7", "Dark_Wolf", way.formatted("the mark seven"), false, List.of(new Someone("Dark_Wolf", "")), false);
		for (String way : List.of("suit up Dark Wolf", "dress Dark Wolf")) lent("", "Dark_Wolf", way, false, List.of(new Someone("Dark_Wolf", "")), false);
		// "Sept à" comes out of the microphone as another word.
		for (String seven : List.of("sais", "cet", "cette")) lent("mark7", "Dark_Wolf", "prête là mark " + seven + " à valentin", true, here, true);
		// Never to whoever speaks because the name was lost on the way.
		for (String way : List.of("prête %s à [unk]", "donne %s à [unk]", "envoie %s sur [unk]")) lent("mark7", Understanding.SOMEBODY, way.formatted("la mark sept"), true, here, true);
		lent("mark7", "bob", "donne la mark 7 à Bob", true, here, false);
		lent("mark7", "", "envoie la mark sept sur lui", true, here, true);
		lent("mark7", "", "prête lui la mark sept", true, here, true);
		lent("mark7", Understanding.ME, "prête moi la mark sept", true, here, true);
		for (String mine : List.of("envoie la mark sept", "donne moi la mark sept", "envoie moi la mark sept", "la mark sept est prête", "la mark sept prête", "envoie la mark sept à côté"))
			assertEquals(new Understanding.Request(Order.CALL_SUIT, "mark7", ""), Understanding.read(mine, true, here, true).request(), mine);
		assertEquals(new Understanding.Request(Order.CALL_SUIT, "", ""), Understanding.read("envoie une armure", true, here, true).request());
		assertEquals(Order.STATION, Understanding.read("renvoie la mark sept à sa station", true, here, true).request().order());
		assertNull(Understanding.read("ne donne pas la mark sept à Valentin", true, here, true));
	}

	@Test
	void neverHearsOfAMarkForty() {
		for (String heard : List.of("appelle là mark quarante deux", "appelle là mark quarante de", "appelle là mark quarante", "appelle là mark quarante d'", "appelle là mark quarante du", "appelle là mark quarante [unk]", "appelle là quarante"))
			assertEquals(new Understanding.Request(Order.CALL_SUIT, "mark42", ""), Understanding.read(heard, true, List.of(), true).request(), heard);
		assertEquals("mark42", Understanding.read("call the mark forty", false, List.of(), true).request().suit());
		for (String[] other : new String[][] {{"trois", "43"}, {"quatre", "44"}, {"cinq", "45"}, {"six", "46"}, {"sept", "47"}}) assertEquals("mark" + other[1], Understanding.read("appelle là mark quarante " + other[0], true, List.of(), true).request().suit());
		// Typed, it is what it says.
		assertEquals("mark40", Understanding.read("appelle la mark 40", true, List.of(), false).request().suit());
		lent("mark42", "Tony", "mes tony dans là mark quarante deux", true, List.of(new Someone("Tony", "")), true);
	}

	private static void lent(String suit, String who, String sentence, boolean french, List<Someone> here, boolean heard) {
		assertEquals(new Understanding.Request(Order.WEAR, suit, who), Understanding.read(sentence, french, here, heard).request(), sentence + (heard ? ", heard" : ""));
	}

	/** One example each, the two languages next to each other: none may be taken for another. */
	@Test
	void everyOrderKeepsItsOwnWords() {
		for (Order order : Order.values()) for (boolean inFrench : new boolean[]{true, false}) {
			for (List<String> players : List.of(List.<String>of(), List.of("Steve", "Mark"))) assertEquals(order, Understanding.read(order.example(inFrench), inFrench, players).order(), order.example(inFrench));
		}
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
		for (String sentence : List.of("j'ai mangé du fromage hier", "il pleut", "[unk]x blabla", "ne décolle pas", "n'ouvre pas le casque", "ne renvoie jamais mon armure", "ne le protège pas")) assertNull(Understanding.read(sentence, true), sentence);
		for (String sentence : List.of("the weather was lovely yesterday", "do not take off", "don't open the helmet", "never attack", "do not protect him")) assertNull(Understanding.read(sentence, false), sentence);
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
