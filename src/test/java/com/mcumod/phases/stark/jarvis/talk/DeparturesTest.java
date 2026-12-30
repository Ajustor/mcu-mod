package com.mcumod.phases.stark.jarvis.talk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.mcumod.phases.stark.jarvis.Answer;
import com.mcumod.phases.stark.jarvis.talk.Departures.Chosen;
import com.mcumod.phases.stark.jarvis.talk.Routine.Kind;
import com.mcumod.phases.stark.jarvis.talk.Routine.Step;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class DeparturesTest {

	private static final BlockPos RAMP = new BlockPos(1, 2, 3), OTHER = new BlockPos(9, 2, 3);
	private int saved;
	private final Routines routines = new Routines(() -> {
	});
	private final Departures departures = new Departures(routines, () -> saved++);

	private void save(String which, String name) {
		assertEquals(Answer.DONE, routines.save(which, new Routine(name, List.of(Step.relay(Kind.ON, BlockPos.ZERO))), taken -> false));
	}

	@Test
	void withoutARoutineThereIsNothingToChoose() {
		assertEquals(new Chosen("", "", false), departures.chosen(RAMP));
		assertEquals(Answer.ALREADY, departures.step(RAMP, true, true));
		assertNull(departures.of(RAMP, true));
		assertEquals(0, saved);
	}

	@Test
	void oneAfterTheOtherBothWaysThenNone() {
		save("", "Toit ouvert");
		save("", "Toit fermé");
		for (String next : List.of("Toit ouvert", "Toit fermé", "", "Toit ouvert")) {
			assertEquals(Answer.DONE, departures.step(RAMP, true, true));
			assertEquals(new Chosen(next, "", true), departures.chosen(RAMP));
		}
		for (String before : List.of("Toit fermé", "Toit ouvert", "")) {
			departures.step(RAMP, false, false);
			assertEquals(new Chosen("Toit ouvert", before, true), departures.chosen(RAMP));
		}
		assertEquals(new Chosen("", "", true), departures.chosen(OTHER));
		assertEquals("Toit ouvert", departures.of(RAMP, true).name());
		assertEquals(7, saved);
	}

	@Test
	void itFollowsItsRoutine() {
		save("", "Toit");
		save("", "Nuit");
		departures.step(RAMP, true, true);
		departures.step(RAMP, false, true);
		departures.step(OTHER, true, false);
		save("toit", "Grand toit");
		assertEquals(new Chosen("Grand toit", "Grand toit", true), departures.chosen(RAMP));
		save("Grand toit", "GRAND TOIT"); // only written in another way
		assertEquals(new Chosen("GRAND TOIT", "GRAND TOIT", true), departures.chosen(RAMP));
		assertEquals(new Chosen("Nuit", "", true), departures.chosen(OTHER));
		routines.remove("grand toit");
		assertEquals(new Chosen("", "", true), departures.chosen(RAMP));
		// Another one by that name is another one.
		save("", "Grand toit");
		assertNull(departures.of(RAMP, true));
		assertEquals("Nuit", departures.of(OTHER, true).name());
	}

	@Test
	void aStationThatIsGoneIsForgotten() {
		save("", "Toit");
		departures.step(RAMP, true, true);
		departures.step(OTHER, true, true);
		departures.keep(OTHER::equals);
		assertNull(departures.of(RAMP, true));
		assertEquals("Toit", departures.of(OTHER, true).name());
	}
}
