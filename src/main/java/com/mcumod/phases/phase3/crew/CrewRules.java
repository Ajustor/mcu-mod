package com.mcumod.phases.phase3.crew;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Who may be of a crew, what they ask for before, and where they were told to be. Nothing of the game here. */
public final class CrewRules {

	/** Worlds to have seen for the pilot, and outlaws for the bruiser. */
	public static final int WORLDS = 3, HUNTS = 2;

	public enum Member {
		PILOT, MECHANIC, BRUISER, HEALER;

		public final String id = name().toLowerCase(Locale.ROOT);

		private int bit() {
			return 1 << ordinal();
		}
	}

	public enum Order {
		/** At the tavern of Knowhere, where whoever fell is found again as well. */
		PORT,
		/** At one's side, and aboard. */
		WITH,
		/** In one place, whatever comes. */
		GUARD
	}

	/** @param world with {@code pos}, the place to guard; nothing otherwise */
	public record Post(int order, String world, long pos) {
		static final Post PORT = new Post(0, "", 0);
		private static final Codec<Post> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.intRange(0, Order.values().length - 1).fieldOf("order").forGetter(Post::order),
				Codec.STRING.fieldOf("world").forGetter(Post::world), Codec.LONG.fieldOf("pos").forGetter(Post::pos)).apply(i, Post::new));
	}

	/**
	 * The crew of one captain.
	 *
	 * @param asked  those who have said what they want, a bit each; {@code joined} those who have had it
	 * @param worlds seen since the pilot asked, a bit each; {@code hunts} bounties paid since the bruiser did
	 * @param posts  one each, in the order of {@link Member}
	 */
	public record Book(int asked, int joined, int worlds, int hunts, List<Post> posts) {
		public static final Book NEW = new Book(0, 0, 0, 0, List.of(Post.PORT, Post.PORT, Post.PORT, Post.PORT));
		public static final Codec<Book> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("asked").forGetter(Book::asked), Codec.INT.fieldOf("joined").forGetter(Book::joined),
				Codec.INT.fieldOf("worlds").forGetter(Book::worlds), Codec.INT.fieldOf("hunts").forGetter(Book::hunts),
				Post.CODEC.listOf(Member.values().length, Member.values().length).fieldOf("posts").forGetter(Book::posts)).apply(i, Book::new));

		public boolean isAsked(Member one) {
			return (asked & one.bit()) != 0;
		}

		public boolean has(Member one) {
			return (joined & one.bit()) != 0;
		}

		public int seen() {
			return Integer.bitCount(worlds);
		}

		public Book ask(Member one) {
			return isAsked(one) ? this : new Book(asked | one.bit(), joined, worlds, hunts, posts);
		}

		/** @param world which of the three */
		public Book visit(int world) {
			return !isAsked(Member.PILOT) || (worlds >> world & 1) != 0 ? this : new Book(asked, joined, worlds | 1 << world, hunts, posts);
		}

		public Book hunt() {
			return !isAsked(Member.BRUISER) || hunts >= HUNTS ? this : new Book(asked, joined, worlds, hunts + 1, posts);
		}

		/** Whether what they asked to be done is done. What they asked to be brought is for the game to look for. */
		public boolean isReady(Member one) {
			return isAsked(one) && (one != Member.PILOT || seen() >= WORLDS) && (one != Member.BRUISER || hunts >= HUNTS);
		}

		/** Asked first; whoever joins comes along at once. */
		public Book join(Member one) {
			return !isAsked(one) || has(one) ? this : new Book(asked, joined | one.bit(), worlds, hunts, posts).order(one, Order.WITH, "", 0);
		}

		public Post post(Member one) {
			return posts.get(one.ordinal());
		}

		public Order order(Member one) {
			return Order.values()[post(one).order()];
		}

		public Book order(Member one, Order order, String world, long pos) {
			if (!has(one)) return this;
			List<Post> now = new ArrayList<>(posts);
			now.set(one.ordinal(), order == Order.GUARD ? new Post(order.ordinal(), world, pos) : new Post(order.ordinal(), "", 0));
			return new Book(asked, joined, worlds, hunts, List.copyOf(now));
		}
	}

	private CrewRules() {
	}
}
