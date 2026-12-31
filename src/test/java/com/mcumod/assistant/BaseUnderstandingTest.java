package com.mcumod.assistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.assistant.BaseRequest.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;

class BaseUnderstandingTest {

	private static final List<String> FRENCH = List.of("Porte du hangar", "Porte de la prison", "Lumières", "Moulin", "Coffre 1", "Coffre 2", "Pont-levis", "Lampe de l'atelier", "Ferme à blé", "Ventilation"),
			ENGLISH = List.of("Hangar door", "Cell door", "Lights", "Windmill", "Chest 1", "Chest 2", "Drawbridge", "Workshop lamp", "Wheat farm", "Fan");
	private static final List<String> FRENCH_ROUTINES = List.of("Mode nuit", "Alerte rouge"), ENGLISH_ROUTINES = List.of("Night mode", "Red alert");

	private static BaseRequest french(String sentence) {
		return BaseUnderstanding.read(sentence, true, FRENCH, FRENCH_ROUTINES, false);
	}

	private static BaseRequest english(String sentence) {
		return BaseUnderstanding.read(sentence, false, ENGLISH, ENGLISH_ROUTINES, false);
	}

	private static void french(Kind kind, String name, String... sentences) {
		for (String sentence : sentences) assertEquals(BaseRequest.of(kind, List.of(name), false), french(sentence), sentence);
	}

	private static void english(Kind kind, String name, String... sentences) {
		for (String sentence : sentences) assertEquals(BaseRequest.of(kind, List.of(name), false), english(sentence), sentence);
	}

	private static BaseRequest level(String name, int level) {
		return new BaseRequest(Kind.LEVEL, List.of(name), false, level, "");
	}

	@Test
	void commandsWhatIsNamedInFrench() {
		french(Kind.ON, "Porte du hangar", "ouvre la porte du hangar", "Ouvre la porte du hangar !", "ouvrez la porte du hangar s'il te plaît", "tu peux ouvrir la porte du hangar ?", "est-ce que tu peux ouvrir la porte du hangar",
				"porte du hangar, ouvre-toi", "ouvre-moi la porte hangar", "la porte du hangar, ouvre-la", "ouvre la porte de hangar", "ouvre le hangar", "ouvre la porte du [unk] hangar", "je voudrais ouvrir la porte du hangar maintenant");
		french(Kind.OFF, "Porte du hangar", "ferme la porte du hangar", "refermez la porte du hangar", "peux-tu fermer la porte du hangar", "referme le hangar");
		french(Kind.ON, "Lumières", "allume les lumières", "allumez la lumière", "rallume les lumières", "active les lumières", "mets les lumières en marche", "toutes les lumières, allume");
		french(Kind.OFF, "Lumières", "éteins les lumières", "éteint la lumière", "éteignez les lumières", "coupe les lumières", "éteins toutes les lumières", "éteins les lumières tout de suite");
		french(Kind.ON, "Moulin", "démarre le moulin", "lance le moulin", "mets le moulin en route", "fais tourner le moulin", "enclenche le moulin");
		french(Kind.OFF, "Moulin", "arrête le moulin", "stoppe le moulin", "stop moulin", "mets le moulin à l'arrêt", "arrête-moi ce moulin");
		french(Kind.TOGGLE, "Pont-levis", "bascule le pont-levis", "actionne le pont levis", "inverse le pont-levis");
		french(Kind.ON, "Lampe de l'atelier", "allume la lampe de l'atelier", "allume l'atelier", "allume la lampe atelier", "allume la lampe");
		french(Kind.ON, "Ferme à blé", "allume la ferme à blé", "allume la ferme");
		french(Kind.OFF, "Ferme à blé", "ferme la ferme à blé", "ferme la ferme");
	}

	@Test
	void commandsWhatIsNamedInEnglish() {
		english(Kind.ON, "Hangar door", "open the hangar door", "Open the hangar door, please", "could you open the hangar door?", "hangar door, open", "open up the hangar", "open the door of the hangar", "can you please open the hangar door now");
		english(Kind.OFF, "Hangar door", "close the hangar door", "shut the hangar door", "shut the hangar");
		english(Kind.ON, "Lights", "turn on the lights", "turn the lights on", "switch the lights on", "lights on", "put the lights on", "turn on the light");
		english(Kind.OFF, "Lights", "turn off the lights", "turn the lights off", "switch off the lights", "lights off", "kill the lights", "cut the lights", "turn all the lights off");
		english(Kind.ON, "Windmill", "start the windmill", "activate the windmill", "power up the windmill");
		english(Kind.OFF, "Windmill", "stop the windmill", "shut down the windmill", "power down the windmill", "disable the windmill");
		english(Kind.TOGGLE, "Drawbridge", "toggle the drawbridge", "flip the drawbridge");
		english(Kind.OFF, "Workshop lamp", "turn off the lamp in the workshop", "turn the workshop lamp off", "turn off the lamp");
	}

	@Test
	void tellsNumbersFromEachOther() {
		french(Kind.DEVICE, "Coffre 1", "état du coffre 1", "état du coffre un", "contenu du coffre un");
		french(Kind.DEVICE, "Coffre 2", "état du coffre 2", "état du coffre deux", "que contient le coffre deux", "coffre deux");
		english(Kind.DEVICE, "Chest 2", "status of chest two", "what is in chest 2", "chest two", "status of chest to");
		assertEquals(BaseRequest.about(Kind.NOWHERE, "coffre 3"), french("ouvre le coffre 3"));
		assertEquals(BaseRequest.of(Kind.DEVICE, List.of("Coffre 1", "Coffre 2"), false), french("état du coffre"));
		assertEquals(BaseRequest.of(Kind.DEVICE, List.of("Coffre 1", "Coffre 2"), true), french("état des coffres"));
		List<String> doors = List.of("Porte 1", "Porte 2", "Porte 22");
		assertEquals(BaseRequest.of(Kind.ON, List.of("Porte 22"), false), BaseUnderstanding.read("ouvre la porte vingt-deux", true, doors, List.of(), false));
		assertEquals(BaseRequest.of(Kind.ON, List.of("Porte 2"), false), BaseUnderstanding.read("ouvre la porte deux", true, doors, List.of(), false));
		assertEquals(BaseRequest.of(Kind.ON, List.of("Porte deux"), false), BaseUnderstanding.read("ouvre la porte 2", true, List.of("Porte une", "Porte deux"), List.of(), false));
		// A bare number is a suit elsewhere: not here.
		assertEquals(Kind.NOWHERE, BaseUnderstanding.read("ouvre la porte huit", true, doors, List.of(), false).kind());
	}

	@Test
	void setsHowMuch() {
		for (String sentence : List.of("mets la ventilation à 10", "règle la ventilation sur dix", "ventilation à 10", "monte la ventilation à dix", "allume la ventilation à 10", "mets la ventilation au niveau dix", "règle la vitesse de la ventilation à 10")) assertEquals(level("Ventilation", 10), french(sentence), sentence);
		for (String sentence : List.of("mets la ventilation à 50 %", "ventilation à cinquante pour cent", "mets la ventilation à moitié")) assertEquals(level("Ventilation", 8), french(sentence), sentence);
		for (String sentence : List.of("mets la ventilation à fond", "ventilation au maximum", "mets la ventilation à cent pour cent", "mets la ventilation à quinze")) assertEquals(level("Ventilation", 15), french(sentence), sentence);
		assertEquals(level("Ventilation", 0), french("mets la ventilation à zéro"));
		assertEquals(level("Ventilation", 20), french("mets la ventilation à 20")); // too much: the server says so
		for (String sentence : List.of("baisse la ventilation", "règle la ventilation")) assertEquals(level("Ventilation", BaseRequest.NONE), french(sentence), sentence);
		for (String sentence : List.of("set the fan to 10", "set the fan to ten", "fan at ten", "turn the fan up to ten", "set the fan level to ten")) assertEquals(level("Fan", 10), english(sentence), sentence);
		assertEquals(level("Fan", 8), english("set the fan to fifty percent"));
		assertEquals(level("Fan", 15), english("set the fan to maximum"));
		assertEquals(level("Chest 2", 5), english("set chest 2 to 5"));
		assertEquals(Kind.UNKNOWN, french("éteins la ventilation à 10").kind());

		assertEquals(10, BaseUnderstanding.level("dix", true));
		assertEquals(8, BaseUnderstanding.level("à cinquante pour cent", true));
		assertEquals(15, BaseUnderstanding.level("à fond", true));
		assertEquals(0, BaseUnderstanding.level("zero", false));
		for (String sentence : List.of("ouvre la porte", "trente", "dix portes", "pas dix")) assertEquals(BaseRequest.NONE, BaseUnderstanding.level(sentence, true), sentence);
	}

	@Test
	void asksWhichWhenItIsNotClear() {
		BaseRequest doors = BaseRequest.of(Kind.ON, List.of("Porte du hangar", "Porte de la prison"), false);
		assertEquals(doors, french("ouvre la porte"));
		assertEquals(doors, french("ouvre une porte"));
		assertEquals(BaseRequest.of(Kind.ON, List.of("Porte du hangar", "Porte de la prison"), true), french("ouvre les portes"));
		assertEquals(BaseRequest.of(Kind.OFF, List.of("Porte du hangar", "Porte de la prison"), true), french("ferme toutes les portes"));
		assertEquals(BaseRequest.of(Kind.OFF, List.of("Hangar door", "Cell door"), false), english("close the door"));
		assertEquals(BaseRequest.of(Kind.OFF, List.of("Hangar door", "Cell door"), true), english("close the doors"));
		assertEquals(BaseRequest.of(Kind.OFF, List.of("Hangar door", "Cell door"), true), english("close both doors"));
		// The word that would tell was not heard.
		assertEquals(Kind.UNKNOWN, french("ouvre la porte du [unk]").kind());
		assertEquals(Kind.UNKNOWN, french("ouvre [unk] porte").kind());
		assertEquals(Kind.UNKNOWN, BaseUnderstanding.read("ouvre la porte du [unk]", true, List.of("Porte"), List.of(), false).kind());
		// Two names that differ by a small word only.
		List<String> twins = List.of("Porte du hangar", "Porte hangar");
		assertEquals(BaseRequest.of(Kind.ON, List.of("Porte hangar"), false), BaseUnderstanding.read("ouvre la porte hangar", true, twins, List.of(), false));
		assertEquals(twins, BaseUnderstanding.read("ouvre la porte de hangar", true, twins, List.of(), false).names());
		// The whole of a name goes before a part of a longer one.
		assertEquals(BaseRequest.of(Kind.ON, List.of("Porte"), false), BaseUnderstanding.read("ouvre la porte", true, List.of("Porte du hangar", "Porte"), List.of(), false));
		assertEquals(BaseRequest.of(Kind.ON, List.of("Porte du hangar"), false), BaseUnderstanding.read("ouvre la porte du hangar", true, List.of("Porte", "Porte du hangar"), List.of(), false));
	}

	/** What a production line is told. */
	@Test
	void hasSuitsMade() {
		for (String sentence : List.of("fabrique la Mark 43", "fabrique la mark quarante trois", "fabriquez une Mark 43", "tu peux fabriquer la mark 43 ?", "construis-moi une mark 43", "lance la fabrication de la mark 43", "fabrique l'armure 43", "fabrique-moi la mark 43 s'il te plaît")) assertEquals(BaseRequest.about(Kind.MAKE_SUIT, "mark43"), french(sentence), sentence);
		for (String sentence : List.of("make the Mark 43", "make the mark forty three", "could you build a mark 43?", "produce a mark 43", "start production of the mark 43", "make me a mark 43, please")) assertEquals(BaseRequest.about(Kind.MAKE_SUIT, "mark43"), english(sentence), sentence);
		for (String sentence : List.of("fabrique une armure", "lance la fabrication", "démarre la production")) assertEquals(BaseRequest.about(Kind.MAKE_SUIT, ""), french(sentence), sentence);
		for (String sentence : List.of("make a suit", "start the production")) assertEquals(BaseRequest.about(Kind.MAKE_SUIT, ""), english(sentence), sentence);
		for (String sentence : List.of("où en est la fabrication ?", "où en est la chaîne de production", "où en est la fabrication de la mark 43", "avancement de la fabrication", "la fabrication est bientôt finie ?", "état de la fabrication")) assertEquals(BaseRequest.of(Kind.MAKING), french(sentence), sentence);
		for (String sentence : List.of("how far is the production?", "how is the production line doing", "is the production finished?", "progress of the production", "status of the production line")) assertEquals(BaseRequest.of(Kind.MAKING), english(sentence), sentence);
		for (String sentence : List.of("arrête la fabrication", "stoppe la production", "annule la fabrication de la mark 43", "arrête de fabriquer", "arrête la chaîne de production")) assertEquals(BaseRequest.of(Kind.STOP_MAKING), french(sentence), sentence);
		for (String sentence : List.of("stop the production", "cancel the production", "stop the production line", "abort the production of the mark 43")) assertEquals(BaseRequest.of(Kind.STOP_MAKING), english(sentence), sentence);
	}

	@Test
	void makesNothingThatWasNotAskedFor() {
		for (String sentence : List.of("ne fabrique pas la mark 43", "n'arrête pas la fabrication", "fabrique un gâteau", "fabrique la mark 43 [unk] jamais", "fabrique")) assertFalse(french(sentence) instanceof BaseRequest one && List.of(Kind.MAKE_SUIT, Kind.STOP_MAKING).contains(one.kind()), sentence);
		for (String sentence : List.of("don't make the mark 43", "do not stop the production", "make a cake", "make")) assertFalse(english(sentence) instanceof BaseRequest one && List.of(Kind.MAKE_SUIT, Kind.STOP_MAKING).contains(one.kind()), sentence);
		// What someone has named goes first.
		assertEquals(BaseRequest.of(Kind.OFF, List.of("Fabrication"), false), BaseUnderstanding.read("arrête la fabrication", true, List.of("Fabrication"), List.of(), false));
		// To have a suit on, or come, is another matter.
		for (String sentence : List.of("mets la mark 43", "envoie la mark 43", "où est la mark 43")) assertFalse(french(sentence) instanceof BaseRequest one && one.kind() == Kind.MAKE_SUIT, sentence);
	}

	@Test
	void takesTheAnswer() {
		List<String> doors = List.of("Porte du hangar", "Porte de la prison", "Porte 3");
		for (String sentence : List.of("hangar", "celle du hangar", "la porte du hangar", "la première", "hangar s'il te plaît")) assertEquals(List.of("Porte du hangar"), BaseUnderstanding.choose(sentence, true, doors), sentence);
		for (String sentence : List.of("la prison", "la deuxième", "celle de la prison")) assertEquals(List.of("Porte de la prison"), BaseUnderstanding.choose(sentence, true, doors), sentence);
		for (String sentence : List.of("la porte trois", "la dernière", "la troisième")) assertEquals(List.of("Porte 3"), BaseUnderstanding.choose(sentence, true, doors), sentence);
		assertEquals(doors, BaseUnderstanding.choose("toutes", true, doors));
		assertEquals(doors.subList(0, 2), BaseUnderstanding.choose("les deux", true, doors.subList(0, 2)));
		assertEquals(List.of("Hangar door"), BaseUnderstanding.choose("the first one", false, List.of("Hangar door", "Cell door")));
		assertEquals(List.of("Hangar door", "Cell door"), BaseUnderstanding.choose("both", false, List.of("Hangar door", "Cell door")));
		for (String sentence : List.of("", "la porte", "garage", "pas celle du hangar", "ferme le hangar", "[unk]")) assertTrue(BaseUnderstanding.choose(sentence, true, doors).isEmpty(), sentence);
	}

	@Test
	void doesNothingToWhatIsNotThere() {
		assertEquals(BaseRequest.about(Kind.NOWHERE, "porte garage"), french("ouvre la porte du garage"));
		assertEquals(BaseRequest.about(Kind.NOWHERE, "piscine"), french("allume la piscine"));
		assertEquals(BaseRequest.about(Kind.NOWHERE, "éolienne"), french("arrête l'éolienne"));
		assertEquals(BaseRequest.about(Kind.NOWHERE, "garage door"), english("open the garage door"));
		assertEquals(BaseRequest.about(Kind.NOWHERE, "moulin nord"), french("arrête le moulin nord"));
		// Refused, or two things at once.
		for (String sentence : List.of("n'ouvre pas la porte du hangar", "n'ouvre plus la porte du hangar", "ne ferme jamais la porte", "ouvre la porte du hangar et éteins les lumières", "ouvre et ferme la porte du hangar", "éteins les lumières sans ouvrir la porte du hangar")) {
			BaseRequest request = french(sentence);
			assertTrue(request == null ? Understanding.read(sentence, true) == null : request.kind() == Kind.UNKNOWN || request.kind() == Kind.NOWHERE, sentence + ": " + request);
		}
		for (String sentence : List.of("don't open the hangar door", "do not open the hangar door", "never close the hangar door")) assertEquals(Kind.UNKNOWN, english(sentence).kind(), sentence);
		assertNull(french("bonjour"));
		assertNull(french("il pleut"));
		assertNull(french("[unk] [unk]"));
		assertNull(french("éteins tout"));
	}

	/** Saying how a thing is does not change it. */
	@Test
	void doesNotTakeAQuestionForAnOrder() {
		french(Kind.DEVICE, "Porte du hangar", "la porte du hangar est ouverte ?", "est-ce que la porte du hangar est ouverte", "la porte du hangar est-elle fermée", "est-ce que la porte du hangar est ferme", "porte du hangar", "état de la porte du hangar", "vérifie la porte du hangar");
		french(Kind.DEVICE, "Lumières", "les lumières sont allumées ?", "est-ce que la lumière est allumée", "les lumières sont éteintes");
		english(Kind.DEVICE, "Hangar door", "is the hangar door open?", "is the hangar door closed", "hangar door status", "check the hangar door", "tell me if the hangar door is open");
		english(Kind.DEVICE, "Lights", "are the lights on", "are the lights off?");
	}

	@Test
	void readsWhatIsNamed() {
		french(Kind.DEVICE, "Moulin", "vitesse du moulin", "à quelle vitesse tourne le moulin", "est-ce que le moulin tourne", "comment va le moulin", "donne-moi la vitesse du moulin", "état du moulin", "moulin", "moulin en surcharge ?");
		english(Kind.DEVICE, "Windmill", "windmill speed", "how fast is the windmill", "what is the speed of the windmill", "how is the windmill doing", "is the windmill running");
		assertEquals(BaseRequest.of(Kind.DEVICE, List.of("Moulin", "Coffre 1"), true).names().stream().sorted().toList(), french("état du moulin et du coffre 1").names().stream().sorted().toList());
	}

	@Test
	void tellsHowTheBaseIs() {
		for (String sentence : List.of("état de la base", "rapport de la base", "comment va la base", "comment va la maison ?", "fais-moi un rapport sur la base", "bilan de la base", "un problème à la base ?", "état", "statut", "fais-moi un rapport", "des problèmes ?")) assertEquals(BaseRequest.of(Kind.BASE), french(sentence), sentence);
		for (String sentence : List.of("state of the base", "base status", "how is the base", "how is the house doing", "status report", "status", "any problems?", "what is wrong")) assertEquals(BaseRequest.of(Kind.BASE), english(sentence), sentence);
		// Whoever wears a suit hears about it, as ever.
		for (String sentence : List.of("état", "statut", "fais-moi un rapport", "comment ça va")) assertNull(BaseUnderstanding.read(sentence, true, FRENCH, FRENCH_ROUTINES, true), sentence);
		assertEquals(BaseRequest.of(Kind.BASE), BaseUnderstanding.read("état de la base", true, FRENCH, FRENCH_ROUTINES, true));
	}

	@Test
	void tellsHowTheSuitsAre() {
		for (String sentence : List.of("état des armures", "comment vont mes armures", "où sont les armures", "état de toutes les armures", "état des armure", "quelles armures sont là ?")) assertEquals(BaseRequest.of(Kind.SUITS), french(sentence), sentence);
		for (String sentence : List.of("state of the suits", "how are my suits", "where are the suits", "list the suits")) assertEquals(BaseRequest.of(Kind.SUITS), english(sentence), sentence);
		for (String sentence : List.of("état de la mark 43", "où est la Mark quarante-trois", "charge de la mark 43")) assertEquals(BaseRequest.about(Kind.SUITS, "mark43"), french(sentence), sentence);
		for (String sentence : List.of("where is the mark 43", "status of mark forty-three")) assertEquals(BaseRequest.about(Kind.SUITS, "mark43"), english(sentence), sentence);
		assertNull(french("état de l'armure"));
		assertNull(french("donne-moi la mark 43"));
	}

	@Test
	void knowsMachinesByWhatTheyAre() {
		assertEquals(BaseRequest.about(Kind.MACHINE, "generator"), french("état du générateur"));
		assertEquals(BaseRequest.about(Kind.MACHINE, "generator"), french("état du réacteur"));
		assertEquals(BaseRequest.about(Kind.MACHINE, "generator"), english("reactor status"));
		assertEquals(BaseRequest.about(Kind.MACHINE, "motor"), english("how is the engine"));
		assertNull(BaseUnderstanding.read("état du réacteur", true, FRENCH, FRENCH_ROUTINES, true));
		// Unless one is called that.
		assertEquals(BaseRequest.of(Kind.DEVICE, List.of("Réacteur"), false), BaseUnderstanding.read("état du réacteur", true, List.of("Réacteur"), List.of(), true));
	}

	@Test
	void runsRoutines() {
		french(Kind.ROUTINE, "Mode nuit", "mode nuit", "lance le mode nuit", "active le mode nuit", "passe en mode nuit", "mets le mode nuit", "exécute la routine mode nuit", "lance la nuit");
		french(Kind.ROUTINE, "Alerte rouge", "alerte rouge", "déclenche l'alerte rouge", "alerte rouge !");
		english(Kind.ROUTINE, "Night mode", "night mode", "start night mode", "activate night mode", "go to night mode", "run the night mode routine");
		assertEquals(Kind.UNKNOWN, french("arrête le mode nuit").kind());
		assertEquals(Kind.UNKNOWN, french("n'active pas le mode nuit").kind());
		// The same name for both: what is to be done tells.
		List<String> both = List.of("Nuit");
		assertEquals(Kind.ROUTINE, BaseUnderstanding.read("lance nuit", true, both, both, false).kind());
		assertEquals(Kind.OFF, BaseUnderstanding.read("éteins nuit", true, both, both, false).kind());
	}

	/** What the scene of a base says to it, which nothing else checks for as long as nobody plays it. */
	@Test
	void understandsTheScene() {
		List<String> names = List.of("Hangar door", "Cell door", "Fan", "Chest", "Main reactor"), routines = List.of("Night mode", "Red alert", "Battle");
		BiFunction<String, Boolean, BaseRequest> read = (sentence, equipped) -> BaseUnderstanding.read(BaseUnderstanding.without(sentence, List.of("Jarvis")), false, names, routines, equipped);
		for (boolean equipped : new boolean[] {true, false}) {
			assertEquals(BaseRequest.of(Kind.ON, List.of("Hangar door"), false), read.apply("Jarvis, could you open the hangar door, please?", equipped));
			assertEquals(BaseRequest.of(Kind.OFF, List.of("Hangar door"), false), read.apply("close the hangar", equipped));
			assertEquals(BaseRequest.of(Kind.TOGGLE, List.of("Cell door"), false), read.apply("toggle the cell door", equipped));
			assertEquals(BaseRequest.of(Kind.OFF, List.of("Hangar door", "Cell door"), true), read.apply("close both doors", equipped));
			assertEquals(level("Fan", 10), read.apply("set the fan to 10", equipped));
			assertEquals(level("Fan", BaseRequest.NONE), read.apply("set the fan", equipped));
			assertEquals(level("Fan", 40), read.apply("set the fan to 40", equipped));
			assertEquals(BaseRequest.of(Kind.OFF, List.of("Fan"), false), read.apply("turn the fan off", equipped));
			assertEquals(BaseRequest.of(Kind.ON, List.of("Chest"), false), read.apply("open the chest", equipped));
			assertEquals(BaseRequest.of(Kind.DEVICE, List.of("Chest"), false), read.apply("status of the chest", equipped));
			assertEquals(BaseRequest.of(Kind.BASE), read.apply("state of the base", equipped));
			assertEquals(BaseRequest.of(Kind.ROUTINE, List.of("Red alert"), false), read.apply("start the red alert", equipped));
			assertEquals(BaseRequest.of(Kind.ROUTINE, List.of("Battle"), false), read.apply("battle", equipped));
			for (String other : List.of("call the mark 43", "send the mark 43 back to its station", "what can you do", "")) assertNull(read.apply(other, equipped), other);
		}
		assertNull(read.apply("status report", true));
		assertEquals(BaseRequest.of(Kind.BASE), read.apply("status report", false));
		assertEquals(BaseRequest.of(Kind.DEVICE, List.of("Main reactor"), false), read.apply("reactor status", false));
		assertEquals(List.of("Cell door"), BaseUnderstanding.choose("the cell one", false, List.of("Hangar door", "Cell door")));
		assertEquals(8, BaseUnderstanding.level("fifty percent", false));
		assertEquals(List.of("Porte du hangar"), BaseUnderstanding.choose("celle du hangar", true, List.of("Porte du hangar", "Porte de la prison")));
		assertEquals(BaseRequest.about(Kind.NOWHERE, "garage door"), read.apply("open the garage door", false));
	}

	@Test
	void whereThePodIs() {
		for (String sentence : List.of("où est la Mark 7", "où est la mark sept ?", "où est le pod")) assertEquals(BaseRequest.about(Kind.SUITS, "mark7"), BaseUnderstanding.read(sentence, true, FRENCH, FRENCH_ROUTINES, false), sentence);
		for (String sentence : List.of("where is the mark 7", "where is the pod")) assertEquals(BaseRequest.about(Kind.SUITS, "mark7"), BaseUnderstanding.read(sentence, false, ENGLISH, ENGLISH_ROUTINES, false), sentence);
		for (boolean equipped : new boolean[]{true, false}) {
			assertNull(BaseUnderstanding.read("prépare le pod", true, FRENCH, FRENCH_ROUTINES, equipped));
			assertNull(BaseUnderstanding.read("prepare the pod", false, ENGLISH, ENGLISH_ROUTINES, equipped));
		}
	}

	/** Whatever is around, equipped or not. */
	@Test
	void leavesEveryOtherOrderAlone() {
		for (boolean equipped : new boolean[] {true, false}) for (Order order : Order.values()) {
			if (order == Order.STATUS && !equipped || order == Order.HELLO) continue;
			assertNull(BaseUnderstanding.read(order.frenchExample, true, FRENCH, FRENCH_ROUTINES, equipped), order.frenchExample);
			assertNull(BaseUnderstanding.read(order.englishExample, false, ENGLISH, ENGLISH_ROUTINES, equipped), order.englishExample);
		}
		for (String sentence : List.of("prépare l'armure", "prépare la mark 3", "active mon armure", "coupe les propulseurs", "active les propulseurs", "arrête de voler", "ouvre mon masque", "ferme la visière", "baisse la visière", "coupe le micro", "arrête d'écouter", "arrête de le protéger", "mets-le dans la Mark 46",
				"lance une analyse", "active le pilotage à distance", "envoie la mark 43 affronter ma cible", "donne ma position", "combien d'énergie il reste", "niveau de la batterie", "quels sont les dégâts", "comment va l'armure", "qu'est-ce que c'est", "où suis-je", "mets moi dans la mark 46",
				"appelle la quarante deux", "Mark 42", "protège Steve", "aide-moi", "tais-toi", "envoie la mark 7 au hangar", "referme-toi sur lui")) assertNull(BaseUnderstanding.read(sentence, true, FRENCH, FRENCH_ROUTINES, true), sentence);
		for (String sentence : List.of("prepare the suit", "prepare the mark 3", "cut the thrusters", "open my mask", "close helmet", "lower the visor", "stop listening", "stop protecting him", "put him in a suit", "put the suit away", "switch to remote control", "what is this", "where am I", "how much power is left", "reactor status",
				"damage report", "how is the suit", "what can you do", "close around him", "take off the suit", "kill my target", "fire")) assertNull(BaseUnderstanding.read(sentence, false, ENGLISH, ENGLISH_ROUTINES, true), sentence);
	}

	/** A door is never a suit, whatever it is called; and a helmet is never a door. */
	@Test
	void keepsTheTwoApart() {
		List<String> names = List.of("Porte armures", "Mark", "Casque", "Propulseurs", "Réacteur");
		assertEquals(BaseRequest.of(Kind.ON, List.of("Porte armures"), false), BaseUnderstanding.read("ouvre la porte armures", true, names, List.of(), true));
		assertEquals(Kind.NOWHERE, BaseUnderstanding.read("ouvre la porte de l'armure", true, List.of("Porte du hangar"), List.of(), false).kind());
		assertEquals(Kind.NOWHERE, BaseUnderstanding.read("ouvre la porte 43", true, List.of("Porte du hangar"), List.of(), false).kind());
		for (String sentence : List.of("ouvre le casque", "coupe les propulseurs", "active les propulseurs", "appelle la mark 43", "ferme le casque")) assertNull(BaseUnderstanding.read(sentence, true, names, List.of(), false), sentence);
		assertTrue(SpokenName.isTaken("Casque", true));
		assertTrue(SpokenName.isTaken("Propulseurs", true));
		assertTrue(SpokenName.isTaken("Helmet", false));
		for (String name : FRENCH) assertFalse(SpokenName.isTaken(name, true), name);
		for (String name : ENGLISH) assertFalse(SpokenName.isTaken(name, false), name);
	}

	/** Whatever a name is, its owner can have it done by saying it as it is written. */
	@Test
	void hearsAnyName() {
		for (String name : List.of("A", "Porte A", "Porte D", "Été", "Aujourd'hui", "Le Grand Hall", "Marche", "Arrêt d'urgence", "Niveau 3", "L'eau", "Feu !", "Zone 51", "Lift", "Light", "La", "2 par 2", "État")) {
			BaseRequest request = BaseUnderstanding.read("bascule " + name, true, List.of(name, "Autre chose"), List.of(), false);
			assertNotNull(request, name);
			assertEquals(List.of(name), request.names(), name + ": " + request);
			assertEquals(Kind.TOGGLE, request.kind(), name);
		}
	}

	@Test
	void takesItsNameOff() {
		List<String> names = List.of("Jarvis");
		assertEquals("ouvre la porte à 50 pourcent", BaseUnderstanding.without("Jarvis, ouvre la porte à 50 %", names));
		assertEquals("ne ouvre plus la porte d", BaseUnderstanding.without("Jarvis n'ouvre plus la porte D", names));
		assertEquals("ouvre la porte", BaseUnderstanding.without("ouvre la porte, Jarvis", names));
		assertEquals("ouvre la porte", BaseUnderstanding.without("Jarviss ouvre la porte", names));
		assertEquals("ouvre la porte", BaseUnderstanding.without("ouvre la porte", names));
		assertEquals("statut", BaseUnderstanding.without("Monsieur Robot, statut", List.of("Monsieur Robot")));
	}

	@Test
	void saysNumbers() {
		for (boolean french : new boolean[] {true, false}) for (int i = 0; i <= 100; i++) {
			List<String> words = Numbers.say(i, french);
			List<String> plain = words.stream().map(Sound::plain).toList();
			assertEquals(new Numbers.Found(i, words.size()), Numbers.read(plain, 0, french), plain.toString());
			assertTrue(Numbers.words(french).containsAll(words), words.toString());
		}
		assertEquals(List.of("soixante", "et", "onze"), Numbers.say(71, true));
		assertEquals(List.of("quatre", "vingt", "dix", "sept"), Numbers.say(97, true));
		assertEquals(List.of("quatre", "vingt", "un"), Numbers.say(81, true));
		assertEquals(List.of("forty", "two"), Numbers.say(42, false));
	}

	@Test
	void spellsNames() {
		assertEquals(List.of("porte", "deux"), SpokenName.words("Porte 2", true, word -> true));
		assertEquals(List.of("porte", "vingt", "deux"), SpokenName.words("Porte 22", true, word -> true));
		assertEquals(List.of("lampe", "de", "l'", "atelier"), SpokenName.words("Lampe de l'atelier", true, word -> !word.contains("'")));
		assertEquals(List.of("aujourd'hui"), SpokenName.words("Aujourd’hui", true, word -> true));
		assertEquals(List.of("pont", "levis"), SpokenName.words("Pont-levis", true, word -> true));
		assertEquals(List.of("zone", "fifty", "one"), SpokenName.words("Zone51", false, word -> true));
		assertTrue(SpokenName.words("!?", true, word -> true).isEmpty());
	}

	/** The microphone writes nothing else than these: without one of them, that order could only be typed. */
	@Test
	void everyWordOfAnOrderIsListenedFor() {
		for (boolean french : new boolean[] {true, false}) {
			List<String> heard = new ArrayList<>(BaseUnderstanding.vocabulary(french));
			heard.addAll(Understanding.vocabulary(french));
			for (String word : french ? List.of("ouvre", "éteins", "allume", "ferme", "mets", "à", "fond", "état", "des", "armures", "base", "treize", "quatorze", "quinze", "zéro", "toutes", "première", "mode", "lance")
					: List.of("open", "close", "turn", "on", "off", "set", "to", "thirteen", "fourteen", "fifteen", "zero", "percent", "state", "suits", "base", "first", "both", "run")) assertTrue(heard.contains(word), word);
		}
	}

	private static BaseRequest ready(int kind, String suit, String... names) {
		return new BaseRequest(Kind.PREPARE, List.of(names), false, kind, suit);
	}

	@Test
	void preparesASuitWhereItIsAsked() {
		List<String> names = List.of("Terrasse", "Atelier nord", "Porte du hangar");
		for (String sentence : List.of("prépare la mark 6 sur la terrasse", "Prépare la Mark six sur la terrasse !", "préparez la mark 6 terrasse", "tu peux préparer la mark 6 sur la terrasse ?"))
			assertEquals(ready(BaseRequest.NONE, "mark6", "Terrasse"), BaseUnderstanding.read(sentence, true, names, List.of(), true), sentence);
		assertEquals(ready(BaseRequest.NONE, "mark3", "Atelier nord"), BaseUnderstanding.read("prépare la mark 3 à l'atelier", true, names, List.of(), false));
		assertEquals(ready(BaseRequest.NONE, "", "Terrasse"), BaseUnderstanding.read("prépare une armure sur la terrasse", true, names, List.of(), false));
		assertEquals(ready(BaseRequest.RING, "mark3"), BaseUnderstanding.read("prépare la mark 3 sur l'anneau", true, names, List.of(), false));
		assertEquals(ready(BaseRequest.PLATFORM, "mark3"), BaseUnderstanding.read("prépare la mark 3 sur la plateforme d'enfilage", true, names, List.of(), false));
		assertEquals(ready(BaseRequest.NONE, "mark6", "Terrace"), BaseUnderstanding.read("get the mark 6 ready on the terrace", false, List.of("Terrace"), List.of(), false));
		assertEquals(ready(BaseRequest.RING, "mark3"), BaseUnderstanding.read("prepare the mark 3 in the ring", false, List.of(), List.of(), false));
		assertEquals(BaseRequest.about(Kind.NOWHERE, "balcon"), BaseUnderstanding.read("prépare la mark 6 sur le balcon", true, names, List.of(), false));
	}

	@Test
	void withoutAPlaceThatIsAnOrderLikeAnyOther() {
		for (String sentence : List.of("prépare la mark 3", "prépare l'armure", "prépare-moi la mark 6")) assertNull(BaseUnderstanding.read(sentence, true, List.of("Terrasse"), List.of(), true), sentence);
		assertFalse(BaseUnderstanding.read("ne prépare pas la mark 3 sur la terrasse", true, List.of("Terrasse"), List.of(), true) instanceof BaseRequest one && one.kind() == Kind.PREPARE);
	}
}
