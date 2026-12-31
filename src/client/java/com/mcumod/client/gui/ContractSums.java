package com.mcumod.client.gui;

import com.mcumod.phases.contract.ContractRules;
import com.mcumod.phases.contract.ContractView;
import java.util.ArrayList;
import java.util.List;

/** What the contracts page works out of what it was told: what there is to choose from, how long is left. Nothing of the screen in here. */
public final class ContractSums {

	/** In the order they are shown. */
	public enum Kind {
		INVITATION, CURRENT, OFFER
	}

	/** One row. @param open false for an offer that takes more trust */
	public record Choice(Kind kind, String contract, boolean open) {
		boolean isSame(Choice other) {
			return other != null && kind == other.kind && contract.equals(other.contract);
		}
	}

	private ContractSums() {
	}

	public static List<Choice> choices(ContractView view) {
		List<Choice> all = new ArrayList<>();
		view.invitation().ifPresent(one -> all.add(new Choice(Kind.INVITATION, one.contract(), true)));
		view.current().ifPresent(one -> all.add(new Choice(Kind.CURRENT, one.contract(), true)));
		for (ContractView.Offer offer : view.offers()) all.add(new Choice(Kind.OFFER, offer.contract(), offer.open()));
		return all;
	}

	/** The one that was wanted while it is there, else what matters most: null when there is nothing at all. */
	public static Choice chosen(List<Choice> all, Choice wanted) {
		for (Choice one : all) if (one.isSame(wanted)) return one;
		for (Choice one : all) if (one.open()) return one; // the invitation and the one under way come first, and are
		return all.isEmpty() ? null : all.getFirst();
	}

	/** Whether the journal opens on the contracts. */
	public static boolean isPressing(ContractView view) {
		return view.invitation().isPresent() || view.current().isPresent();
	}

	/** Whole minutes left: 0 within the last one. */
	public static int minutes(long until, long now) {
		return (int) (Math.max(0, until - now) / 1200);
	}

	/** Seconds left: 0 only once it is over. */
	public static int seconds(long until, long now) {
		return (int) Math.ceilDiv(Math.max(0, until - now), 20L);
	}

	/** How far from one rank to the next, from 0 to 1: full once they are all open. */
	public static float progress(int trust) {
		for (int rank = 1; rank < ContractRules.RANKS; rank++) {
			int from = ContractRules.trust(rank - 1), to = ContractRules.trust(rank);
			if (trust < to) return Math.max(0, trust - from) / (float) (to - from);
		}
		return 1;
	}
}
