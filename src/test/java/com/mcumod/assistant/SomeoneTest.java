package com.mcumod.assistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Players named out loud, or by the nickname they were given. */
class SomeoneTest {

	private static List<Someone> players(String... names) {
		return Arrays.stream(names).map(name -> name.contains("=") ? new Someone(name.split("=")[0], name.split("=")[1]) : new Someone(name, "")).toList();
	}

	private static List<String> spoken(String name, boolean french) {
		return new Someone(name, "").spoken(french, word -> false);
	}

	/** What came out of the microphone: "order suit who", or the names between which it hesitates. */
	private static String said(String sentence, boolean french, boolean heard, List<Someone> players) {
		Understanding.Meant meant = Understanding.read(sentence, french, players, heard);
		if (meant == null) return null;
		if (!meant.which().isEmpty()) return meant.request().order() + " ? " + String.join(",", meant.which().stream().map(Someone::name).sorted().toList());
		return (meant.request().order() + " " + meant.request().suit() + " " + meant.request().who()).replace("  ", " ").strip();
	}

	private static String heard(String sentence, List<Someone> players) {
		return said(sentence, true, true, players);
	}

	private static String typed(String sentence, List<Someone> players) {
		return said(sentence, true, false, players);
	}

	@Test
	void cutsANameIntoWords() {
		assertEquals(List.of("dark", "wolf"), spoken("Dark_Wolf", true));
		assertEquals(List.of("dark", "wolf"), spoken("DarkWolf", true));
		assertEquals(List.of("dark", "wolf"), spoken("DARKWolf", true));
		assertEquals(List.of("tony", "quarante", "deux"), spoken("Tony42", true));
		assertEquals(List.of("tony", "forty", "two"), spoken("Tony42", false));
		assertEquals(List.of("steve"), spoken("Steve", true));
		assertEquals(List.of("mc", "gregor", "sept"), spoken("McGregor_7", true));
		assertEquals(List.of(), spoken("___", true));
		assertEquals(List.of("le", "patron"), new Someone("xX_z0rg_Xx", "Le patron").spoken(true, word -> false));
	}

	@Test
	void hearsANameCutIntoWords() {
		List<Someone> players = players("Steve", "Dark_Wolf", "NightOwl", "Tony42");
		assertEquals("PROTECT Steve", heard("protège steve", players));
		assertEquals("PROTECT Dark_Wolf", heard("protège dark wolf", players));
		assertEquals("ATTACK NightOwl", heard("attaque night owl", players));
		assertEquals("ATTACK Tony42", heard("attaque tony quarante deux", players));
		assertEquals("ATTACK mark43 Tony42", heard("envoie la mark quarante trois attaquer tony quarante deux", players));
		assertEquals("WEAR mark46 Steve", heard("mets steve dans la mark quarante six", players));
		assertEquals("WEAR mark46 Tony42", heard("mets tony quarante deux dans la mark quarante six", players));
		assertEquals("PROTECT Tony42", said("protect tony forty two", false, true, players));
	}

	@Test
	void typesThemAsBefore() {
		List<Someone> players = players("Steve", "Alex_42", "DarkWolf");
		assertEquals("ATTACK Alex_42", typed("attaque alex_42", players));
		assertEquals("ATTACK DarkWolf", typed("attaque DarkWolf", players));
		assertEquals("ATTACK DarkWolf", typed("attaque dark wolf", players));
		assertEquals("PROTECT stive", typed("protège stive", players));
		assertEquals("ATTACK", typed("attaque ma cible", players));
		assertEquals("ATTACK bob", typed("attaque bob", players));
		assertEquals("REMOTE", typed("attaque", players));
	}

	@Test
	void prefersTheLongestName() {
		List<Someone> players = players("Tony", "Tony42", "Wolf", "Dark_Wolf");
		assertEquals("ATTACK Tony42", heard("attaque tony quarante deux", players));
		assertEquals("ATTACK Tony", heard("attaque tony", players));
		assertEquals("PROTECT Dark_Wolf", heard("protège dark wolf", players));
		assertEquals("PROTECT Wolf", heard("protège wolf", players));
		assertEquals("ATTACK mark42 Tony", heard("envoie la mark quarante deux attaquer tony", players));
	}

	@Test
	void takesNicknames() {
		List<Someone> players = players("xX_z0rg_Xx=Gérard", "Steve=Le patron", "Alex");
		assertEquals("PROTECT xX_z0rg_Xx", heard("protège gérard", players));
		assertEquals("PROTECT Steve", heard("protège le patron", players));
		assertEquals("PROTECT Steve", typed("protège le patron", players));
		assertEquals("ATTACK xX_z0rg_Xx", typed("attaque gerard", players));
		// The real name is still good.
		assertEquals("PROTECT Steve", typed("protège steve", players));
		assertEquals("ATTACK xX_z0rg_Xx", typed("attaque xX_z0rg_Xx", players));
	}

	@Test
	void hearsANameNearlyRight() {
		List<Someone> players = players("Philippe", "Alex");
		assertEquals("PROTECT Philippe", heard("protège filip", players));
		assertEquals("PROTECT Philippe", heard("protège philippes", players));
		// It is not taken so when it is typed.
		assertEquals("PROTECT filip", typed("protège filip", players));
	}

	@Test
	void asksWhichOfTwo() {
		List<Someone> alike = players("Philippe", "Filip");
		assertEquals("PROTECT Filip", heard("protège filip", alike));
		assertEquals("ATTACK ? Filip,Philippe", heard("attaque filip", alike));
		assertEquals("WEAR ? Filip,Philippe", heard("mets philippe dans la mark sept", alike));
		assertEquals("ATTACK Filip", typed("attaque filip", alike));

		List<Someone> same = players("Dark_Wolf", "DarkWolf");
		assertEquals("PROTECT ? DarkWolf,Dark_Wolf", heard("protège dark wolf", same));
		assertEquals("PROTECT Dark_Wolf", typed("protège dark wolf", same), "as it is written");
		assertEquals("ATTACK DarkWolf", typed("attaque DarkWolf", same));
		assertEquals("ATTACK Dark_Wolf", typed("attaque Dark_Wolf", same));

		List<Someone> written = players("Steve", "Steve_", "DarkWolf_", "Dark_Wolf");
		assertEquals("ATTACK Steve", typed("attaque Steve", written));
		assertEquals("ATTACK Steve_", typed("attaque steve_ !", written));
		assertEquals("PROTECT DarkWolf_", typed("protège DarkWolf_ avec la mark sept", written).replace(" mark7", ""));
		assertEquals("ATTACK ? Steve,Steve_", heard("attaque steve", written));
		assertEquals("Steve_", Understanding.choose("Steve_", true, written.subList(0, 2), false).name());

		assertEquals("ATTACK ? Alex,Steve", heard("attaque steve et alex", players("Steve", "Alex", "Tony")));
	}

	@Test
	void neverTakesNoiseForWhoeverIsLookedAt() {
		List<Someone> players = players("Steve", "Alex");
		String lost = Understanding.SOMEBODY;
		assertEquals("PROTECT " + lost, heard("protège [unk]", players));
		assertEquals("ATTACK " + lost, heard("attaque [unk]", players));
		assertEquals("ATTACK " + lost, heard("[unk] attaque [unk] [unk]", players));
		assertEquals("WEAR mark7 " + lost, heard("mets [unk] dans la mark sept", players));
		assertEquals("ATTACK mark7 " + lost, heard("envoie la mark sept attaquer [unk]", players));
		assertEquals("PROTECT " + lost, heard("protège robert", players));
		assertEquals("PROTECT " + lost, said("protect [unk]", false, true, players));
		assertEquals("PROTECT " + lost, heard("protège [unk]", List.of()));
		assertEquals("PROTECT " + lost, heard("protège le [unk]", players), "it may be a nickname");
		assertEquals("ATTACK mark42 " + lost, heard("la mark quarante deux attaque [unk]", players));

		// Another word that it does expect, instead of the one that was said.
		assertEquals("PROTECT " + lost, heard("protège le batteries", players));
		assertEquals("PROTECT " + lost, heard("protège casque", players));
		assertEquals("ATTACK " + lost, heard("attaque porte", players));
		assertEquals("ATTACK mark42 " + lost, heard("attaque donner quarante deux", players));

		// Whoever is looked at, as before.
		assertEquals("REMOTE", heard("attaque", players));
		assertEquals("REMOTE", heard("[unk] attaque", players));
		assertEquals("ATTACK", heard("attaque ma cible [unk]", players));
		assertEquals("PROTECT", heard("[unk] protège", players));
		assertEquals("PROTECT", heard("protège cette [unk]", players));
		assertEquals("PROTECT", heard("protège le", players));
		assertEquals("PROTECT @me", heard("protège moi [unk]", players));
		assertEquals("ATTACK mark7", heard("attaque avec la mark sept", players));
	}

	/** All the ways to talk about whoever is looked at, out of the microphone. */
	@Test
	void stillHearsWhoeverIsLookedAt() {
		for (String sentence : List.of("attaque ma cible", "affronte ma cible", "envoie une armure attaquer ma cible", "élimine le", "neutralise la cible", "envoie une armure combattre cet ennemi", "envoie la mark quarante trois affronter ma cible",
				"la mark quarante trois attaque", "que la mark quarante trois attaque la cible", "envoie la mark quarante trois contre ma cible", "protège le", "protège le avec la mark sept", "s'il te plaît protège le maintenant",
				"envoie la mark sept le protéger", "protège cette cible", "mets le dans la mark quarante six", "enferme le dans une armure", "lumière protège le")) {
			Understanding.Meant meant = Understanding.read(sentence, true, players("Steve", "Alex"), true);
			assertTrue(meant != null && meant.request().order().isAboutSomebody() && meant.request().who().isEmpty(), sentence + ": " + meant);
		}
		for (String sentence : List.of("attack my target", "send a suit after my target", "destroy him", "kill my target", "send the mark forty three after my target", "mark forty three attack that target", "protect him", "send the mark seven to protect him",
				"put him in the mark forty six", "please protect him now", "protect her with the mark seven")) {
			Understanding.Meant meant = Understanding.read(sentence, false, players("Steve", "Alex"), true);
			assertTrue(meant != null && meant.request().order().isAboutSomebody() && meant.request().who().isEmpty(), sentence + ": " + meant);
		}
		for (Order order : Order.values()) for (boolean french : new boolean[] {true, false}) {
			Understanding.Request plain = Understanding.read(order.example(french), french);
			assertEquals(plain, Understanding.read(order.example(french), french, players("Steve", "Alex"), true).request(), order.example(french));
		}
	}

	@Test
	void leavesTheOrdersToThemselves() {
		List<Someone> players = players("Casque", "Mark", "Statut", "Lumiere", "Sept", "Hulk", "Moi", "Le", "Attaque");
		assertEquals("OPEN_HELMET", heard("ouvre le casque", players));
		assertEquals("CLOSE_HELMET", heard("ferme le casque", players));
		assertEquals("STATUS", heard("statut", players));
		assertEquals("ATTACK mark7", heard("envoie la mark sept attaquer", players));
		assertEquals("CALL_SUIT mark7", heard("mets moi la mark sept", players));
		assertEquals("PROTECT", heard("protège le", players));
		// Unless what is left is about somebody.
		assertEquals("ATTACK Casque", heard("attaque casque", players));
		assertEquals("PROTECT Mark", heard("protège mark", players));
		assertEquals("ATTACK mark7 Mark", heard("envoie la mark sept attaquer mark", players));
	}

	@Test
	void doesNotTakeASuitForSomebody() {
		assertEquals("WEAR mark44 Steve", heard("mets steve dans la hulkbuster", players("Steve", "Hulkbuster")));
		assertEquals("PROTECT Hulk", heard("protège hulk", players("Steve", "Hulk")));
	}

	@Test
	void takesTheAnswer() {
		List<Someone> two = players("Philippe", "Filip");
		assertEquals("Filip", Understanding.choose("filip", true, two, true).name());
		assertEquals("Philippe", Understanding.choose("c'est philippe", true, two, true).name());
		assertEquals("Philippe", Understanding.choose("le premier", true, two, true).name());
		assertEquals("Filip", Understanding.choose("le deuxième", true, two, true).name());
		assertEquals("Filip", Understanding.choose("the second one", false, two, true).name());
		assertEquals("Philippe", Understanding.choose("philippes", true, two, true).name(), "nearly");
		for (String other : List.of("statut", "les deux", "aucun", "pas filip", "robert", "le troisième", "attaque filip", "")) assertNull(Understanding.choose(other, true, two, true), other);
		List<Someone> cut = players("DarkWolf", "Night_Owl=Hibou");
		assertEquals("DarkWolf", Understanding.choose("dark wolf", true, cut, true).name());
		assertEquals("Night_Owl", Understanding.choose("hibou", true, cut, true).name());
		assertEquals("Night_Owl", Understanding.choose("night owl", true, cut, true).name());
		assertNull(Understanding.choose("dark woolf", true, cut, false), "typed");
		List<Someone> numbered = players("Tony", "Tony2");
		assertEquals("Tony", Understanding.choose("tony", true, numbered, true).name());
		assertEquals("Tony2", Understanding.choose("tony deux", true, numbered, true).name());
	}

	@Test
	void knowsWhatCannotBeSaid() {
		for (String name : List.of("Steve", "DarkWolf", "Tony42", "Casque", "Philippe")) for (boolean french : new boolean[] {true, false}) assertTrue(Understanding.canBeSaid(new Someone(name, ""), french), name + french);
		for (String name : List.of("Moi", "Lui", "___")) assertFalse(Understanding.canBeSaid(new Someone(name, ""), true), name);
		assertFalse(Understanding.canBeSaid(new Someone("Mark_7", ""), true));
	}
}
