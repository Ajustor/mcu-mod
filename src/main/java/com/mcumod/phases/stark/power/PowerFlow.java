package com.mcumod.phases.stark.power;

import java.util.List;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;

/** Shares what is pushed into it at once, up to so much a tick. It keeps nothing. */
public final class PowerFlow<P> extends SnapshotParticipant<Long> {

	/** A machine that may want some. */
	public interface Taker<P> {

		P where();

		/** @return what it took */
		long take(long most, TransactionContext transaction);
	}

	private final long limit;
	private final List<? extends Taker<P>> takers;
	private int tick = Integer.MIN_VALUE;
	/** Already gone through during that tick. */
	private long moved;
	/** Sharing: what comes back meanwhile, through a machine or somebody else's cable, is refused. */
	private boolean busy;

	public PowerFlow(long limit, List<? extends Taker<P>> takers) {
		this.limit = limit;
		this.takers = takers;
	}

	/** It replaces that one, whose limit still holds for the current tick. */
	void follow(PowerFlow<P> before) {
		if (before.tick < tick) return;
		moved = before.tick > tick ? before.moved : Math.max(moved, before.moved);
		tick = before.tick;
	}

	/**
	 * @param from who pushes, and gets nothing back; null if unknown
	 * @param now  the current tick
	 * @return what the others took
	 */
	public long insert(long most, P from, int now, TransactionContext transaction) {
		if (busy) return 0;
		if (now != tick) {
			tick = now;
			moved = 0;
		}
		long offered = Math.min(most, limit - moved);
		if (offered <= 0) return 0;
		busy = true;
		try {
			long given = share(takers, offered, from, now, transaction);
			if (given > 0) {
				updateSnapshots(transaction);
				moved += given;
			}
			return given;
		} finally {
			busy = false;
		}
	}

	/**
	 * Asks everyone what they would take, then gives each a fair part.
	 *
	 * @param turn who comes first when it does not divide evenly
	 */
	public static <P> long share(List<? extends Taker<P>> takers, long amount, P from, int turn, TransactionContext transaction) {
		long[] wants = new long[takers.size()];
		for (int i = 0; i < wants.length; i++) {
			if (takers.get(i).where().equals(from)) continue;
			try (Transaction trial = transaction.openNested()) { // never committed
				wants[i] = takers.get(i).take(amount, trial);
			}
		}
		long[] parts = split(amount, wants, turn);
		long given = 0;
		for (int i = 0; i < parts.length; i++) if (parts[i] > 0) given += takers.get(i).take(parts[i], transaction);
		return given;
	}

	/** Equal parts, but for those who want less: what they leave goes to the others. */
	static long[] split(long amount, long[] wants, int turn) {
		long[] parts = new long[wants.length];
		while (amount > 0) {
			int hungry = 0;
			for (int i = 0; i < wants.length; i++) if (parts[i] < wants[i]) hungry++;
			if (hungry == 0) break;
			long each = Math.max(1, amount / hungry);
			for (int k = 0; k < wants.length && amount > 0; k++) {
				int i = Math.floorMod(turn + k, wants.length);
				long more = Math.min(each, wants[i] - parts[i]);
				parts[i] += more;
				amount -= more;
			}
		}
		return parts;
	}

	@Override
	protected Long createSnapshot() {
		return moved;
	}

	@Override
	protected void readSnapshot(Long snapshot) {
		moved = snapshot;
	}
}
