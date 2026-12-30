package com.mcumod.phases.contract;

import static com.mcumod.phases.contract.ContractRules.DAY;
import static com.mcumod.phases.contract.ContractRules.NEVER;
import static com.mcumod.phases.side.Side.FREE;
import static com.mcumod.phases.side.Side.HYDRA;
import static com.mcumod.phases.side.Side.SHIELD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.mcumod.phases.side.Side;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;

class ContractRulesTest {

	private static final UUID ONE = new UUID(1, 1), OTHER = new UUID(1, 2);
	private static final Map<String, Integer> SOME = Map.of("a", 0, "b", 0, "c", 0, "d", 1, "e", 1, "f", 2, "g", 2, "h", 2, "i", 2);

	@Test
	void oneOfEachRankTheSameWheneverAsked() {
		List<String> offers = ContractRules.offers(SOME, 42, ONE, 7);
		assertEquals(List.of(0, 1, 2), offers.stream().map(SOME::get).toList());
		// After a relog: another map, read in another order.
		Map<String, Integer> again = new HashMap<>();
		SOME.keySet().stream().sorted(java.util.Comparator.reverseOrder()).forEach(id -> again.put(id, SOME.get(id)));
		assertEquals(offers, ContractRules.offers(again, 42, new UUID(1, 1), 7));
	}

	@Test
	void otherOnesTheNextDay() {
		Set<String> seen = new HashSet<>();
		for (long day = 0; day < 40; day++) {
			List<String> today = ContractRules.offers(SOME, 42, ONE, day), next = ContractRules.offers(SOME, 42, ONE, day + 1);
			for (int rank = 0; rank < 3; rank++) assertNotEquals(today.get(rank), next.get(rank), "day " + day + ", rank " + rank);
			seen.addAll(today);
		}
		assertEquals(SOME.keySet(), seen, "in the end everything is offered");
	}

	@Test
	void notTheSameForEverybodyNorInEveryWorld() {
		int players = 0, worlds = 0;
		for (long day = 0; day < 40; day++) {
			if (!ContractRules.offers(SOME, 42, ONE, day).equals(ContractRules.offers(SOME, 42, OTHER, day))) players++;
			if (!ContractRules.offers(SOME, 42, ONE, day).equals(ContractRules.offers(SOME, 43, ONE, day))) worlds++;
		}
		assertTrue(players > 0 && worlds > 0, players + " " + worlds);
	}

	@Test
	void aRankWithoutContractsIsNotOffered() {
		assertEquals(List.of("a", "f"), ContractRules.offers(Map.of("a", 0, "f", 2), 1, ONE, 3));
		assertEquals(List.of(), ContractRules.offers(Map.of(), 1, ONE, 3));
	}

	/** No outpost around: another one of the same rank, and the same for as long as there is none. */
	@Test
	void whatCannotBeHadIsReplacedByTheNext() {
		Map<String, Integer> ranks = Map.of("a", 0, "b", 0, "c", 0);
		UUID player = new UUID(5, 6);
		for (long day = 0; day < 6; day++) {
			String usual = ContractRules.offers(ranks, 7, player, day).getFirst(), other = ContractRules.offers(ranks, 7, player, day, id -> !id.equals(usual)).getFirst();
			assertNotEquals(usual, other);
			assertEquals(other, ContractRules.offers(ranks, 7, player, day + 1).getFirst(), "that of the next day");
			assertEquals(List.of(), ContractRules.offers(ranks, 7, player, day, id -> false));
		}
	}

	@Test
	void oneAgentOrTwoSoldiersComeAlong() {
		assertEquals(1, ContractRules.helpers(SHIELD));
		assertEquals(2, ContractRules.helpers(HYDRA));
	}

	@Test
	void ranksOpenWithTrust() {
		assertTrue(ContractRules.isOpen(0, 0));
		assertFalse(ContractRules.isOpen(1, 2));
		assertTrue(ContractRules.isOpen(1, 3));
		assertFalse(ContractRules.isOpen(2, 7));
		assertTrue(ContractRules.isOpen(2, 8));
		assertEquals(List.of(120, 240, 400), List.of(ContractRules.experience(0), ContractRules.experience(1), ContractRules.experience(2)));
	}

	@Test
	void whatWasTakenIsForgottenTheNextDay() {
		ContractLog log = ContractLog.NEW.take("a", 5).take("d", 5);
		assertTrue(log.isTaken("a", 5) && log.isTaken("d", 5));
		assertFalse(log.isTaken("a", 6));
		assertEquals(Set.of("b"), log.take("b", 6).taken());
		assertFalse(ContractLog.NEW.isTaken("a", 0));
	}

	@Test
	void whoeverWasMetGivesWorkForTheirSideOnly() {
		assertFalse(ContractLog.NEW.hasMet(SHIELD));
		ContractLog fury = ContractLog.NEW.meet("nick_fury");
		assertTrue(fury.hasMet(SHIELD));
		assertFalse(fury.hasMet(HYDRA));
		for (String giver : List.of("strucker", "zemo", "red_skull")) assertTrue(ContractLog.NEW.meet(giver).hasMet(HYDRA), giver);
		assertEquals(FREE, ContractRules.side("somebody"));
		assertEquals(SHIELD, ContractRules.worksFor(FREE));
		assertEquals(HYDRA, ContractRules.worksFor(HYDRA));
	}

	@Test
	void theLogIsSavedAndAnOlderPlayerHasNone() {
		ContractLog log = ContractLog.NEW.meet("zemo").take("a", 5);
		assertEquals(log, ContractLog.CODEC.parse(JsonOps.INSTANCE, ContractLog.CODEC.encodeStart(JsonOps.INSTANCE, log).getOrThrow()).getOrThrow());
		assertEquals(ContractLog.NEW, ContractLog.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow());
	}

	@Test
	void threeDaysToGetThereAndOneOnceThere() {
		long at = 1000;
		assertFalse(ContractRules.isLate(at, NEVER, at + 3L * DAY - 1));
		assertTrue(ContractRules.isLate(at, NEVER, at + 3L * DAY));
		assertFalse(ContractRules.isLate(at, at + 500, at + 500 + DAY - 1));
		assertTrue(ContractRules.isLate(at, at + 500, at + 500 + DAY));
		// There at the last moment: no more than the three days all the same.
		assertEquals(at + 3L * DAY, ContractRules.until(at, at + 3L * DAY - 100));
	}

	@Test
	void moreOfThemForMorePlayers() {
		assertEquals(3, ContractRules.count(3, 2, 1));
		assertEquals(7, ContractRules.count(3, 2, 3));
		assertEquals(3, ContractRules.count(3, 2, 0));
		assertEquals(1, ContractRules.count(1, 0, 5));
		assertEquals(16, ContractRules.count(8, 4, 10));
	}

	@Test
	void whoIsAskedAlong() {
		assertTrue(ContractRules.isInvited(SHIELD, SHIELD, false, 48));
		assertFalse(ContractRules.isInvited(SHIELD, SHIELD, false, 48.1));
		assertFalse(ContractRules.isInvited(SHIELD, SHIELD, true, 5), "they have one already");
		assertTrue(ContractRules.isInvited(SHIELD, FREE, false, 5));
		assertFalse(ContractRules.isInvited(HYDRA, FREE, false, 5));
		assertFalse(ContractRules.isInvited(HYDRA, SHIELD, false, 5));
		assertFalse(ContractRules.isInvited(SHIELD, HYDRA, false, 5));
	}

	@Test
	void untilWhenOneMayJoin() {
		assertTrue(ContractRules.mayJoin(100, false, 100));
		assertTrue(ContractRules.mayJoin(100, false, 699));
		assertFalse(ContractRules.mayJoin(100, false, 700));
		assertFalse(ContractRules.mayJoin(100, true, 151), "somebody is there already");
	}

	// ------------------------------------------------------------------------------------------------ two sides for one

	@Test
	void onlyTheOtherSideIsCalledToStopIt() {
		assertTrue(ContractRules.isRival(SHIELD, HYDRA, false, true, 300));
		assertTrue(ContractRules.isRival(HYDRA, SHIELD, false, true, 0));
		assertFalse(ContractRules.isRival(SHIELD, HYDRA, false, true, 301), "too far");
		assertFalse(ContractRules.isRival(SHIELD, HYDRA, true, true, 10), "busy");
		assertFalse(ContractRules.isRival(SHIELD, HYDRA, false, false, 10), "players may not fight");
		for (Side side : new Side[]{SHIELD, HYDRA}) {
			assertFalse(ContractRules.isRival(side, side, false, true, 10));
			assertFalse(ContractRules.isRival(side, FREE, false, true, 10), "nobody's are nobody's rivals");
		}
	}

	@Test
	void aDisputedOneIsWorthHalfAsMuchAgain() {
		assertEquals(List.of(180, 360, 600), List.of(ContractRules.experience(120, true, true), ContractRules.experience(240, true, true), ContractRules.experience(400, true, true)));
		assertEquals(6, ContractRules.items(4, true));
		assertEquals(8, ContractRules.items(5, true), "rounded up");
		assertEquals(2, ContractRules.items(1, true));
		assertEquals(0, ContractRules.items(0, true));
		assertEquals(2, ContractRules.trusted(true));
	}

	@Test
	void theOthersKeepAQuarterOfTheExperience() {
		assertEquals(List.of(30, 60, 100), List.of(ContractRules.experience(120, true, false), ContractRules.experience(240, true, false), ContractRules.experience(400, true, false)));
	}

	@Test
	void whenNoRivalCameItIsWorthWhatItSays() {
		assertEquals(120, ContractRules.experience(120, false, true));
		assertEquals(0, ContractRules.experience(120, false, false));
		assertEquals(5, ContractRules.items(5, false));
		assertEquals(1, ContractRules.trusted(false));
	}

	@Test
	void theyBringItFarFromOneAnotherIfTheLandAllows() {
		assertEquals(150, ContractRules.apart(0));
		assertEquals(100, ContractRules.apart(10));
		assertEquals(60, ContractRules.apart(1000));
	}

	/** Saved before there were rivals. */
	@Test
	void anOlderContractHasNoRivals() {
		JobState job = new JobState(ONE, "mcu:shield_samples", 5, 9, new BlockPos(1, 2, 3), true, 1, List.of(new JobState.Member(ONE, "Alex")), List.of(), 2, new CompoundTag(),
				List.of(new JobState.Member(OTHER, "Sam")), 40);
		CompoundTag saved = (CompoundTag) JobState.CODEC.encodeStart(NbtOps.INSTANCE, job).getOrThrow();
		assertEquals(job, JobState.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow());
		saved.remove("rivals");
		saved.remove("disputed");
		JobState older = JobState.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
		assertEquals(List.of(), older.rivals());
		assertEquals(NEVER, older.disputed());
		assertEquals(job.members(), older.members());
	}

	// ------------------------------------------------------------------------------------------------ who fell

	@Test
	void onlyThoseWhoAreThereForItCount() {
		UUID officer = new UUID(9, 1), escort = new UUID(9, 2), help = new UUID(9, 3), stranger = new UUID(9, 4);
		Roster roster = new Roster();
		assertFalse(roster.fell(officer), "before they were there");
		roster.enlist(officer, true, 0);
		roster.enlist(escort, true, 0);
		roster.enlist(help, false, 0);
		assertFalse(roster.fell(stranger));
		assertFalse(roster.fell(help));
		assertEquals(0, roster.fallen());
		assertTrue(roster.fell(officer));
		assertFalse(roster.fell(officer), "once only");
		assertEquals(1, roster.fallen());
		assertEquals(1, roster.left());
		// Given up, then another: nothing of the first is left.
		Roster next = new Roster();
		assertEquals(0, next.fallen());
		assertFalse(next.fell(escort));
	}

	@Test
	void theyAreSavedWithWhereTheyWere() {
		Roster roster = new Roster();
		roster.enlist(ONE, true, 5);
		roster.enlist(OTHER, false, 6);
		roster.enlist(new UUID(3, 3), true, 7);
		roster.fell(new UUID(3, 3));
		roster.seen(ONE, 55);
		roster.seen(new UUID(8, 8), 1);
		Roster again = new Roster(roster.people().stream()
				.map(one -> Roster.Person.CODEC.parse(JsonOps.INSTANCE, Roster.Person.CODEC.encodeStart(JsonOps.INSTANCE, one).getOrThrow()).getOrThrow()).toList(), roster.fallen());
		assertEquals(List.of(new Roster.Person(ONE, true, 55), new Roster.Person(OTHER, false, 6)), again.people());
		assertEquals(1, again.fallen());
		assertEquals(1, again.left());
	}
}
