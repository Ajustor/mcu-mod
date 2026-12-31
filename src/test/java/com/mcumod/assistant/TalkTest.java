package com.mcumod.assistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.assistant.Understanding.Meant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Which sentences are for a talk, and which stay orders whoever listens. */
class TalkTest {

	private static boolean talks(String sentence, boolean french) {
		Meant meant = Understanding.read(sentence, french, List.of(), false);
		return Understanding.isTalk(sentence, null, meant == null ? null : meant.request(), french);
	}

	@Test
	void ordersStayOrders() {
		List<String> wrong = new ArrayList<>();
		for (Order order : Order.values()) for (boolean french : new boolean[] {true, false}) if (talks(order.example(french), french)) wrong.add(order.example(french));
		for (String sentence : List.of("énergie", "combien il me reste d'énergie s'il te plaît", "envoie moi la mark sept tout de suite", "décolle maintenant", "tu peux ouvrir mon casque", "renvoie la mark 42 à sa station", "où est-ce que je suis",
				"donne moi un rapport", "jarvis atterris vite s'il te plaît", "qu'est-ce que c'est que ça", "protège moi", "répare la mark trois", "comment va mon armure")) if (talks(sentence, true)) wrong.add(sentence);
		for (String sentence : List.of("how much power do we have left", "send me the mark seven right now", "take off please", "could you open my helmet", "where am i", "what is that")) if (talks(sentence, false)) wrong.add(sentence);
		assertEquals(List.of(), wrong);
	}

	@Test
	void talkIsTalk() {
		List<String> wrong = new ArrayList<>();
		for (String sentence : List.of("quel est le sens de la vie", "tu es toujours là mon ami", "raconte moi une blague sur le Capitaine Rogers", "que penses tu du général Ross", "est-ce que tu as déjà eu peur de voler pendant une tempête",
				"pourquoi Tony a construit une armure aussi grosse pendant la nuit")) if (!talks(sentence, true)) wrong.add(sentence);
		for (String sentence : List.of("what is the meaning of life", "do you ever dream of electric sheep", "tell me a story about captain rogers")) if (!talks(sentence, false)) wrong.add(sentence);
		assertEquals(List.of(), wrong);
	}

	@Test
	void theMicrophoneIsBelievedWhenItKnewEveryWord() {
		var request = Understanding.read("décolle", true, List.of(), true).request();
		assertFalse(Understanding.isTalk("des colles de menuisier anciennes", "décolle", request, true));
		assertTrue(Understanding.isTalk("je rêve de voler comme les oiseaux migrateurs", "[unk] [unk] de voler [unk]", request, true));
	}
}
