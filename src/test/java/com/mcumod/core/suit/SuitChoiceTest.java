package com.mcumod.core.suit;

import com.mcumod.core.suit.SuitChoice.Candidate;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SuitChoiceTest {

	@Test
	void theMostChargedOfTheNearest() {
		assertEquals(Optional.empty(), SuitChoice.best(List.of()));
		assertEquals(Optional.of("b"), SuitChoice.best(List.of(new Candidate<>("a", 5, 100), new Candidate<>("b", 30, 900), new Candidate<>("far", 400, 5000))));
		assertEquals(Optional.of("a"), SuitChoice.best(List.of(new Candidate<>("b", 30, 100), new Candidate<>("a", 5, 100))));
		assertEquals(Optional.of("far"), SuitChoice.best(List.of(new Candidate<>("far", 400, 1))));
		assertEquals(Optional.of("edge"), SuitChoice.best(List.of(new Candidate<>("a", 10, 1), new Candidate<>("edge", 10 + SuitChoice.NEAR, 2), new Candidate<>("beyond", 10.1 + SuitChoice.NEAR, 3))));
	}

	@Test
	void aNewOrderMakesRoom() {
		assertEquals(0, SuitChoice.tooMany(0, 1));
		assertEquals(1, SuitChoice.tooMany(1, 1));
		assertEquals(2, SuitChoice.tooMany(2, 1));
		assertEquals(0, SuitChoice.tooMany(1, 2));
		assertEquals(1, SuitChoice.tooMany(4, 4));
	}
}
