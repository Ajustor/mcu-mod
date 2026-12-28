package com.mcumod.phases.stark.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.station.PartsPlan.Order;
import com.mcumod.phases.stark.station.PartsPlan.Source;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Which station sends which part, and what that costs. */
class PartsPlanTest {

	private static final Set<SuitPart> ARMS = EnumSet.of(SuitPart.RIGHT_ARM, SuitPart.LEFT_ARM), REST = EnumSet.complementOf(EnumSet.of(SuitPart.RIGHT_ARM, SuitPart.LEFT_ARM));

	@Test
	void onePartAloneCostsItsShare() {
		PartsPlan<String> plan = PartsPlan.of(Set.of(SuitPart.HELMET), List.of(new Source<>("home", SuitPart.ALL, 600)), StarkPower.SUIT_CAPACITY);
		assertEquals(List.of(new Order<>("home", Set.of(SuitPart.HELMET), StarkPower.call(600, 1))), plan.orders());
		assertEquals(0, plan.lacking());
		assertEquals(875, StarkPower.call(600, 1));
		assertEquals(StarkPower.call(600), StarkPower.call(600, 8));
	}

	@Test
	void eachComesFromTheNearestThatHasIt() {
		PartsPlan<String> plan = PartsPlan.of(SuitPart.ALL, List.of(new Source<>("far", SuitPart.ALL, 900), new Source<>("near", ARMS, 20)), StarkPower.SUIT_CAPACITY);
		assertEquals(List.of("near", "far"), plan.orders().stream().map(Order::place).toList());
		assertEquals(ARMS, plan.orders().getFirst().parts());
		assertEquals(REST, plan.orders().getLast().parts());
		assertEquals(StarkPower.call(20, 2) + StarkPower.call(900, 6), plan.orders().stream().mapToLong(Order::cost).sum());
	}

	@Test
	void whatIsNotAskedForStays() {
		PartsPlan<String> plan = PartsPlan.of(ARMS, List.of(new Source<>("home", REST, 5), new Source<>("other", SuitPart.ALL, 50)), StarkPower.SUIT_CAPACITY);
		assertEquals(List.of(ARMS), plan.orders().stream().map(Order::parts).toList());
		assertTrue(PartsPlan.of(Set.of(), List.of(new Source<>("home", SuitPart.ALL, 5)), 100).orders().isEmpty());
		assertTrue(PartsPlan.of(ARMS, List.<Source<String>>of(), 100).orders().isEmpty());
	}

	@Test
	void itPaysForWhatItCanTheNearestFirst() {
		List<Source<String>> sources = List.of(new Source<>("near", ARMS, 20), new Source<>("far", REST, 2000));
		PartsPlan<String> plan = PartsPlan.of(SuitPart.ALL, sources, StarkPower.call(20, 2) + 10);
		assertEquals(List.of("near"), plan.orders().stream().map(Order::place).toList());
		assertEquals(StarkPower.call(2000, 6), plan.lacking());
		plan = PartsPlan.of(SuitPart.ALL, sources, 0);
		assertTrue(plan.orders().isEmpty());
		assertEquals(StarkPower.call(20, 2), plan.lacking());
	}
}
