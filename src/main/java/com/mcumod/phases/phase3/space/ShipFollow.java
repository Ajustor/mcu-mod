package com.mcumod.phases.phase3.space;

import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.world.phys.Vec3;

/**
 * Client: how a ship moves for whoever is aboard and does not fly it, from what the server says of it. Word of it comes at every tick on a good line; when it is
 * late, the game would have the ship stop, then leap after what it missed. Here it goes on at its pace for a while, and comes back to its place little by little.
 */
final class ShipFollow {

	/** Ticks over which its pace is taken: words that come several at once say nothing of it one by one. */
	private static final int WINDOW = 10;
	/** The share of a new pace that it takes on at each tick, and of its pace that it adds to catch up: seen from space, half as much again is a leap. */
	private static final double GENTLE = 0.3, CATCHING_UP = 0.15;
	/** Ticks it stays behind the last word, as the game has everybody do: a word a little late is not missed. */
	private static final int LAG = 2;
	/** Ticks without a word during which it goes on at its pace: a silence of a bad line. After that it slows down over as many again, as nobody may be flying it any more. */
	static final int SILENCE = 6;
	/** Further than this it has been sent somewhere else. */
	static final double ELSEWHERE = 64;

	/** Where the server had it, at each of the last ticks. */
	private final Deque<Vec3> words = new ArrayDeque<>();
	private Vec3 pace = Vec3.ZERO;
	private int silent;

	/** Blocks a tick, as the server has it. */
	Vec3 pace() {
		return pace;
	}

	/** @param pace the one it is known to have, until words tell better */
	void startOver(Vec3 pace) {
		words.clear();
		silent = 0;
		this.pace = pace;
	}

	/**
	 * Once a tick.
	 *
	 * @param at   where it is shown
	 * @param word where the server last said that it is
	 * @return where it is shown next
	 */
	Vec3 next(Vec3 at, Vec3 word) {
		silent = word.equals(words.peekLast()) ? silent + 1 : 0;
		// As if it had always gone at the pace it is known to have: on arriving, the server holds it until the pilot is there, then puts it further on at once.
		if (words.isEmpty()) for (int i = WINDOW; i > 0; i--) words.addLast(word.subtract(pace.scale(i)));
		words.addLast(word);
		if (words.size() > WINDOW + 1) words.removeFirst();
		// While nothing comes, it is not known to be slower. A word after a silence stands for all of those that were missed.
		if (silent == 0) pace = pace.lerp(word.subtract(words.getFirst()).scale(1.0 / WINDOW), GENTLE);
		boolean rests = silent > 2 * SILENCE;
		if (rests) pace = Vec3.ZERO;
		double speed = pace.length(), gone = 0;
		for (int i = 1; i <= silent; i++) gone += going(i);
		Vec3 step = pace.scale(going(silent)), place = rests ? word : word.add(pace.scale(gone - LAG));
		Vec3 off = place.subtract(at).subtract(step);
		double far = off.length(), most = Math.max(speed * CATCHING_UP, Math.max(0.1, far / 20));
		if (far < 1e-3) return at.add(step).add(off);
		return at.add(step).add(off.scale(Math.min(0.25, most / far)));
	}

	/** The share of its pace that it keeps after so many ticks without a word. */
	private static double going(int silent) {
		return Math.clamp(2 - (double) silent / SILENCE, 0, 1);
	}

	/** Going on without a word: what it does is its own doing. Not so on its way back, where the server has it: nothing may keep it from there. */
	boolean isAlone() {
		return silent > LAG && silent <= 2 * SILENCE;
	}
}
