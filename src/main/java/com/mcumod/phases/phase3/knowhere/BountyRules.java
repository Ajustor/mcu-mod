package com.mcumod.phases.phase3.knowhere;

import com.mcumod.phases.phase3.space.Planet;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Who is wanted today, for how much, and what a hunter has taken on. Only numbers: no game here. */
public final class BountyRules {

	public static final int A_DAY = 3, NAMES = 12, CRIMES = 8;
	static final List<Planet> PLANETS = List.of(Planet.VORMIR, Planet.TITAN, Planet.MORAG);
	private static final int[] REWARD = {24, 48, 96}, HEALTH = {60, 110, 180}, HENCHMEN = {0, 2, 3};
	private static final float[] SHOT = {5, 6.5f, 8};

	/** @param tier how dangerous, from 0, @param look which {@link FolkLook#outlaw} */
	public record Notice(int tier, Planet planet, int name, int crime, int look) {
	}

	/**
	 * What a hunter has in hand.
	 *
	 * @param done  those paid for on that day, a bit each
	 * @param taken the day of the notice taken on, -1 for none; {@code which} of that day, and whether they fell
	 */
	public record Book(long day, int done, long taken, int which, boolean slain) {
		public static final Book NEW = new Book(0, 0, -1, 0, false);
		public static final Codec<Book> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.LONG.fieldOf("day").forGetter(Book::day), Codec.INT.fieldOf("done").forGetter(Book::done),
				Codec.LONG.fieldOf("taken").forGetter(Book::taken), Codec.intRange(0, A_DAY - 1).fieldOf("which").forGetter(Book::which), Codec.BOOL.fieldOf("slain").forGetter(Book::slain)).apply(i, Book::new));

		public boolean busy() {
			return taken >= 0;
		}

		public boolean hunts(long day, int which) {
			return taken == day && this.which == which;
		}

		public boolean isDone(long day, int which) {
			return this.day == day && (done >> which & 1) != 0;
		}

		/** The same book when that cannot be. */
		public Book take(long today, int which) {
			return busy() || which < 0 || which >= A_DAY || isDone(today, which) ? this : new Book(day, done, today, which, false);
		}

		public Book slay() {
			return busy() && !slain ? new Book(day, done, taken, which, true) : this;
		}

		public Book abandon() {
			return busy() ? new Book(day, done, -1, 0, false) : this;
		}

		/** Paid: the same book when nothing is owed. */
		public Book claim() {
			if (!busy() || !slain) return this;
			return new Book(taken, (day == taken ? done : 0) | 1 << which, -1, 0, false);
		}
	}

	private BountyRules() {
	}

	/** Those of that day, the easiest first. */
	public static List<Notice> notices(long seed, long day) {
		Random random = new Random((seed ^ day * 0x9E3779B97F4A7C15L) * 0xBF58476D1CE4E5B9L);
		List<Planet> planets = new ArrayList<>(PLANETS);
		Collections.shuffle(planets, random);
		int name = random.nextInt(NAMES), look = random.nextInt(FolkLook.OUTLAWS);
		List<Notice> notices = new ArrayList<>();
		for (int tier = 0; tier < A_DAY; tier++) notices.add(new Notice(tier, planets.get(tier), (name + tier * 5) % NAMES, random.nextInt(CRIMES), (look + tier) % FolkLook.OUTLAWS));
		return List.copyOf(notices);
	}

	/** In units. */
	public static int reward(int tier) {
		return REWARD[tier];
	}

	static float health(int tier) {
		return HEALTH[tier];
	}

	static int henchmen(int tier) {
		return HENCHMEN[tier];
	}

	static float shot(int tier) {
		return SHOT[tier];
	}
}
