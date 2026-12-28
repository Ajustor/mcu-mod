package com.mcumod.phases.stark.power;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import org.junit.jupiter.api.Test;

class PowerFlowTest {

	private static final class Tank extends SnapshotParticipant<Long> implements PowerFlow.Taker<String> {

		final String name;
		final long room;
		long has;

		Tank(String name, long room) {
			this.name = name;
			this.room = room;
		}

		@Override
		public String where() {
			return name;
		}

		@Override
		public long take(long most, TransactionContext transaction) {
			long more = Math.min(most, room - has);
			if (more <= 0) return 0;
			updateSnapshots(transaction);
			has += more;
			return more;
		}

		@Override
		protected Long createSnapshot() {
			return has;
		}

		@Override
		protected void readSnapshot(Long snapshot) {
			has = snapshot;
		}
	}

	private static long push(PowerFlow<String> flow, long most, String from, int tick) {
		try (Transaction transaction = Transaction.openOuter()) {
			long given = flow.insert(most, from, tick, transaction);
			transaction.commit();
			return given;
		}
	}

	@Test
	void partsAreEqualButForThoseWhoWantLess() {
		assertArrayEquals(new long[] {40, 40, 40}, PowerFlow.split(120, new long[] {120, 120, 120}, 0));
		assertArrayEquals(new long[] {10, 55, 55}, PowerFlow.split(120, new long[] {10, 120, 120}, 0));
		assertArrayEquals(new long[] {10, 0, 20}, PowerFlow.split(120, new long[] {10, 0, 20}, 5));
		assertArrayEquals(new long[0], PowerFlow.split(120, new long[0], 3));
	}

	@Test
	void theRestGoesToEachInTurn() {
		assertArrayEquals(new long[] {1, 0, 0}, PowerFlow.split(1, new long[] {9, 9, 9}, 0));
		assertArrayEquals(new long[] {0, 0, 1}, PowerFlow.split(1, new long[] {9, 9, 9}, 2));
		assertArrayEquals(new long[] {3, 4, 4}, PowerFlow.split(11, new long[] {9, 9, 9}, -2));
	}

	@Test
	void whoPushesGetsNothingBack() {
		Tank pusher = new Tank("pusher", 1000), other = new Tank("other", 30);
		assertEquals(30, push(new PowerFlow<>(2000, List.of(pusher, other)), 100, "pusher", 1));
		assertEquals(0, pusher.has);
		assertEquals(30, other.has);
	}

	@Test
	void theLimitIsForTheWholeNetworkAndForATick() {
		Tank tank = new Tank("tank", 100_000);
		PowerFlow<String> flow = new PowerFlow<>(2000, List.of(tank));
		assertEquals(1500, push(flow, 1500, "a", 1));
		assertEquals(500, push(flow, 1500, "b", 1));
		assertEquals(0, push(flow, 1500, "c", 1));
		assertEquals(1500, push(flow, 1500, "a", 2));
		assertEquals(3500, tank.has);
	}

	@Test
	void onlyWhatWasTakenCounts() {
		PowerFlow<String> flow = new PowerFlow<>(2000, List.of(new Tank("a", 100), new Tank("b", 5000)));
		assertEquals(100, push(flow, 2000, "b", 1));
		assertEquals(1900, push(flow, 2000, "a", 1));
	}

	@Test
	void anAbortedPushLeavesNoTrace() {
		Tank tank = new Tank("tank", 100_000);
		PowerFlow<String> flow = new PowerFlow<>(2000, List.of(tank));
		push(flow, 500, "a", 1);
		try (Transaction transaction = Transaction.openOuter()) {
			assertEquals(1500, flow.insert(9000, "a", 1, transaction));
			assertEquals(0, flow.insert(9000, "a", 1, transaction));
		}
		assertEquals(500, tank.has);
		try (Transaction transaction = Transaction.openOuter()) {
			try (Transaction inner = transaction.openNested()) {
				flow.insert(1000, "a", 1, inner);
			}
			assertEquals(1500, flow.insert(9000, "a", 1, transaction));
			transaction.commit();
		}
		assertEquals(2000, tank.has);
	}

	@Test
	void aRebuiltNetworkKeepsTheLimitOfTheTick() {
		Tank tank = new Tank("tank", 100_000);
		PowerFlow<String> before = new PowerFlow<>(2000, List.of(tank)), after = new PowerFlow<>(2000, List.of(tank));
		push(before, 1800, "a", 7);
		after.follow(before);
		assertEquals(200, push(after, 1800, "a", 7));
		assertEquals(1800, push(after, 1800, "a", 8));
	}

	/** Two networks joined by machines that pass on at once what they get, both ways. */
	@Test
	void networksThatFeedEachOtherDoNotLoop() {
		List<PowerFlow.Taker<String>> left = new ArrayList<>(), right = new ArrayList<>();
		PowerFlow<String> a = new PowerFlow<>(2000, left), b = new PowerFlow<>(2000, right);
		Tank first = new Tank("first", 1_000_000), second = new Tank("second", 1_000_000);
		left.add(through("bridge", b));
		left.add(first);
		right.add(through("bridge2", a));
		right.add(second);
		assertEquals(100, push(a, 100, "generator", 1));
		assertEquals(100, first.has + second.has);
		assertEquals(50, first.has);
		assertEquals(100, push(b, 100, "generator", 2));
		assertEquals(200, first.has + second.has);
	}

	private static PowerFlow.Taker<String> through(String name, PowerFlow<String> to) {
		return new PowerFlow.Taker<>() {
			@Override
			public String where() {
				return name;
			}

			@Override
			public long take(long most, TransactionContext transaction) {
				return to.insert(most, name, 1, transaction);
			}
		};
	}
}
