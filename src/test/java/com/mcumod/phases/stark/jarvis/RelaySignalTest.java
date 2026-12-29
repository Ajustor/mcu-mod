package com.mcumod.phases.stark.jarvis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

class RelaySignalTest {

	private static final RelaySignal LEVER = RelaySignal.NEW, PULSE = LEVER.with(RelayMode.PULSE).lasting(10), LEVEL = LEVER.with(RelayMode.LEVEL);

	@Test
	void aLeverStaysAsItIsTold() {
		RelaySignal on = LEVER.after(RelayCommand.ON, 100);
		assertEquals(15, on.strength());
		assertSame(on, on.at(1_000_000));
		assertEquals(on, on.after(RelayCommand.ON, 200));
		assertEquals(0, on.after(RelayCommand.OFF, 200).strength());
		assertEquals(0, on.after(RelayCommand.TOGGLE, 200).strength());
		assertEquals(15, LEVER.after(RelayCommand.TOGGLE, 200).strength());
		assertEquals(15, LEVER.after(RelayCommand.level(4), 200).strength());
	}

	@Test
	void aPulseEndsByItself() {
		RelaySignal on = PULSE.after(RelayCommand.ON, 100);
		assertEquals(15, on.at(109).strength());
		assertEquals(0, on.at(110).strength());
		assertEquals(0, on.at(110).until());
	}

	@Test
	void aPulseStartsAgainWhenItIsTold() {
		RelaySignal again = PULSE.after(RelayCommand.ON, 100).after(RelayCommand.ON, 105);
		assertEquals(15, again.at(114).strength());
		assertEquals(0, again.at(115).strength());
		assertEquals(0, again.after(RelayCommand.OFF, 106).strength());
	}

	@Test
	void aPulseIsOverAfterALongTimeAway() {
		RelaySignal on = PULSE.after(RelayCommand.ON, 100);
		assertEquals(0, on.at(50_000).strength());
		// The clock of the world was set back.
		assertEquals(0, on.at(3).strength());
	}

	@Test
	void aPulseThatIsMadeShorterDoesNotStayForever() {
		RelaySignal on = PULSE.lasting(1200).after(RelayCommand.ON, 100).lasting(20);
		assertEquals(0, on.at(101).strength());
	}

	@Test
	void aLevelIsKeptAndComesBack() {
		RelaySignal seven = LEVEL.after(RelayCommand.level(7), 0);
		assertEquals(7, seven.strength());
		RelaySignal off = seven.after(RelayCommand.OFF, 0);
		assertEquals(0, off.strength());
		assertEquals(7, off.after(RelayCommand.ON, 0).strength());
		assertEquals(15, LEVEL.after(RelayCommand.level(99), 0).strength());
		assertEquals(0, LEVEL.after(RelayCommand.level(-3), 0).strength());
	}

	@Test
	void anotherModeTurnsItOff() {
		RelaySignal on = LEVER.after(RelayCommand.ON, 0);
		assertEquals(0, on.with(RelayMode.PULSE).strength());
		assertSame(on, on.with(RelayMode.LEVER));
	}

	@Test
	void whatIsAskedStaysWithinBounds() {
		assertEquals(1, LEVER.lasting(-5).length());
		assertEquals(RelaySignal.LONGEST, LEVER.lasting(999_999).length());
		assertEquals(RelayMode.LEVER, RelayMode.of(12));
		assertEquals(new RelaySignal(RelayMode.LEVEL, 20, 15, 1, 0), new RelaySignal(RelayMode.LEVEL, 20, 40, 0, 0));
	}
}
