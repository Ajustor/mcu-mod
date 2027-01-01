package com.mcumod.phases.phase3.crew;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.phase3.crew.CrewRules.Book;
import com.mcumod.phases.phase3.crew.CrewRules.Member;
import com.mcumod.phases.phase3.crew.CrewRules.Order;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

class CrewRulesTest {

	@Test
	void nobodyComesBeforeTheirMission() {
		for (Member one : Member.values()) {
			assertFalse(Book.NEW.has(one));
			assertSame(Book.NEW, Book.NEW.join(one));
			assertSame(Book.NEW, Book.NEW.order(one, Order.WITH, "", 0));
			assertEquals(Order.PORT, Book.NEW.order(one));
			assertTrue(Book.NEW.ask(one).join(one).has(one));
		}
	}

	@Test
	void thePilotWantsToHaveSeenThreeWorlds() {
		assertSame(Book.NEW, Book.NEW.visit(0)); // before one was asked it does not count
		Book book = Book.NEW.ask(Member.PILOT).visit(0).visit(2).visit(2);
		assertEquals(2, book.seen());
		assertFalse(book.isReady(Member.PILOT));
		assertTrue(book.visit(1).isReady(Member.PILOT));
	}

	@Test
	void theBruiserWantsTwoBounties() {
		assertSame(Book.NEW, Book.NEW.hunt());
		Book book = Book.NEW.ask(Member.BRUISER).hunt();
		assertFalse(book.isReady(Member.BRUISER));
		assertTrue(book.hunt().isReady(Member.BRUISER));
	}

	@Test
	void whoJoinsComesAlongAndObeys() {
		Book book = Book.NEW.ask(Member.HEALER).join(Member.HEALER);
		assertEquals(Order.WITH, book.order(Member.HEALER));
		book = book.order(Member.HEALER, Order.GUARD, "mcu:titan", 42);
		assertEquals(Order.GUARD, book.order(Member.HEALER));
		assertEquals("mcu:titan", book.post(Member.HEALER).world());
		assertEquals(42, book.post(Member.HEALER).pos());
		book = book.order(Member.HEALER, Order.PORT, "", 0);
		assertEquals(Order.PORT, book.order(Member.HEALER));
		assertTrue(book.has(Member.HEALER));
	}

	@Test
	void oneDoesNotChangeTheOthers() {
		Book book = Book.NEW.ask(Member.PILOT).join(Member.PILOT).ask(Member.MECHANIC).join(Member.MECHANIC).order(Member.PILOT, Order.PORT, "", 0);
		assertEquals(Order.WITH, book.order(Member.MECHANIC));
		assertEquals(Order.PORT, book.order(Member.PILOT));
	}

	@Test
	void itIsReadBackAsItWasWritten() {
		Book book = Book.NEW.ask(Member.PILOT).visit(1).ask(Member.BRUISER).hunt().ask(Member.HEALER).join(Member.HEALER).order(Member.HEALER, Order.GUARD, "mcu:morag", -7);
		assertEquals(book, Book.CODEC.parse(JsonOps.INSTANCE, Book.CODEC.encodeStart(JsonOps.INSTANCE, book).getOrThrow()).getOrThrow());
	}
}
