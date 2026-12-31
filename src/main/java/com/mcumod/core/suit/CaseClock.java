package com.mcumod.core.suit;

import java.util.List;
import java.util.UUID;

/**
 * How far a suitcase is, for whoever looks at somebody it is on, whatever happens to its entity: one's own game loses sight of it when one is
 * sent elsewhere, until the ground there has come, then sees it come back as another one. No Minecraft types, unit-tested.
 *
 * @param <P> a player
 */
public abstract class CaseClock<P> {

	/** Ticks it goes on without the entity, which may come back. */
	private static final int GRACE = 5;
	/** Ticks it may be ahead of the server, rather than go back. */
	private static final int AHEAD = 10;

	private UUID wearer;
	/** When it was lost sight of, or less than 0. */
	private long gone = -1;
	/** The last time there was no ground yet under them, since then. */
	private long lost = -1;
	/** Ticks it is ahead of its entity, which has come back a little behind what was shown without it; less than 0 until that is known. */
	private int ahead = -1;
	/** All of it was shown to its end without its entity, which has come back for the last ticks of it: there is nothing left to show. */
	private boolean shown;
	/** Its entity has come back, as another one: this is over, even if that one is lost sight of too. */
	private boolean followed;

	/** Ticks since it began, as its entity has it: what it was at last once that one is gone. */
	protected abstract float played(float partial);

	protected abstract boolean isStoring();

	/** Its entity is not there any more. */
	protected abstract boolean isGone();

	/** Its entity is in the world of that player. */
	protected abstract boolean isNear(P player);

	/** It is on that player, as its entity has it. */
	protected abstract boolean isWornBy(P player);

	protected abstract UUID id(P player);

	/** Whom it was on when its entity was lost sight of; null as long as it is there. */
	public final UUID left() {
		return gone < 0 ? null : wearer;
	}

	/** There is no ground yet under whoever it is on. */
	public final void isLost(long now) {
		lost = now;
	}

	/** There is nothing more to expect of it. */
	public final boolean isOver(long now) {
		if (!isGone()) return false;
		if (gone < 0) gone = now;
		return isTooLate(now);
	}

	private boolean isTooLate(long now) {
		return Math.abs(now - Math.max(gone, lost)) > GRACE;
	}

	/** The one that began last, of those on that player. */
	public static <P, C extends CaseClock<P>> C of(List<C> all, P player, long now) {
		C last = null;
		for (C one : all) if (((CaseClock<P>) one).isOn(all, player, now) && (last == null || ((CaseClock<P>) one).isAfter(last, now))) last = one;
		return last;
	}

	private boolean isAfter(CaseClock<P> other, long now) {
		return other.gone < 0 == gone < 0 ? ticks(0f, now) < other.ticks(0f, now) : gone < 0;
	}

	private boolean isOn(List<? extends CaseClock<P>> all, P player, long now) {
		if (!isGone() && isNear(player)) {
			if (!isWornBy(player)) return false;
			wearer = id(player);
			gone = lost = -1;
			if (ahead < 0) goesOn(all, now);
		} else {
			if (followed || !id(player).equals(wearer)) return false;
			if (gone < 0) gone = now;
			if (isTooLate(now)) return false;
		}
		return !shown && !isAtItsEnd(now);
	}

	private boolean isAtItsEnd(long now) {
		return ticks(0f, now) - Math.max(0, ahead) >= CaseSequence.LENGTH + CaseSequence.LINGER;
	}

	/** From what was shown of it while its entity was not there. */
	private void goesOn(List<? extends CaseClock<P>> all, long now) {
		ahead = 0;
		for (CaseClock<P> one : all) {
			if (one == this || one.gone < 0 || !wearer.equals(one.wearer) || one.isStoring() != isStoring()) continue;
			int behind = Math.round(one.ticks(0f, now) - ticks(0f, now));
			one.followed = true;
			if (behind <= 0 || behind > AHEAD) continue;
			shown = one.isAtItsEnd(now) && ticks(0f, now) >= CaseSequence.LENGTH;
			ahead = behind;
		}
	}

	/** Ticks since it began, as it is shown. */
	public final float ticks(float partial, long now) {
		return played(partial) + Math.max(0, ahead) + (gone < 0 ? 0f : now - gone);
	}
}
