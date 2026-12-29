package com.mcumod.client.gui.jarvis;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** What a player is changing while the server goes on telling what it has. */
class TypedTest {

	@Test
	void nothingTypedIsLost() {
		NameDraft draft = new NameDraft("Porte");
		assertEquals("Porte du", draft.told("Porte du", "Porte"));
		assertEquals("Porte du", draft.told("Porte du", "Autre"));
	}

	@Test
	void whatNobodyTouchesFollowsTheServer() {
		NameDraft draft = new NameDraft("Porte");
		assertEquals("Grille", draft.told("Porte", "Grille"));
		assertEquals("Herse", draft.told("Grille", "Herse"));
	}

	@Test
	void oneThatIsTakenIsShownAsTheServerHasIt() {
		NameDraft draft = new NameDraft("");
		draft.sent(" Porte ");
		assertEquals(" Porte ", draft.told(" Porte ", ""), "an answer to something else came first");
		assertEquals("Porte", draft.told(" Porte ", "Porte"));
		assertEquals("Porte ", draft.told("Porte ", "Porte"), "more is being typed");
	}

	@Test
	void oneThatIsRefusedStaysToBeMended() {
		NameDraft draft = new NameDraft("Porte");
		draft.sent("Grille");
		assertEquals("Grille", draft.told("Grille", "Porte"));
	}

	@Test
	void aNumberIsAskedNowAndThen() {
		Setting level = new Setting();
		assertEquals(3, level.shown(3));
		level.choose(5);
		assertEquals(5, level.shown(3));
		assertEquals(5, level.tick());
		level.choose(6);
		level.choose(9);
		assertEquals(9, level.shown(5));
		int asked = 0, last = 0;
		for (int i = 0; i < Setting.REST; i++) {
			int now = level.tick();
			if (now == Setting.NOTHING) continue;
			asked++;
			last = now;
		}
		assertEquals(1, asked);
		assertEquals(9, last);
		level.answered();
		assertEquals(4, level.shown(4));
	}

	@Test
	void anAnswerDoesNotUndoWhatWasNotAskedYet() {
		Setting level = new Setting();
		level.choose(5);
		level.tick();
		level.choose(6);
		level.answered();
		assertEquals(6, level.shown(5));
		assertEquals(6, level.ask());
		assertEquals(Setting.NOTHING, level.ask());
	}

	@Test
	void withoutAnAnswerTheTruthComesBack() {
		Setting level = new Setting();
		level.choose(5);
		for (int i = 0; i <= Setting.PATIENCE; i++) level.tick();
		assertEquals(3, level.shown(3));
	}

	@Test
	void onlyTheWordsThatChangeAreOffered() {
		assertEquals("gymnase", NameDraft.changed("Portail du gymkhana", "portail du gymnase"));
		assertEquals("gymnase", NameDraft.changed("gymkhana nord", "gymnase nord"));
		assertEquals("deux gymnase", NameDraft.changed("Porte 2 gymkhana", "porte deux gymnase"));
		assertEquals("tour", NameDraft.changed("tour tour", "tour tour tour"));
		assertEquals("porte", NameDraft.changed("Porte", "porte"));
	}
}
