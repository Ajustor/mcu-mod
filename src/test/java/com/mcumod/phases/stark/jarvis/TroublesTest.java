package com.mcumod.phases.stark.jarvis;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class TroublesTest {

	private static final BlockPos A = new BlockPos(1, 0, 0), B = new BlockPos(2, 0, 0);
	private static final Identifier LOW = Identifier.parse("mcu:low"), EMPTY = Identifier.parse("mcu:empty");
	private final Troubles troubles = new Troubles();

	@Test
	void eachIsToldOnceForAsLongAsItLasts() {
		assertEquals(List.of(), troubles.look(A, List.of()));
		assertEquals(List.of(LOW), troubles.look(A, List.of(LOW)));
		for (int i = 0; i < 50; i++) assertEquals(List.of(), troubles.look(A, List.of(LOW)));
		assertEquals(List.of(EMPTY), troubles.look(A, List.of(LOW, EMPTY)));
	}

	@Test
	void whatWasAlreadyWrongIsNoNews() {
		assertEquals(List.of(), troubles.look(A, List.of(LOW)));
		assertEquals(List.of(), troubles.look(A, List.of(LOW)));
	}

	@Test
	void whatComesAndGoesIsTheSameTrouble() {
		troubles.look(A, List.of());
		troubles.look(A, List.of(LOW));
		for (int i = 0; i < 30; i++) assertEquals(List.of(), troubles.look(A, i % 3 == 0 ? List.of(LOW) : List.of()));
	}

	@Test
	void itIsToldAgainOnceItHasBeenOver() {
		troubles.look(A, List.of());
		troubles.look(A, List.of(LOW));
		for (int i = 0; i < Troubles.OVER; i++) troubles.look(A, List.of());
		assertEquals(List.of(LOW), troubles.look(A, List.of(LOW)));
	}

	@Test
	void eachDeviceHasItsOwn() {
		troubles.look(A, List.of());
		troubles.look(B, List.of());
		assertEquals(List.of(LOW), troubles.look(A, List.of(LOW)));
		assertEquals(List.of(LOW), troubles.look(B, List.of(LOW)));
		for (int i = 0; i < Troubles.OVER; i++) troubles.look(B, List.of()); // A was not looked at: nothing is known of it
		assertEquals(List.of(), troubles.look(A, List.of(LOW)));
	}

	@Test
	void itIsNotToldAgainAfterLeavingTheWorld() {
		troubles.look(A, List.of());
		troubles.look(A, List.of(LOW));
		Troubles after = new Troubles();
		after.load(troubles.save());
		assertEquals(List.of(), after.look(A, List.of(LOW)));
		assertEquals(List.of(EMPTY), after.look(A, List.of(LOW, EMPTY)));
	}

	@Test
	void whatIsNoLongerThereIsForgotten() {
		troubles.look(A, List.of());
		troubles.look(A, List.of(LOW));
		troubles.keep(B::equals);
		assertEquals(List.of(), troubles.save());
	}
}
