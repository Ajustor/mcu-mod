package com.mcumod.phases.outriders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.energy.DomeGap;
import com.mcumod.core.energy.EnergyReserve;
import com.mcumod.phases.outriders.AssaultState.Chiefs;
import com.mcumod.phases.outriders.OutriderRules.Stage;
import com.mojang.serialization.JsonOps;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class OutriderRulesTest {

	@Test
	void moreComeForMorePlayersButNeverACrowd() {
		for (int wave = 1; wave <= OutriderRules.LAST + 1; wave++) for (int players = 1; players < 8; players++) {
			assertTrue(OutriderRules.wave(wave, players + 1) > OutriderRules.wave(wave, players));
		}
		for (int wave = 1; wave < OutriderRules.LAST; wave++) assertTrue(OutriderRules.wave(wave + 1, 1) > OutriderRules.wave(wave, 1), "each wave is larger");
		assertEquals(16, OutriderRules.cap(1, 5));
		assertEquals(24, OutriderRules.cap(2, 5));
		assertEquals(40, OutriderRules.cap(4, 5));
		assertEquals(40, OutriderRules.cap(20, 5));
		assertTrue(OutriderRules.cap(4, 30) < 40 && OutriderRules.cap(4, 45) < OutriderRules.cap(4, 30), "fewer when the server is slow");
		assertTrue(OutriderRules.cap(1, 100) > 0);
		assertEquals(OutriderRules.wave(1, 1), OutriderRules.wave(0, 0), "whatever is asked");
	}

	@Test
	void aWaveNeverLastsForEver() {
		assertFalse(OutriderRules.over(5, 100));
		assertTrue(OutriderRules.over(1, 100), "nobody hunts for the last one");
		assertTrue(OutriderRules.over(30, OutriderRules.LONGEST));
	}

	@Test
	void theDomeGivesWayWhenItHasNothingLeft() {
		assertFalse(OutriderRules.opens(Stage.WAVES, 1));
		assertTrue(OutriderRules.opens(Stage.WAVES, 0));
		assertTrue(OutriderRules.opens(Stage.LAST, OutriderRules.SHIELD));
		assertFalse(OutriderRules.opens(Stage.NOTICE, 0));
		float shield = OutriderRules.SHIELD;
		for (int i = 0; i < 100_000; i++) shield = OutriderRules.struck(shield, 1);
		assertEquals(0, shield);
		assertTrue(OutriderRules.struck(100, 4) > OutriderRules.struck(100, 1), "with more of them to strike it, each blow takes less");
		assertEquals(OutriderRules.SHIELD, OutriderRules.mend(OutriderRules.SHIELD - 1));
		// The real one is never emptied: nothing that happens to it by the way may bring it down.
		assertEquals(1, OutriderRules.shows(OutriderRules.SHIELD), 1e-6);
		assertEquals(OutriderRules.LEAST, OutriderRules.shows(0), 1e-6);
		assertEquals(OutriderRules.LEAST, OutriderRules.shows(-10), 1e-6);
	}

	@Test
	void theyAreSpreadOverTheSideOfTheGate() {
		Set<Long> places = new HashSet<>();
		for (int id = 0; id < 40; id++) {
			double at = OutriderRules.place(id);
			assertTrue(Math.abs(Math.toDegrees(at)) <= 52.0001);
			places.add(Math.round(Math.toDegrees(at) * 2));
		}
		assertTrue(places.size() > 36, "hardly two at the same place");
		int diggers = 0;
		for (int i = 0; i < 30; i++) if (OutriderRules.digs(i)) diggers++;
		assertEquals(10, diggers);
		Set<Double> ships = new HashSet<>();
		for (int i = 0; i < OutriderRules.SHIPS; i++) ships.add(OutriderRules.ship(i));
		assertEquals(OutriderRules.SHIPS, ships.size());
	}

	@Test
	void aShipComesDownAndStays() {
		double before = OutriderRules.above(OutriderRules.FALLS);
		assertTrue(before > 150, "out of the sky");
		for (int t = OutriderRules.FALLS - 1; t >= 0; t--) {
			double now = OutriderRules.above(t);
			assertTrue(now < before);
			before = now;
		}
		assertEquals(0, OutriderRules.above(0));
		assertEquals(0, OutriderRules.above(-50));
	}

	@Test
	void itGetsDarkAndClearsAgain() {
		Dusk comes = new Dusk(BlockPos.ZERO, false, 1000), goes = new Dusk(BlockPos.ZERO, true, 1000);
		assertEquals(0, comes.strength(1000, 0, 0), 1e-6);
		assertEquals(1, comes.strength(3000, 0, 0), 1e-6);
		assertEquals(1, comes.strength(3000, 150, 0), 1e-6);
		assertEquals(0, comes.strength(3000, 400, 0), 1e-6, "only around the city");
		assertEquals(1, goes.strength(1000, 0, 0), 1e-6);
		assertEquals(0, goes.strength(1000 + Stage.SETTLING.lasts(), 0, 0), 1e-6, "clear before it is over");
	}

	@Test
	void anAssaultIsReadBackAsItWas() {
		UUID one = new UUID(1, 2), giant = new UUID(3, 4);
		Chiefs chiefs = Chiefs.NONE.giant(giant).lance(new UUID(5, 6)).without(new UUID(5, 6));
		assertTrue(chiefs.has(giant) && chiefs.lanceFell() && !chiefs.fell());
		assertTrue(chiefs.without(giant).fell());
		assertFalse(chiefs.without(new UUID(9, 9)).giantFell(), "somebody else is not one of them");
		AssaultState state = new AssaultState(new BlockPos(1, 2, 3), Stage.LAST, 12, 4, 10, 3, List.of(one), chiefs, 123.5f, 70, 5, true, 0b1011L << 40, new EnergyReserve(321, 99, false), List.of(new BlockPos(7, 8, 9)));
		var json = AssaultState.CODEC.encodeStart(JsonOps.INSTANCE, state).getOrThrow();
		assertEquals(state, AssaultState.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
		assertTrue(state.has(one) && state.has(giant) && !state.has(new UUID(5, 6)));
		assertEquals(Stage.SETTLING, Stage.of("something newer"), "what is not known ends");
		AssaultState none = new AssaultState(BlockPos.ZERO, Stage.NOTICE, 0, 1, 0, 0, List.of(), new Chiefs(Optional.empty(), Optional.empty(), false, false), 1, 1, 0, false, 0, new EnergyReserve(0, 0, false), List.of());
		assertEquals(none, AssaultState.CODEC.parse(JsonOps.INSTANCE, AssaultState.CODEC.encodeStart(JsonOps.INSTANCE, none).getOrThrow()).getOrThrow());
	}

	@Test
	void theSectionIsAnArchInFrontOfTheGate() {
		DomeGap gap = new DomeGap(BlockPos.ZERO, 0, 9, 13, 0);
		Vec3 centre = new Vec3(0, -20, 0);
		assertTrue(gap.isIn(centre, 0, new Vec3(0, 1, 74), 1));
		assertTrue(gap.isIn(centre, 0, new Vec3(6, 3, 74), 1));
		assertFalse(gap.isIn(centre, 0, new Vec3(10, 1, 73), 1), "beside it");
		assertFalse(gap.isIn(centre, 0, new Vec3(0, 14, 70), 1), "above it");
		assertFalse(gap.isIn(centre, 0, new Vec3(0, 1, -74), 1), "on the other side of the city");
		assertFalse(gap.isIn(centre, 0, new Vec3(0, 1, 74), 0), "before it opens");
		assertEquals(0, gap.open(0), 1e-6);
		assertEquals(1, gap.open(DomeGap.OPENS + 1), 1e-6);
	}
}
