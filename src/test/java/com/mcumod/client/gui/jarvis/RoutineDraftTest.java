package com.mcumod.client.gui.jarvis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.stark.jarvis.talk.Routine;
import com.mcumod.phases.stark.jarvis.talk.Routine.Kind;
import com.mcumod.phases.stark.jarvis.talk.Routine.Step;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class RoutineDraftTest {

	private static final BlockPos DOOR = new BlockPos(1, 64, 1), LAMP = new BlockPos(2, 64, 1);
	private static final Routine NIGHT = new Routine("Mode nuit", List.of(Step.relay(Kind.OFF, DOOR), Step.level(LAMP, 4), Step.suit(Kind.SUIT_HOME, "mark43")));

	private static List<Kind> kinds(RoutineDraft draft) {
		return draft.actions().stream().map(action -> action.kind).toList();
	}

	@Test
	void openedItHasNothingToSave() {
		RoutineDraft draft = new RoutineDraft(NIGHT);
		assertEquals(NIGHT, draft.routine("Mode nuit"));
		assertFalse(draft.changed("Mode nuit"));
		assertFalse(draft.changed(" Mode nuit "));
		assertTrue(draft.canSave("Mode jour"));
		assertTrue(draft.changed(""));
		assertFalse(draft.canSave(""));
		assertFalse(draft.canSave("!!"));
	}

	@Test
	void aNewOneNeedsAName() {
		RoutineDraft draft = new RoutineDraft(null);
		assertTrue(draft.isNew());
		assertFalse(draft.changed(""));
		draft.add(DOOR);
		assertTrue(draft.changed(""));
		assertFalse(draft.canSave(" "));
		assertTrue(draft.canSave("Nuit"));
		assertEquals("", draft.which());
	}

	@Test
	void aKindThatGoesRoundForgetsNothing() {
		RoutineDraft draft = new RoutineDraft(NIGHT);
		for (int i = 0; i < Kind.values().length; i++) draft.cycle(1, DOOR);
		assertFalse(draft.changed("Mode nuit"));
		draft.cycle(2, DOOR);
		draft.cycle(2, DOOR);
		assertEquals(Kind.ON, draft.actions().get(2).kind);
		assertEquals(DOOR, draft.actions().get(2).relay);
	}

	@Test
	void withoutARelayItIsAboutSuits() {
		RoutineDraft draft = new RoutineDraft(null);
		draft.add(null);
		assertEquals(List.of(Kind.SUIT_CALL), kinds(draft));
		draft.cycle(0, null);
		draft.cycle(0, null);
		draft.cycle(0, null);
		assertEquals(List.of(Kind.SUIT_CALL), kinds(draft));
	}

	@Test
	void actionsMoveAndGo() {
		RoutineDraft draft = new RoutineDraft(NIGHT);
		assertEquals(0, draft.move(0, -1));
		assertEquals(2, draft.move(2, 1));
		assertFalse(draft.changed("Mode nuit"));
		assertEquals(1, draft.move(0, 1));
		assertEquals(List.of(Kind.LEVEL, Kind.OFF, Kind.SUIT_HOME), kinds(draft));
		draft.remove(0);
		assertEquals(List.of(Kind.OFF, Kind.SUIT_HOME), kinds(draft));
	}

	@Test
	void noMoreThanItMayHave() {
		RoutineDraft draft = new RoutineDraft(null);
		for (int i = 0; i < 20; i++) draft.add(DOOR);
		assertTrue(draft.isFull());
		assertEquals(Routine.STEPS, draft.actions().size());
	}

	@Test
	void whatIsSavedIsNoChangeAnyMore() {
		RoutineDraft draft = new RoutineDraft(null);
		draft.add(DOOR);
		draft.kept(draft.routine("Nuit"));
		assertFalse(draft.changed("Nuit"));
		assertEquals("Nuit", draft.which());
		draft.add(LAMP);
		assertTrue(draft.canSave("Nuit"));
	}

	@Test
	void theServerNeverTakesAwayWhatIsBeingWritten() {
		Routine other = new Routine("Mode nuit", List.of(Step.relay(Kind.ON, LAMP)));
		RoutineDraft idle = new RoutineDraft(NIGHT);
		assertTrue(idle.told(List.of(other), "Mode nuit"));
		assertEquals(other, idle.routine("Mode nuit"));
		RoutineDraft busy = new RoutineDraft(NIGHT);
		busy.remove(0);
		assertFalse(busy.told(new ArrayList<>(List.of(other)), "Mode nuit"));
		assertEquals(2, busy.actions().size());
		assertFalse(busy.told(List.of(), "Mode nuit"));
		assertTrue(busy.isNew() && busy.canSave("Mode nuit"));
	}
}
