package com.mcumod.compat.create;

import java.util.Objects;

/**
 * Is at one place of a network at most: whatever has joined has left before it joins elsewhere, and only once. Neither the game nor Create
 * here, unit-tested.
 *
 * @param <S> where it is, compared by value
 * @param <L> what stands for it there
 */
final class Transmitter<S, L> {

	interface Network<S, L> {

		/** @return what is to be given back to {@link #leave} */
		L join(S spot, int strength);

		/** Maybe to the same level as before: said again, in case the network has forgotten that link. */
		void change(S spot, L link, int strength);

		void leave(S spot, L link);
	}

	private final Network<S, L> network;
	private S spot;
	private L link;
	private int strength;

	Transmitter(Network<S, L> network) {
		this.network = network;
	}

	/** Null if it is nowhere. */
	S spot() {
		return spot;
	}

	int strength() {
		return strength;
	}

	/** Gives that from there on. @param to null for nowhere */
	void emit(S to, int much) {
		if (!Objects.equals(to, spot)) leave();
		if (to == null) return;
		strength = much;
		if (spot != null) {
			network.change(spot, link, much);
			return;
		}
		spot = to;
		link = network.join(to, much);
	}

	void leave() {
		if (spot == null) return;
		S from = spot;
		L gone = link;
		spot = null;
		link = null;
		network.leave(from, gone);
	}
}
