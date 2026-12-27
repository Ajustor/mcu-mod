package com.mcumod.phases.wakanda.dome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.energy.EnergyReserve;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.phases.wakanda.dome.BaseDomeRules.Friend;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class BaseDomeRulesTest {

	private static final UUID OWNER = new UUID(1, 1), FRIEND = new UUID(2, 2), STRANGER = new UUID(3, 3);
	private static final List<Friend> FRIENDS = List.of(new Friend(FRIEND, "Shuri"));

	@Test
	void theRadiusStaysWithinItsBounds() {
		assertEquals(BaseDomeRules.LEAST, BaseDomeRules.radius(-5));
		assertEquals(BaseDomeRules.LEAST, BaseDomeRules.radius(15));
		assertEquals(31, BaseDomeRules.radius(31));
		assertEquals(BaseDomeRules.MOST, BaseDomeRules.radius(Integer.MAX_VALUE));
	}

	@Test
	void twoDomesKeepRoomBetweenThem() {
		Vec3 here = new Vec3(0, 64, 0);
		assertTrue(BaseDomeRules.clash(here, 16, new Vec3(10, 64, 0), 16), "one in the other");
		assertTrue(BaseDomeRules.clash(here, 16, new Vec3(16 + 16 + BaseDomeRules.APART - 0.1, 64, 0), 16));
		assertFalse(BaseDomeRules.clash(here, 16, new Vec3(16 + 16 + BaseDomeRules.APART, 64, 0), 16));
		assertTrue(BaseDomeRules.clash(here, 48, new Vec3(0, 64, 120), 76), "that of the city as well");
		assertFalse(BaseDomeRules.clash(here, 16, new Vec3(0, 64 + 200, 0), 16), "one high above the other");
	}

	@Test
	void onlyThoseOnTheListUseIt() {
		assertTrue(BaseDomeRules.mayUse(OWNER, FRIENDS, OWNER, false));
		assertTrue(BaseDomeRules.mayUse(OWNER, FRIENDS, FRIEND, false));
		assertFalse(BaseDomeRules.mayUse(OWNER, FRIENDS, STRANGER, false));
		assertTrue(BaseDomeRules.mayUse(OWNER, FRIENDS, STRANGER, true), "an operator");
	}

	@Test
	void onlyTheOwnerSaysWhoIsOnIt() {
		assertTrue(BaseDomeRules.mayManage(OWNER, OWNER, false));
		assertFalse(BaseDomeRules.mayManage(OWNER, FRIEND, false));
		assertTrue(BaseDomeRules.mayManage(OWNER, STRANGER, true));
	}

	@Test
	void theListHoldsEachOnceAndNeverTheOwner() {
		assertSame(FRIENDS, BaseDomeRules.with(OWNER, FRIENDS, new Friend(FRIEND, "Shuri2")));
		assertSame(FRIENDS, BaseDomeRules.with(OWNER, FRIENDS, new Friend(OWNER, "T'Challa")));
		List<Friend> more = BaseDomeRules.with(OWNER, FRIENDS, new Friend(STRANGER, "Okoye"));
		assertEquals(2, more.size());
		for (int i = 0; i < 100; i++) more = BaseDomeRules.with(OWNER, more, new Friend(new UUID(9, i), "guard" + i));
		assertEquals(BaseDomeRules.FRIENDS, more.size());
	}

	@Test
	void aBetterReactorHoldsMoreAndComesBackAsFast() {
		EnergyReserve.Rules first = BaseDomeRules.reserve(ArcReactor.PALLADIUM), best = BaseDomeRules.reserve(ArcReactor.NANOTECH);
		assertTrue(best.capacity() > first.capacity() * 2 && best.recharge() > first.recharge() * 2);
		assertEquals(60 * 20, first.absence(), 20);
		assertEquals(first.absence(), best.absence(), 2);
	}

	@Test
	void anotherReactorWinsNothing() {
		EnergyReserve.Rules first = BaseDomeRules.reserve(ArcReactor.PALLADIUM), best = BaseDomeRules.reserve(ArcReactor.NANOTECH);
		EnergyReserve half = new EnergyReserve(first.capacity() / 2, 1000, false), moved = BaseDomeRules.moved(half, first, best, 1000);
		assertEquals(0.5f, moved.left(best, 1000), 1e-4);
		assertTrue(moved.holds(best, 1000));
		EnergyReserve down = new EnergyReserve(0, 1000, true), still = BaseDomeRules.moved(down, first, best, 1100);
		assertFalse(still.holds(best, 1100), "a dome that has fallen does not stand up for a new reactor");
	}

	@Test
	void anAmplifierAddsHalfAndWinsNothingAtOnce() {
		for (ArcReactor reactor : ArcReactor.values()) {
			EnergyReserve.Rules plain = BaseDomeRules.reserve(reactor, false), more = BaseDomeRules.reserve(reactor, true);
			assertEquals(BaseDomeRules.reserve(reactor), plain);
			assertEquals(1.5f * plain.capacity(), more.capacity(), 1e-3);
			assertEquals(plain.recharge(), more.recharge(), 1e-6, "it fills up no faster");
			EnergyReserve half = new EnergyReserve(plain.capacity() / 2, 1000, false), now = half;
			for (int i = 0; i < 20; i++) now = BaseDomeRules.amplified(BaseDomeRules.amplified(now, plain, more, 1000), more, plain, 1000);
			assertEquals(half.chargeAt(plain, 1000), now.chargeAt(plain, 1000), 1e-3, "in and out as often as one likes");
			assertTrue(BaseDomeRules.amplified(EnergyReserve.full(more, 1000), more, plain, 1000).chargeAt(plain, 1000) <= plain.capacity(), "never more than it holds");
			assertFalse(BaseDomeRules.amplified(new EnergyReserve(0, 1000, true), plain, more, 1001).holds(more, 1001), "a dome that has fallen does not come back for it");
		}
	}
}
