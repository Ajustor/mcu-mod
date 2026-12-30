package com.mcumod.phases.side;

import java.util.ArrayDeque;
import java.util.Deque;

/** Who is against whom, and what is forgiven. No game class in here. */
public final class SideRules {

	/** Ticks before one may change again. */
	public static final int DAY = 24000;
	/** That many blows on one's own within that many ticks are no accident. */
	public static final int BLOWS = 3, WITHIN = 200;
	/** How long they hold it against whoever struck: three minutes. */
	public static final int LASTS = 3600;
	/** What the life of one of one's own costs. */
	public static final int LIFE = 2;
	/** What beating a player of the other side is worth, in experience and in trust: once a day for each of them. */
	public static final int DUEL = 60, HONOUR = 1;

	private SideRules() {
	}

	/** Two players. Those on nobody's side are nobody's foes. */
	public static boolean areFoes(Side one, Side other) {
		return one == Side.SHIELD && other == Side.HYDRA || one == Side.HYDRA && other == Side.SHIELD;
	}

	/** @param held whether that side holds something against that player */
	public static boolean areComrades(Side trooper, Side player, boolean held) {
		return trooper != Side.FREE && trooper == player && !held;
	}

	/** On sight. HYDRA whoever is not its own; S.H.I.E.L.D. only those of HYDRA. The others have reasons of their own, not asked here. */
	public static boolean shoots(Side trooper, Side player, boolean held) {
		return switch (trooper) {
			case FREE -> false;
			case SHIELD -> held || player == Side.HYDRA;
			case HYDRA -> held || player != Side.HYDRA;
		};
	}

	/** Once a day. The first time, whenever one likes. */
	public static boolean mayChange(Allegiance now, long time) {
		return time - now.changed() >= DAY;
	}

	/** Trust is earned again from nothing. */
	public static Allegiance join(Side side, long time) {
		return new Allegiance(side, 0, time);
	}

	/** Below zero they are cast out. */
	public static Allegiance trust(Allegiance now, int delta) {
		if (now.side() == Side.FREE) return now;
		int trust = now.trust() + delta;
		return trust < 0 ? new Allegiance(Side.FREE, 0, now.changed()) : new Allegiance(now.side(), trust, now.changed());
	}

	/** The last blows of one player on their own. What hits several at once is one blow. */
	public static final class Blows {
		private final Deque<Long> last = new ArrayDeque<>();

		/** @return whether that was one too many */
		public boolean land(long time) {
			last.removeIf(blow -> time - blow > WITHIN);
			if (last.isEmpty() || last.getLast() != time) last.addLast(time);
			return last.size() >= BLOWS;
		}
	}
}
