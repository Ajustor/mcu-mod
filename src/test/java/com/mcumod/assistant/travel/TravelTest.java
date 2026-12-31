package com.mcumod.assistant.travel;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.mcumod.assistant.Order;
import com.mcumod.assistant.travel.Travel.Kind;
import com.mcumod.assistant.travel.Travel.Wish;
import java.util.List;
import org.junit.jupiter.api.Test;

class TravelTest {

	private static final String HERE = "minecraft:overworld";
	private static final List<Spot> SPOTS = List.of(spot("Bed", 500), spot("Maison", 100), spot("Tour de guet", 300), spot("Village", 900), spot("Village", 200), spot("Avengers", 50), new Spot("Forteresse", "minecraft:the_nether", 1, 60, 1, true));

	private static Spot spot(String name, int x) {
		return new Spot(name, HERE, x, 70, 0, true);
	}

	private static void goes(String sentence, boolean french, String place, int x) {
		Wish wish = Travel.read(sentence, french);
		assertNotNull(wish, sentence);
		assertEquals(Kind.GO, wish.kind(), sentence);
		Spot spot = Travel.choose(wish.name(), SPOTS, HERE, 0, 0);
		assertNotNull(spot, sentence + " -> " + wish.name());
		assertEquals(place + x, spot.name() + spot.x(), sentence);
	}

	private static void at(String sentence, boolean french, int... at) {
		Wish wish = Travel.read(sentence, french);
		assertNotNull(wish, sentence);
		assertArrayEquals(at, wish.at(), sentence);
	}

	@Test
	void byName() {
		goes("emmène-moi à la maison", true, "Maison", 100);
		goes("ramène moi chez moi", true, "Maison", 100);
		goes("pilote automatique vers la tour de guet", true, "Tour de guet", 300);
		goes("mets le cap sur Avengers s'il te plaît", true, "Avengers", 50);
		goes("tu peux m'emmener au lit ?", true, "Bed", 500);
		goes("va au village", true, "Village", 200);
		goes("on rentre à la maison", true, "Maison", 100);
		goes("direction la forteresse", true, "Forteresse", 1);
		goes("take me to the village", false, "Village", 200);
		goes("autopilot to my bed", false, "Bed", 500);
		goes("set a course for Avengers", false, "Avengers", 50);
		goes("fly to the avenger", false, "Avengers", 50);
	}

	@Test
	void byCoordinates() {
		at("emmène-moi à 1200 -300", true, 1200, -300);
		at("cap sur x=-15, y=70, z = 2048", true, -15, 70, 2048);
		at("va aux coordonnées 10.5 64.0 -20.7", true, 10, 64, -20);
		at("emmène moi à mille deux cents moins trois cents", true, 1200, -300);
		at("cap sur moins quatre vingt dix sept deux mille cinq cent douze", true, -97, 2512);
		at("pilote automatique vers soixante et onze moins vingt et un", true, 71, -21);
		at("emmène moi à x trois cent vingt z moins quarante deux", true, 320, -42);
		at("take me to one thousand two hundred minus three hundred and five", false, 1200, -305);
		at("fly to minus forty two ninety", false, -42, 90);
	}

	@Test
	void stopsAndTells() {
		for (String s : List.of("arrête le pilote automatique", "annule le trajet", "coupe le pilote automatique")) assertEquals(Kind.STOP, Travel.read(s, true).kind(), s);
		for (String s : List.of("cancel the autopilot", "abort trip")) assertEquals(Kind.STOP, Travel.read(s, false).kind(), s);
		for (String s : List.of("quelles sont les destinations", "où peux tu m'emmener", "liste les points d'intérêt")) assertEquals(Kind.WHERE, Travel.read(s, true).kind(), s);
		assertEquals(Kind.WHERE, Travel.read("where can you take me", false).kind());
	}

	/** Whatever another order is asked by stays with it. */
	@Test
	void leavesTheOrdersAlone() {
		for (Order order : Order.values()) for (boolean french : new boolean[]{true, false}) assertNull(Travel.read(order.example(french), french), order.example(french));
		for (String s : List.of("amène moi la mark sept", "ramène la mark 5 à sa station", "va là bas", "vole", "envoie la mark sept à la base", "comment vas tu", "raconte moi une blague", "coupe le vol")) {
			Wish wish = Travel.read(s, true);
			if (wish != null) assertFalse(wish.sure(), s);
			if (wish != null) assertNull(Travel.choose(wish.name(), SPOTS, HERE, 0, 0), s);
		}
	}

	@Test
	void nobodyKnowsThatPlace() {
		assertNull(Travel.choose(Travel.read("emmène moi à Tombouctou", true).name(), SPOTS, HERE, 0, 0));
	}

	@Test
	void whatAMicrophoneWrites() {
		assertArrayEquals(new int[] {300, -200}, Travel.read("cap sur trois cent moins descends", true).at());
		assertArrayEquals(new int[] {300, -200}, Travel.read("cap sur trois cents moins de cent", true).at());
		assertEquals("vieux moulin", Travel.read("emmenez-moi au vieux moulin", true).name());
		assertNull(Travel.read("descends", true));
	}
}
