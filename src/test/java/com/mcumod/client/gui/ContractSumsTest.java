package com.mcumod.client.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.client.gui.ContractSums.Choice;
import com.mcumod.client.gui.ContractSums.Kind;
import com.mcumod.phases.contract.ContractView;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class ContractSumsTest {

	private static final ContractView.Offer LOCKED = new ContractView.Offer("a:hard", 1, false), OPEN = new ContractView.Offer("a:simple", 0, true);
	private static final ContractView.Current CURRENT = new ContractView.Current("a:now", false, BlockPos.ZERO, "task", 0, 0, List.of("Alex"), 100, false);
	private static final ContractView.Invitation INVITATION = new ContractView.Invitation("a:asked", "Alex", true, 100, false);

	private static Choice chosen(ContractView view, Choice wanted) {
		return ContractSums.chosen(ContractSums.choices(view), wanted);
	}

	private static ContractView view(List<ContractView.Offer> offers, ContractView.Current current, ContractView.Invitation invitation) {
		return new ContractView(offers, 0, Optional.ofNullable(current), Optional.ofNullable(invitation));
	}

	@Test
	void whatMattersMostIsShownFirst() {
		List<ContractView.Offer> offers = List.of(LOCKED, OPEN);
		assertEquals(Kind.INVITATION, chosen(view(offers, CURRENT, INVITATION), null).kind());
		assertEquals(Kind.CURRENT, chosen(view(offers, CURRENT, null), null).kind());
		assertEquals("a:simple", chosen(view(offers, null, null), null).contract());
		assertEquals("a:hard", chosen(view(List.of(LOCKED), null, null), null).contract());
		assertNull(chosen(ContractView.NONE, null));
	}

	@Test
	void aChoiceLastsAsLongAsItsRow() {
		Choice hard = new Choice(Kind.OFFER, "a:hard", false);
		assertEquals(hard, chosen(view(List.of(OPEN, LOCKED), CURRENT, null), hard));
		assertEquals("a:hard", chosen(view(List.of(OPEN, new ContractView.Offer("a:hard", 1, true)), null, null), hard).contract(), "once trusted it is still the same");
		assertEquals("a:simple", chosen(view(List.of(OPEN), null, null), hard).contract());
		// Accepted, it is another row.
		assertEquals(Kind.CURRENT, chosen(view(List.of(LOCKED), CURRENT, null), new Choice(Kind.OFFER, "a:now", true)).kind());
		assertNull(chosen(ContractView.NONE, hard));
	}

	@Test
	void theJournalOpensOnWhatCannotWait() {
		assertFalse(ContractSums.isPressing(ContractView.NONE));
		assertFalse(ContractSums.isPressing(view(List.of(OPEN), null, null)));
		assertTrue(ContractSums.isPressing(view(List.of(), CURRENT, null)));
		assertTrue(ContractSums.isPressing(view(List.of(), null, INVITATION)));
	}

	@Test
	void timeLeft() {
		assertEquals(20, ContractSums.minutes(24000, 0));
		assertEquals(1, ContractSums.minutes(1200, 0));
		assertEquals(0, ContractSums.minutes(1199, 0));
		assertEquals(0, ContractSums.minutes(10, 500), "never below");
		assertEquals(30, ContractSums.seconds(600, 0));
		assertEquals(1, ContractSums.seconds(1, 0));
		assertEquals(0, ContractSums.seconds(0, 0));
		assertEquals(0, ContractSums.seconds(0, 90));
	}

	@Test
	void theBarFillsFromOneRankToTheNext() {
		assertEquals(0, ContractSums.progress(0));
		assertEquals(2 / 3f, ContractSums.progress(2), 1e-6);
		assertEquals(0, ContractSums.progress(3));
		assertEquals(0.8f, ContractSums.progress(7), 1e-6);
		assertEquals(1, ContractSums.progress(8));
		assertEquals(1, ContractSums.progress(500));
	}
}
