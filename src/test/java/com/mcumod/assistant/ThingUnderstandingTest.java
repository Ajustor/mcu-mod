package com.mcumod.assistant;

import static org.junit.jupiter.api.Assertions.*;

import com.mcumod.assistant.ThingUnderstanding.Asked;
import com.mcumod.assistant.ThingUnderstanding.Names;
import java.util.List;
import org.junit.jupiter.api.Test;

class ThingUnderstandingTest {

	private static Names names(String... pairs) {
		Names names = new Names();
		for (int i = 0; i < pairs.length; i += 2) names.add(pairs[i], pairs[i + 1]);
		return names;
	}

	private static final Names FRENCH = names("piston", "Piston", "sticky_piston", "Piston collant", "iron_ingot", "Lingot de fer", "raw_iron", "Fer brut", "iron_block", "Bloc de fer", "iron_door", "Porte en fer", "torch", "Torche", "redstone_torch", "Torche de redstone",
			"oak_planks", "Planches de chêne", "birch_planks", "Planches de bouleau", "gold_ingot", "Lingot d'or", "diamond_pickaxe", "Pioche en diamant", "chest", "Coffre", "chest_minecart", "Wagonnet de stockage avec coffre", "glass", "Verre", "oxygen_bottle", "Bouteille d'oxygène", "redstone", "Poudre de redstone"),
			ENGLISH = names("piston", "Piston", "sticky_piston", "Sticky Piston", "iron_ingot", "Iron Ingot", "raw_iron", "Raw Iron", "iron_block", "Block of Iron", "torch", "Torch", "oak_planks", "Oak Planks", "birch_planks", "Birch Planks", "glass", "Glass");

	private static void makes(boolean french, String sentence, int count, String... ids) {
		Asked asked = ThingUnderstanding.read(sentence, french, french ? FRENCH : ENGLISH);
		assertNotNull(asked, sentence);
		assertTrue(asked.make(), sentence);
		assertEquals(count, asked.count(), sentence);
		assertEquals(List.of(ids), asked.ids().stream().sorted().toList(), sentence);
	}

	@Test
	void soManyAreToBeMade() {
		for (String sentence : List.of("fabrique seize pistons", "fabrique-moi 16 pistons", "tu peux me fabriquer seize pistons s'il te plaît ?", "crafte 16 pistons")) makes(true, sentence, 16, "piston");
		makes(true, "fabrique un piston", 1, "piston");
		makes(true, "fabrique des torches", 1, "torch");
		makes(true, "fabrique une pile de torches", 64, "torch");
		makes(true, "fabrique deux stacks de verre", 128, "glass");
		makes(true, "fabrique deux cent cinquante torches de redstone", 250, "redstone_torch");
		makes(true, "fabrique cent lingots d'or", 100, "gold_ingot");
		makes(true, "fabrique 1200 torches", 1200, "torch");
		makes(true, "construis une pioche en diamant", 1, "diamond_pickaxe");
		makes(true, "cuis dix lingots de fer", 10, "iron_ingot");
		makes(true, "fabrique deux coffres", 2, "chest");
		makes(true, "fabrique deux pistons avec ce qu'il y a dans le coffre", 2, "piston");
		makes(false, "make sixteen pistons", 16, "piston");
		makes(false, "could you craft me a sticky piston, please?", 1, "sticky_piston");
		makes(false, "craft two hundred and ten torches", 210, "torch");
		makes(false, "make a stack of glass", 64, "glass");
	}

	@Test
	void whatMayBeMeant() {
		makes(true, "fabrique dix planches", 10, "birch_planks", "oak_planks");
		makes(false, "make ten planks", 10, "birch_planks", "oak_planks");
		makes(true, "fabrique dix machins", 10);
		assertEquals("machins", ThingUnderstanding.read("fabrique dix machins", true, FRENCH).said());
	}

	@Test
	void whatIsLeft() {
		for (String sentence : List.of("combien de fer il me reste ?", "combien il reste de fer", "combien de fer dans le réseau ?", "combien de fer dans le coffre ?", "il nous reste du fer ?")) {
			Asked asked = ThingUnderstanding.read(sentence, true, FRENCH);
			assertFalse(asked.make(), sentence);
			assertEquals(List.of("iron_block", "iron_door", "iron_ingot", "raw_iron"), asked.ids().stream().sorted().toList(), sentence);
		}
		assertEquals(List.of("piston", "sticky_piston"), ThingUnderstanding.read("how many pistons do we have left?", false, ENGLISH).ids());
		assertTrue(ThingUnderstanding.read("how much iron is there?", false, ENGLISH).ids().contains("iron_ingot"));
	}

	/** What a suit answers is not to be looked for in a chest. */
	@Test
	void whatIsForSomebodyElse() {
		for (String sentence : List.of("combien d'énergie il me reste", "il me reste combien d'oxygène ?", "ne fabrique pas de piston", "ouvre la porte en fer", "où est la mark 43", "", "fabrique", "combien")) assertNull(ThingUnderstanding.read(sentence, true, FRENCH), sentence);
		for (String sentence : List.of("don't make a piston", "how much energy is left?", "make", "open the door")) assertNull(ThingUnderstanding.read(sentence, false, ENGLISH), sentence);
	}

	/** Word for word what the French model wrote of a voice that said so. */
	@Test
	void asTheMicrophoneWritesIt() {
		assertEquals("combien de fer il me reste", ThingUnderstanding.heard("combien deux fer il meule restent", true));
		assertEquals("où en est là production", ThingUnderstanding.heard("où harnais là production", true));
		makes(true, ThingUnderstanding.heard("fabriques dis lingot or", true), 10, "gold_ingot");
		makes(true, "fabriques seize piston", 16, "piston");
		makes(true, "fabriques trente deux torche et", 32, "torch");
		makes(true, "fabriques une pioche diamant", 1, "diamond_pickaxe");
		assertNull(ThingUnderstanding.read(ThingUnderstanding.heard("combien d'énergie il meule restent", true), true, FRENCH));
		for (String same : List.of("ouvre la porte du hangar", "fabrique deux meules", "jarvis appelle la mark quarante deux")) assertEquals(same, ThingUnderstanding.heard(same, true));
	}

	@Test
	void yesAndNo() {
		for (String sentence : List.of("oui", "oui vas-y", "d'accord", "ok lance", "c'est bon, vas-y")) assertEquals(true, ThingUnderstanding.agrees(sentence, true), sentence);
		for (String sentence : List.of("non", "non merci", "laisse", "annule")) assertEquals(false, ThingUnderstanding.agrees(sentence, true), sentence);
		for (String sentence : List.of("yes", "yes please", "go ahead", "do it")) assertEquals(true, ThingUnderstanding.agrees(sentence, false), sentence);
		for (String sentence : List.of("no", "no thanks", "cancel")) assertEquals(false, ThingUnderstanding.agrees(sentence, false), sentence);
		assertNull(ThingUnderstanding.agrees("état de la base", true));
		assertNull(ThingUnderstanding.agrees("fabrique un piston", true));
	}
}
