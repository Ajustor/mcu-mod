package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.suit.PodSortie.Phase;
import com.mcumod.core.suit.PodSortie.Step;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PodSortieTest {

	private static final int WAY = 20, CLEAR = PodLaunch.CLEAR;

	private static final class World implements PodSortie.Sight {
		boolean there = true, falling, carried;
		int crossing = 30, dive, spare;

		@Override
		public boolean isThere() {
			return there;
		}

		@Override
		public boolean isFalling() {
			return falling;
		}

		@Override
		public boolean falls(int ticks) {
			return ticks <= spare;
		}

		@Override
		public int dive() {
			return dive;
		}

		@Override
		public boolean isCarried() {
			return carried;
		}

		@Override
		public int crossing() {
			return crossing;
		}
	}

	private final World world = new World();
	private final PodSortie pod = new PodSortie();
	/** Everything the ramp was told to do, in order. */
	private final List<Step> done = new ArrayList<>();

	@BeforeEach
	void home() {
		assertEquals(Phase.HOME, pod.phase());
	}

	private void ticks(int many) {
		for (int i = 0; i < many; i++) if (pod.tick(world) instanceof Step step && step != Step.NONE) done.add(step);
	}

	/** Every one of them ends there, whatever happens on the way. */
	private void endsAtHome(Step... steps) {
		world.carried = false;
		ticks(1000);
		assertEquals(Phase.HOME, pod.phase());
		assertEquals(List.of(steps), done);
	}

	@Test
	void itBringsTheSuitAndComesHome() {
		pod.brings(WAY);
		ticks(CLEAR + WAY - 1);
		assertEquals(Phase.BRINGS, pod.phase());
		assertEquals(List.of(), done);
		ticks(1);
		assertEquals(List.of(Step.DELIVER), done);
		world.carried = true;
		ticks(80);
		assertEquals(Phase.SERVES, pod.phase());
		world.carried = false;
		ticks(1);
		assertEquals(Phase.RETURNS, pod.phase());
		assertEquals(CLEAR + 30, pod.ticks());
		assertEquals(30, pod.crossing());
		ticks(CLEAR + 30);
		assertEquals(List.of(Step.DELIVER, Step.LANDED), done);
		endsAtHome(Step.DELIVER, Step.LANDED);
	}

	@Test
	void itFetchesTheSuitAndComesHome() {
		pod.fetches(WAY);
		world.falling = true; // that changes nothing for an empty one
		ticks(CLEAR + WAY);
		assertEquals(Phase.SERVES, pod.phase());
		endsAtHome(Step.STORE, Step.LANDED);
	}

	/** Dead, disconnected or in another world on the way: the suit has not left the ramp, or is still on them. */
	@Test
	void nobodyIsThereAnyMore() {
		for (boolean brings : new boolean[]{true, false}) for (int at : new int[]{0, 5, CLEAR, CLEAR + 1, CLEAR + WAY - 1}) {
			done.clear();
			world.there = true;
			if (brings) pod.brings(WAY);
			else pod.fetches(WAY);
			ticks(at);
			world.there = false;
			ticks(1);
			assertEquals(Phase.RETURNS, pod.phase());
			assertEquals(at <= CLEAR ? at : CLEAR + 30, pod.ticks(), "from where it is");
			endsAtHome(Step.LANDED);
		}
	}

	/** They jump off something on the way and the ground is near: it is on them at once; from its ramp the pod goes on into the sky. */
	@Test
	void theyFallMeanwhile() {
		for (int at : new int[]{0, PodLaunch.LIFT, PodLaunch.LIFT + 1, CLEAR + 5}) {
			done.clear();
			world.falling = false;
			pod.brings(WAY);
			ticks(at);
			world.falling = true;
			ticks(1);
			assertEquals(List.of(Step.DELIVER), done);
			assertEquals(at <= PodLaunch.LIFT ? Phase.LEAVES : Phase.SERVES, pod.phase());
			assertEquals(at <= PodLaunch.LIFT ? at : 0, pod.ticks());
			endsAtHome(Step.DELIVER, Step.LANDED);
		}
	}

	/** High enough, its ramp lets go of it first, and it goes after them from there: one pod, all along. */
	@Test
	void itsRampLetsGoOfItFirst() {
		for (int at : new int[]{0, 9, PodLaunch.LIFT}) for (int dive : new int[]{0, 14}) {
			done.clear();
			world.falling = false;
			world.dive = dive;
			world.spare = PodLaunch.LIFT + 1 - at;
			pod.brings(WAY);
			ticks(at);
			world.falling = true;
			ticks(PodLaunch.LIFT + 1 - at);
			assertEquals(Phase.BRINGS, pod.phase());
			assertEquals(PodLaunch.LIFT + 1, pod.ticks());
			assertEquals(List.of(), done);
			ticks(1);
			assertEquals(dive > 0 ? Phase.DIVES : Phase.SERVES, pod.phase());
			ticks(dive);
			assertEquals(List.of(Step.DELIVER), done);
			endsAtHome(Step.DELIVER, Step.LANDED);
		}
	}

	/** High enough, it leaves its path and catches up with them first; whatever they do then, it is there in as many ticks. */
	@Test
	void itDivesAfterThem() {
		world.dive = 14;
		for (boolean lands : new boolean[]{true, false}) for (int at : new int[]{PodLaunch.LIFT + 1, CLEAR + 5}) {
			done.clear();
			pod.brings(WAY);
			world.falling = false;
			ticks(at);
			world.falling = true;
			ticks(1);
			assertEquals(Phase.DIVES, pod.phase());
			assertEquals(0, pod.ticks());
			ticks(5);
			world.falling = !lands;
			ticks(8);
			assertEquals(List.of(), done);
			ticks(1);
			assertEquals(List.of(Step.DELIVER), done);
			assertEquals(Phase.SERVES, pod.phase());
			endsAtHome(Step.DELIVER, Step.LANDED);
		}
	}

	/** Nobody to dive to any more: it turns back from there, however low it was when it began. */
	@Test
	void itTurnsBackFromItsDive() {
		world.dive = 14;
		pod.brings(WAY);
		ticks(PodLaunch.LIFT + 1);
		world.falling = true;
		ticks(4);
		world.there = false;
		ticks(1);
		assertEquals(Phase.RETURNS, pod.phase());
		assertEquals(CLEAR + 30, pod.ticks());
		endsAtHome(Step.LANDED);
	}

	/** Out of sight, it waits up there for as long as it is around somebody. */
	@Test
	void itIsLostInTheSkyAndComesBackFromIt() {
		pod.leaves();
		world.carried = true;
		ticks(PodFlight.AWAY);
		assertEquals(Phase.AFAR, pod.phase());
		ticks(3 * PodSortie.PAUSE);
		assertEquals(Phase.AFAR, pod.phase());
		world.carried = false;
		ticks(1);
		assertEquals(Phase.DOWN, pod.phase());
		assertEquals(PodFlight.AWAY, pod.ticks());
		endsAtHome(Step.LANDED);
	}

	@Test
	void theirsIsTooFarToBeSeenFromTheRamp() {
		pod.fetches(WAY);
		world.crossing = 0;
		ticks(CLEAR + WAY + 1);
		assertEquals(Phase.AFAR, pod.phase());
		endsAtHome(Step.STORE, Step.LANDED);
	}

	@Test
	void toldToComeBack() {
		pod.brings(WAY);
		ticks(CLEAR + 3);
		pod.turnBack(world);
		assertEquals(Phase.RETURNS, pod.phase());
		pod.turnBack(world); // twice is once
		assertEquals(CLEAR + 30, pod.ticks());
		endsAtHome(Step.LANDED);
	}

	/** Whoever looks has the same clock between two words of the server. */
	@Test
	void whoeverLooksFollows() {
		PodSortie seen = new PodSortie();
		pod.fetches(WAY);
		seen.set(pod.phase(), pod.ticks(), pod.crossing());
		for (int i = 0; i < 400; i++) {
			Phase before = pod.phase();
			pod.tick(world);
			seen.follow();
			if (pod.phase() != before) seen.set(pod.phase(), pod.ticks(), pod.crossing());
			assertEquals(pod.ticks(), seen.ticks(), pod.phase() + " after " + i);
		}
		assertTrue(pod.phase() == Phase.HOME);
	}
}
