package com.mcumod.phases.octopus;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.octopus.ArmTasks.Job;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** One arm does one thing at a time, and there are only four of them. */
class ArmTasksTest {

	private static final int[] ALL = {0, 1, 2, 3};

	private final ArmTasks tasks = new ArmTasks();

	@Test
	void eachStrikesInItsTurnAndABusyOneIsSkipped() {
		Set<Integer> struck = new HashSet<>();
		for (int i = 0; i < 4; i++) struck.add(tasks.take(Job.STRIKE, 0, 11, tasks.inTurn()));
		assertEquals(Set.of(0, 1, 2, 3), struck);
		assertEquals(ArmTasks.NONE, tasks.take(Job.STRIKE, 5, 16, tasks.inTurn()), "all four are on their way");
		tasks.over(11);
		int first = tasks.take(Job.STRIKE, 11, 22, tasks.inTurn()), second = tasks.take(Job.STRIKE, 12, 23, tasks.inTurn());
		assertNotEquals(ArmChain.side(first), ArmChain.side(second), "one side, then the other");
		tasks.clear();
		tasks.take(Job.GRAB, 0, ArmTasks.ALWAYS, 0);
		for (int i = 0; i < 6; i++) {
			assertNotEquals(0, tasks.take(Job.STRIKE, 20L * i, 20L * i + 11, tasks.inTurn()), "that one holds somebody");
			tasks.over(20L * i + 11);
		}
	}

	@Test
	void anOrderGoesBeforeAnInstinctAndThatBeforeAChore() {
		for (int i : ALL) assertEquals(i, tasks.take(Job.DIG, 0, 100, ALL));
		assertEquals(ArmTasks.NONE, tasks.take(Job.PARRY, 0, 10, ALL), "a claw that digs protects nobody");
		assertEquals(ArmTasks.NONE, tasks.take(Job.FETCH, 0, 10, ALL));
		assertEquals(0, tasks.take(Job.STRIKE, 0, 11, ALL), "but it strikes when told to");
		assertEquals(1, tasks.take(Job.GRAB, 0, ArmTasks.ALWAYS, ALL));
		assertEquals(2, tasks.takeAll(Job.GUARD, 2, 0, ArmTasks.ALWAYS, ALL).length);
		assertEquals(ArmTasks.NONE, tasks.take(Job.STRIKE, 0, 11, ALL), "an order never takes an arm from another order");
		assertEquals(0, tasks.takeAll(Job.GUARD, 1, 0, 10, ALL).length);
		tasks.clear();
		tasks.take(Job.FETCH, 0, 30, 2);
		tasks.take(Job.DIG, 0, 30, 0);
		tasks.take(Job.GRAB, 0, 30, 1);
		tasks.take(Job.GRAB, 0, 30, 3);
		assertEquals(2, tasks.take(Job.STRIKE, 0, 11, ALL), "the least useful is called first");
	}

	@Test
	void whatStopsABlowRestsButStillWorks() {
		int arm = tasks.take(Job.PARRY, 0, 9, ALL);
		tasks.rest(arm, 39);
		assertEquals(1 << arm, tasks.over(9));
		assertEquals(3, tasks.available(Job.PARRY, 10));
		assertNotEquals(arm, tasks.take(Job.PARRY, 10, 19, ALL));
		assertEquals(arm, tasks.take(Job.STRIKE, 10, 21, arm), "it strikes all the same");
		tasks.clear();
		tasks.rest(0, 39);
		assertEquals(3, tasks.available(Job.PARRY, 38));
		assertEquals(4, tasks.available(Job.PARRY, 39));
	}

	@Test
	void twoOfThemCarry() {
		tasks.take(Job.GRAB, 0, ArmTasks.ALWAYS, 0);
		tasks.take(Job.DIG, 0, 50, 1);
		tasks.take(Job.DIG, 0, 50, 2);
		tasks.carry(true);
		int back = tasks.tooMany();
		assertEquals(Job.DIG, tasks.job(back), "whoever is held stays held");
		tasks.drop(back);
		assertEquals(ArmTasks.NONE, tasks.tooMany());
		assertEquals(ArmTasks.NONE, tasks.take(Job.PARRY, 0, 9, ALL), "the two others carry");
		assertEquals(1, tasks.available(Job.DIG, 0), "the one that digs already");
		assertTrue(tasks.take(Job.STRIKE, 0, 11, ALL) != ArmTasks.NONE, "the one that dug strikes instead");
		assertEquals(2, tasks.busy());
		assertEquals(0, tasks.takeAll(Job.GUARD, 2, 0, ArmTasks.ALWAYS, ALL).length, "none at all rather than one");
		tasks.carry(false);
		assertEquals(2, tasks.takeAll(Job.GUARD, 2, 0, ArmTasks.ALWAYS, ALL).length);
	}

	@Test
	void itIsOverWhenItIsOver() {
		tasks.take(Job.STRIKE, 0, 11, 2);
		assertEquals(0, tasks.over(10));
		tasks.extend(2, 20);
		assertEquals(0, tasks.over(11));
		assertEquals(4, tasks.over(20));
		assertNull(tasks.job(2));
		tasks.take(Job.GRAB, 0, ArmTasks.ALWAYS, 3);
		assertEquals(0, tasks.over(Long.MAX_VALUE - 1));
		tasks.clear();
		assertEquals(0, tasks.busy());
	}

	@Test
	void preferences() {
		assertArrayEquals(new int[]{0, 2, 1, 3}, ArmTasks.fromAbove(-1));
		assertArrayEquals(new int[]{2, 3, 0, 1}, ArmTasks.fromThe(1, true));
		assertArrayEquals(new int[]{1, 0, 3, 2}, ArmTasks.fromThe(-1, false));
	}

	@Test
	void whateverHappensTwoCarryAndCountsAreRight() {
		Random random = new Random(8);
		for (int t = 0; t < 20000; t++) {
			Job job = Job.values()[random.nextInt(Job.values().length)];
			int may = tasks.available(job, t) - tasks.count(job), before = tasks.count(job);
			int arm = tasks.take(job, t, t + 1 + random.nextInt(20), ALL);
			assertEquals(may > 0, arm != ArmTasks.NONE, job + " at " + t);
			if (arm != ArmTasks.NONE) assertEquals(before + 1, tasks.count(job));
			if (random.nextInt(9) == 0) {
				tasks.carry(random.nextBoolean());
				for (int back; (back = tasks.tooMany()) != ArmTasks.NONE; ) tasks.drop(back);
			}
			if (random.nextInt(4) == 0) tasks.rest(random.nextInt(4), t + 30);
			tasks.over(t);
			int sum = 0;
			for (Job one : EnumSet.allOf(Job.class)) sum += tasks.count(one);
			assertEquals(tasks.busy(), sum);
		}
	}
}
