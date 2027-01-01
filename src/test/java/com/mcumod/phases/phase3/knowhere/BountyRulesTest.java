package com.mcumod.phases.phase3.knowhere;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.phase3.knowhere.BountyRules.Book;
import com.mcumod.phases.phase3.knowhere.BountyRules.Notice;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BountyRulesTest {

	@Test
	void threeADayOnThreePlanetsFromTheEasyToTheHard() {
		for (long day = 0; day < 200; day++) {
			List<Notice> today = BountyRules.notices(42, day);
			assertEquals(3, today.size());
			Set<Object> planets = new HashSet<>(), names = new HashSet<>();
			for (int i = 0; i < 3; i++) {
				Notice one = today.get(i);
				assertEquals(i, one.tier());
				assertTrue(BountyRules.PLANETS.contains(one.planet()));
				assertTrue(one.name() >= 0 && one.name() < BountyRules.NAMES && one.crime() >= 0 && one.crime() < BountyRules.CRIMES);
				planets.add(one.planet());
				names.add(one.name());
			}
			assertEquals(3, planets.size());
			assertEquals(3, names.size());
		}
	}

	@Test
	void theSameForEverybodyAndOthersTheNextDay() {
		assertEquals(BountyRules.notices(42, 7), BountyRules.notices(42, 7));
		assertNotEquals(BountyRules.notices(42, 7), BountyRules.notices(42, 8));
		assertNotEquals(BountyRules.notices(42, 7), BountyRules.notices(43, 7));
	}

	@Test
	void theHarderTheBetterPaid() {
		for (int tier = 1; tier < 3; tier++) {
			assertTrue(BountyRules.reward(tier) > BountyRules.reward(tier - 1));
			assertTrue(BountyRules.health(tier) > BountyRules.health(tier - 1));
			assertTrue(BountyRules.henchmen(tier) > BountyRules.henchmen(tier - 1));
		}
	}

	@Test
	void oneAtATime() {
		Book book = Book.NEW.take(5, 1);
		assertTrue(book.hunts(5, 1));
		assertSame(book, book.take(5, 2));
		assertFalse(Book.NEW.take(5, 3).busy());
		assertFalse(Book.NEW.take(5, -1).busy());
	}

	@Test
	void paidOnceAndOnlyForWhoFell() {
		Book book = Book.NEW.take(5, 1);
		assertSame(book, book.claim());
		assertSame(Book.NEW, Book.NEW.slay());
		Book paid = book.slay().claim();
		assertFalse(paid.busy());
		assertTrue(paid.isDone(5, 1));
		assertSame(paid, paid.take(5, 1));
		assertTrue(paid.take(5, 2).busy());
	}

	@Test
	void givenUpCanBeTakenAgain() {
		Book book = Book.NEW.take(5, 1).abandon();
		assertFalse(book.busy());
		assertFalse(book.isDone(5, 1));
		assertTrue(book.take(5, 1).busy());
	}

	/** One has all the time one wants for what one took; the board is new every day. */
	@Test
	void yesterdaysOutlawIsStillPaidFor() {
		Book book = Book.NEW.take(5, 0).slay().claim().take(5, 1).slay();
		assertFalse(book.isDone(6, 0));
		Book paid = book.claim();
		assertFalse(paid.busy());
		assertFalse(paid.isDone(6, 1));
		assertTrue(paid.take(6, 1).busy());
	}

	@Test
	void whatWasDoneTodayStaysDoneWhenOnePaidForYesterday() {
		Book book = Book.NEW.take(5, 0).slay().claim().take(6, 1).slay().claim();
		assertTrue(book.isDone(6, 1));
		assertFalse(book.isDone(6, 0));
		assertFalse(book.isDone(5, 0)); // that day is over
	}
}
