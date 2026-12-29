package com.mcumod.phases.stark.jarvis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.jarvis.Reserve.Event;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReserveTest {

	private final Reserve reserve = new Reserve();
	private long stored;
	private final List<Event> events = new ArrayList<>();

	/** So many ticks with so much current coming in. */
	private void run(int ticks, long current) {
		for (int i = 0; i < ticks; i++) {
			stored = Math.min(StarkPower.JARVIS_CAPACITY, stored + current);
			Reserve.Turn turn = reserve.tick(stored);
			stored -= turn.used();
			assertTrue(stored >= 0);
			if (turn.event() != Event.NONE) events.add(turn.event());
		}
	}

	@Test
	void itStartsByItselfOnceItHasSome() {
		assertEquals(ServerState.OFF, reserve.state());
		run(20, 0);
		assertEquals(ServerState.OFF, reserve.state());
		run(100, 40);
		assertEquals(ServerState.ON, reserve.state());
		assertEquals(List.of(Event.BACK), events);
	}

	@Test
	void aMinuteWithoutCurrentThenNothing() {
		run(1000, 40);
		assertEquals(Reserve.FULL, reserve.left());
		long buffer = stored / StarkPower.JARVIS_RATE;
		run((int) buffer + 1, 0);
		assertEquals(ServerState.RESERVE, reserve.state());
		run(Reserve.FULL - 2, 0);
		assertEquals(ServerState.RESERVE, reserve.state());
		run(1, 0);
		assertEquals(ServerState.OFF, reserve.state());
		run(2000, 0);
		assertEquals(List.of(Event.BACK, Event.STARTED, Event.OUT), events);
	}

	@Test
	void itComesBackWithTheCurrent() {
		run(1000, 40);
		run(3000, 0);
		events.clear();
		run(100, 40);
		assertEquals(List.of(Event.BACK), events);
		assertEquals(ServerState.ON, reserve.state());
	}

	@Test
	void aTrickleDoesNotWarnAllTheTime() {
		run(1000, 40);
		events.clear();
		run(20_000, 5);
		assertEquals(1, events.stream().filter(event -> event == Event.STARTED).count());
	}

	@Test
	void aShortCutThenAnotherAreToldAgainOnceItIsFull() {
		run(1000, 40);
		run(200, 0);
		run(1000, 40);
		run(200, 0);
		assertEquals(List.of(Event.BACK, Event.STARTED, Event.STARTED), events);
	}

	@Test
	void whatItNeedsAloneIsEnoughToStayOn() {
		run(1000, 40);
		events.clear();
		run(5000, StarkPower.JARVIS_RATE);
		assertEquals(ServerState.ON, reserve.state());
		assertEquals(List.of(), events);
	}
}
