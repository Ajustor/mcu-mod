package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.suit.TripSequence.Phase;
import com.mcumod.core.suit.TripSequence.Step;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Follows the pieces: whatever happens, they are in one place and one only. */
class TripSequenceTest {

	private enum Place {
		STATION, TRIP, WORLD
	}

	/** A world in which everything is fine, unless told otherwise. */
	private static final class World implements TripSequence.Sight {
		boolean owner = true, loaded = true, free = true, another, room = true;
		TripSequence trip;
		/** Every place that has them. */
		final Set<Place> pieces;
		boolean over, apart;

		World(TripSequence trip, Place at) {
			this.trip = trip;
			this.pieces = EnumSet.of(at);
		}

		@Override
		public boolean isOwnerThere() {
			return owner;
		}

		@Override
		public boolean isStationLoaded() {
			return loaded;
		}

		@Override
		public boolean isStationFree() {
			return free;
		}

		@Override
		public boolean findStation() {
			if (another) free = true;
			return another;
		}

		@Override
		public boolean findRoom() {
			return room;
		}

		@Override
		public boolean isRoomFree() {
			return room;
		}

		/** What {@code Stations} does with each step. */
		Step tick() {
			if (over) return Step.NONE;
			Step step = trip.tick(this);
			switch (step) {
				case TAKE -> {
					move(Place.STATION, Place.TRIP);
					trip.took(20);
				}
				case LAND -> {
					move(Place.TRIP, Place.WORLD);
					over = true;
				}
				case PARK -> {
					move(Place.TRIP, Place.STATION);
					over = true;
				}
				case GIVE_UP -> over = true;
				default -> {
				}
			}
			assertEquals(1, pieces.size(), "after " + step);
			assertEquals(!over && trip.phase().hasPieces(), pieces.contains(Place.TRIP), "after " + step);
			return step;
		}

		private void move(Place from, Place to) {
			assertTrue(pieces.remove(from), "nothing in the " + from);
			assertTrue(pieces.add(to));
		}

		void run(int ticks) {
			for (int i = 0; i < ticks && !over; i++) tick();
		}

		void until(Phase phase) {
			for (int i = 0; i < 2000 && trip.phase() != phase; i++) tick();
			assertEquals(phase, trip.phase());
		}

		/** The game stops, and starts again with what was saved. */
		void restart() {
			if (trip.phase().hasPieces()) trip = TripSequence.restore(trip.phase(), apart, trip.left());
			else over = true;
		}
	}

	private static World called() {
		return new World(TripSequence.call(false), Place.STATION);
	}

	private static World sent() {
		return new World(TripSequence.send(false, 20), Place.TRIP);
	}

	@Test
	void comesDownNextToItsOwner() {
		World world = called();
		assertEquals(Step.TAKE, world.tick());
		world.until(Phase.LANDING);
		assertEquals(Set.of(Place.TRIP), world.pieces);
		world.run(TripSequence.DESCENT);
		assertEquals(Set.of(Place.WORLD), world.pieces);
	}

	/** Several that are called at once: each stays in its station until its turn, and a restart meanwhile leaves it there. */
	@Test
	void oneThatWaitsForItsTurnIsStillInItsStation() {
		World world = new World(TripSequence.call(false).after(14), Place.STATION);
		world.run(14);
		assertEquals(Set.of(Place.STATION), world.pieces);
		assertEquals(Phase.FETCH, world.trip.phase());
		assertEquals(Step.TAKE, world.tick());
		world = new World(TripSequence.call(false).after(14), Place.STATION);
		world.run(10);
		world.restart();
		assertEquals(Set.of(Place.STATION), world.pieces);
	}

	@Test
	void nothingMovesUntilTheLandIsLoaded() {
		World world = called();
		world.loaded = false;
		world.run(TripSequence.LOADING);
		assertFalse(world.over);
		assertEquals(Set.of(Place.STATION), world.pieces);
		assertEquals(Step.GIVE_UP, world.tick());
		assertEquals(Set.of(Place.STATION), world.pieces);
	}

	@Test
	void doesNotLeaveForSomebodyWhoIsGone() {
		World world = called();
		world.owner = false;
		assertEquals(Step.GIVE_UP, world.tick());
		assertEquals(Set.of(Place.STATION), world.pieces);
	}

	@Test
	void waitsALittleForItsOwnerThenGoesBack() {
		for (Phase phase : new Phase[]{Phase.COMING, Phase.LANDING}) {
			World world = called();
			world.until(phase);
			world.owner = false;
			world.run(TripSequence.ABSENCE - 10);
			assertEquals(Phase.COMING, world.trip.phase(), "gone while " + phase);
			world.run(2000);
			assertEquals(Set.of(Place.STATION), world.pieces, "gone while " + phase);
		}
	}

	@Test
	void anOwnerWhoComesBackInTimeGetsIt() {
		World world = called();
		world.until(Phase.COMING);
		world.owner = false;
		world.run(TripSequence.ABSENCE / 2);
		world.owner = true;
		world.run(200);
		assertEquals(Set.of(Place.WORLD), world.pieces);
	}

	@Test
	void withoutRoomItWaitsUpThereThenGoesBack() {
		World world = called();
		world.room = false;
		world.run(TripSequence.PATIENCE / 2);
		assertEquals(Phase.COMING, world.trip.phase());
		world.run(2000);
		assertEquals(Set.of(Place.STATION), world.pieces);
	}

	@Test
	void takenPlacesAreLeft() {
		World world = called();
		world.until(Phase.LANDING);
		world.room = false;
		assertEquals(Step.CLIMB, world.tick());
		world.room = true;
		world.run(200);
		assertEquals(Set.of(Place.WORLD), world.pieces);

		world = sent();
		world.until(Phase.PARKING);
		world.free = false;
		world.another = true;
		assertEquals(Step.CLIMB, world.tick());
		world.run(200);
		assertEquals(Set.of(Place.STATION), world.pieces);
	}

	@Test
	void withoutAStationItIsKeptUntilThereIsOne() {
		World world = sent();
		world.free = false;
		world.run(5000);
		assertEquals(Phase.WAITING, world.trip.phase());
		assertEquals(Set.of(Place.TRIP), world.pieces);
		world.another = true;
		world.run(200);
		assertEquals(Set.of(Place.STATION), world.pieces);
	}

	@Test
	void canBeCalledAgainOnItsWayBack() {
		for (Phase phase : new Phase[]{Phase.RETURNING, Phase.PARKING, Phase.WAITING}) {
			World world = sent();
			if (phase == Phase.WAITING) world.free = false;
			world.until(phase);
			world.trip.recall(20);
			assertTrue(world.trip.phase().isComing());
			world.run(200);
			assertEquals(Set.of(Place.WORLD), world.pieces, "called while " + phase);
		}
	}

	@Test
	void survivesAStopAtAnyTick() {
		for (int at = 0; at < 80; at++) {
			World world = called();
			world.run(at);
			world.restart();
			world.run(2000);
			assertEquals(at == 0 ? Set.of(Place.STATION) : Set.of(Place.WORLD), world.pieces, "stopped after " + at);
			world = sent();
			world.run(at);
			world.restart();
			world.run(2000);
			assertEquals(Set.of(Place.STATION), world.pieces, "stopped on its way back after " + at);
		}
	}

	/** The world says no at the last moment: it still has its pieces, and does it again. */
	@Test
	void whatIsRefusedIsDoneAgain() {
		TripSequence trip = TripSequence.call(false);
		World world = new World(trip, Place.STATION);
		world.until(Phase.LANDING);
		trip.missed();
		assertEquals(Phase.COMING, trip.phase());
		world.run(200);
		assertEquals(Set.of(Place.WORLD), world.pieces);
	}

	@Test
	void oneThatComesInPiecesNeedsNoRoom() {
		World world = new World(TripSequence.call(true), Place.STATION);
		world.room = false;
		world.run(30);
		assertEquals(Set.of(Place.WORLD), world.pieces);
	}

	private static World part(TripSequence trip) {
		World world = new World(trip, Place.TRIP);
		world.apart = true;
		return world;
	}

	/** Close to its station, one part goes straight there. */
	@Test
	void onePartCrossesOverToItsStation() {
		World world = part(TripSequence.cross(true, 30));
		world.run(29);
		assertEquals(Phase.RETURNING, world.trip.phase());
		assertEquals(Step.PARK, world.tick());
		assertEquals(Set.of(Place.STATION), world.pieces);

		// Something else has taken its place meanwhile: up again, and to another one.
		world = part(TripSequence.cross(true, 30));
		world.run(10);
		world.free = false;
		world.another = true;
		assertEquals(Step.CLIMB, world.tick());
		world.run(200);
		assertEquals(Set.of(Place.STATION), world.pieces);

		world = part(TripSequence.cross(true, 30));
		world.run(10);
		world.trip.recall(0);
		assertEquals(Step.LAND, world.tick());
	}

	/** A suit in as many places as it has parts: the game stops in the middle of all of their trips, and each still ends where it was going. */
	@Test
	void everyPartIsOnItsOwn() {
		for (int at = 0; at < 160; at += 3) {
			List<World> parts = new ArrayList<>();
			for (SuitPart part : SuitPart.values()) {
				int late = 4 * part.ordinal();
				parts.add(part(part.ordinal() % 3 == 0 ? TripSequence.come(true, 20 + late) : part.ordinal() % 3 == 1 ? TripSequence.send(true, 20 + late) : TripSequence.cross(true, 20 + late)));
			}
			for (World part : parts) part.run(at);
			for (World part : parts) if (!part.over) part.restart();
			for (World part : parts) part.run(2000);
			for (int i = 0; i < parts.size(); i++) assertEquals(Set.of(i % 3 == 0 ? Place.WORLD : Place.STATION), parts.get(i).pieces, SuitPart.values()[i] + ", stopped after " + at);
		}
	}

	/** Its owner is gone while some of them come: those go back, and the ones that had landed are left alone. */
	@Test
	void partsThatHaveNotComeYetGoBack() {
		List<World> parts = new ArrayList<>();
		for (int i = 0; i < 8; i++) parts.add(part(TripSequence.come(true, 20 + 4 * i)));
		for (World part : parts) part.run(33);
		for (World part : parts) part.owner = false;
		for (World part : parts) part.run(2000);
		for (int i = 0; i < 8; i++) assertEquals(Set.of(20 + 4 * i <= 33 ? Place.WORLD : Place.STATION), parts.get(i).pieces, "part " + i);
	}

	@Test
	void isAwayLongerWhenItComesFromFar() {
		assertTrue(TripSequence.way(600) > TripSequence.way(60));
		assertEquals(TripSequence.way(5000), TripSequence.way(50000));
	}
}
