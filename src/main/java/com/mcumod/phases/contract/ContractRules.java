package com.mcumod.phases.contract;

import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.SideRules;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/** What is offered to whom, how long one has, who may come along. No game class in here. */
public final class ContractRules {

	public static final int DAY = 24000;
	/** Simple, hard, priority: one offer of each a day. */
	public static final int RANKS = 3;
	private static final int[] TRUST = {0, 3, 8}, EXPERIENCE = {120, 240, 400};
	/** Whoever is that close when one accepts is asked along, and has that long to answer. */
	public static final double SHARED = 48;
	public static final int ANSWERS = 600;
	/** Whoever is of the other side and that close is called to stop it; where they bring what they take is at least that far from where the others do, if the land allows. */
	public static final double RIVALS = 300, APART = 150;
	/** How far a place in the wild is from whoever accepts, and from where on one is there. */
	public static final double NEAR = 200, FAR = 500, REACHED = 40;
	/** Ticks to get there, and to be done once there. */
	private static final long TRAVELS = 3L * DAY, LASTS = DAY;
	/** Never more of a kind, however many they are up against. */
	private static final int MOST = 16;
	/** Before the world has an answer: not there yet. */
	public static final long NEVER = -1;
	private static final Map<String, Side> GIVERS = Map.of("nick_fury", Side.SHIELD, "strucker", Side.HYDRA, "zemo", Side.HYDRA, "red_skull", Side.HYDRA);

	private ContractRules() {
	}

	/** For whom that one gives work, nobody's for a name that is not known. */
	public static Side side(String giver) {
		return GIVERS.getOrDefault(giver, Side.FREE);
	}

	/** Whose work is offered to a player: Fury also asks those who are on nobody's side. */
	public static Side worksFor(Side player) {
		return player == Side.HYDRA ? Side.HYDRA : Side.SHIELD;
	}

	/** What a side must think of somebody before it gives them that. */
	public static int trust(int rank) {
		return TRUST[Math.clamp(rank, 0, RANKS - 1)];
	}

	public static boolean isOpen(int rank, int trust) {
		return trust >= trust(rank);
	}

	/** What a contract of that rank should be worth: those of the mod are. */
	public static int experience(int rank) {
		return EXPERIENCE[Math.clamp(rank, 0, RANKS - 1)];
	}

	public static long day(long time) {
		return Math.floorDiv(time, (long) DAY);
	}

	/**
	 * Those of one day, by rank. Each player goes through all of a rank in an order of their own, one a day: the same whenever it is asked, and never
	 * the same two days running where there are two.
	 *
	 * @param ranks every contract of the side, by its id
	 */
	public static List<String> offers(Map<String, Integer> ranks, long seed, UUID player, long day) {
		return offers(ranks, seed, player, day, id -> true);
	}

	/** The same without those that cannot be had where the player is: the one after it comes instead. */
	public static List<String> offers(Map<String, Integer> ranks, long seed, UUID player, long day, Predicate<String> mayBe) {
		List<String> all = new ArrayList<>();
		for (int rank = 0; rank < RANKS; rank++) {
			int wanted = rank;
			List<String> pool = ranks.entrySet().stream().filter(one -> one.getValue() == wanted).map(Map.Entry::getKey)
					.sorted(Comparator.comparingLong((String id) -> shuffle(seed, player, id)).thenComparing(Comparator.naturalOrder())).toList();
			for (int i = 0; i < pool.size(); i++) {
				String one = pool.get((int) Math.floorMod(day + i, (long) pool.size()));
				if (!mayBe.test(one)) continue;
				all.add(one);
				break;
			}
		}
		return all;
	}

	private static long shuffle(long seed, UUID player, String id) {
		return mix(mix(mix(seed ^ player.getMostSignificantBits()) ^ player.getLeastSignificantBits()) ^ id.hashCode());
	}

	/** Two numbers that look alike give two that do not (SplitMix64). */
	private static long mix(long x) {
		x += 0x9E3779B97F4A7C15L;
		x = (x ^ x >>> 30) * 0xBF58476D1CE4E5B9L;
		x = (x ^ x >>> 27) * 0x94D049BB133111EBL;
		return x ^ x >>> 31;
	}

	// ------------------------------------------------------------------------------------------------ one that goes on

	/** Until when. @param arrived {@link #NEVER} for those on their way */
	public static long until(long accepted, long arrived) {
		long there = accepted + TRAVELS;
		return arrived == NEVER ? there : Math.min(there, arrived + LASTS);
	}

	public static boolean isLate(long accepted, long arrived, long now) {
		return now >= until(accepted, arrived);
	}

	/** How many of their side come along with those it trusts most: one agent is worth two soldiers. */
	public static int helpers(Side side) {
		return side == Side.HYDRA ? 2 : 1;
	}

	/** How many of a kind are met. @param each for every player beyond the first */
	public static int count(int count, int each, int players) {
		return Math.min(MOST, count + each * (Math.max(1, players) - 1));
	}

	/** Who is asked along. Those on nobody's side only by S.H.I.E.L.D., and they are told what they say yes to. */
	public static boolean isInvited(Side contract, Side player, boolean busy, double distance) {
		return !busy && distance <= SHARED && maySide(contract, player);
	}

	/** Whether somebody of that side may take it, if need be by joining. */
	public static boolean maySide(Side contract, Side player) {
		return player == contract || player == Side.FREE && contract == Side.SHIELD;
	}

	/** Who is called to stop it: the other side, never those on nobody's. @param mayFight whether the server lets the two hurt each other */
	public static boolean isRival(Side contract, Side player, boolean busy, boolean mayFight, double distance) {
		return !busy && mayFight && distance <= RIVALS && SideRules.areFoes(contract, player);
	}

	/** How far from one another the two sides bring what they take: less and less, where there is nothing better. @param looked how many times in vain */
	public static double apart(int looked) {
		return Math.max(60, APART - 5 * looked);
	}

	// ------------------------------------------------------------------------------------------------ what it is worth

	/** @param disputed whether somebody of the other side really came @param won for those who did it, the others otherwise */
	public static int experience(int worth, boolean disputed, boolean won) {
		if (!disputed) return won ? worth : 0;
		return won ? worth * 3 / 2 : worth / 4;
	}

	/** Of one kind, for those who did it. */
	public static int items(int count, boolean disputed) {
		return disputed ? Math.ceilDiv(count * 3, 2) : count;
	}

	/** For those who did it: the others lose none. */
	public static int trusted(boolean disputed) {
		return disputed ? 2 : 1;
	}

	// ------------------------------------------------------------------------------------------------ joining it

	/** Until somebody is there, and within half a minute. */
	public static boolean mayJoin(long asked, boolean reached, long now) {
		return !reached && now >= asked && now - asked < ANSWERS;
	}
}
