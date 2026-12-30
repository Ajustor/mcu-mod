package com.mcumod.phases.combo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.combo.GivenBack.Feed;
import com.mcumod.phases.phase3.ability.PantherAbilities;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GivenBackTest {

	private static final UUID STEVE = new UUID(0, 1), TONY = new UUID(0, 2);

	@Test
	void oneFriendAtATimeThenNoneForAWhile() {
		Feed feed = Feed.taking(null, STEVE, 100);
		assertEquals(new Feed(STEVE, 100, 0), feed);
		assertEquals(feed, Feed.taking(feed, STEVE, 160), "as long as the combo waits for him");
		assertNull(Feed.taking(feed, TONY, 110), "another one is hurting him, or nothing");
		assertNull(Feed.taking(feed, STEVE, 161));
		assertNull(Feed.taking(feed, TONY, 499));
		assertEquals(new Feed(TONY, 500, 0), Feed.taking(feed, TONY, 500));
	}

	/** Striking him again and again is worth less than a fight: a third of the suit, however many blows. */
	@Test
	void neverMoreThanAThirdOfTheSuit() {
		assertTrue(GivenBack.MOST * 3 <= PantherAbilities.KINETIC.max() + 1e-3);
		Feed feed = new Feed(STEVE, 0, 0);
		assertEquals(GivenBack.MOST, feed.room(), 1e-6);
		assertEquals(0, new Feed(STEVE, 0, GivenBack.MOST).room(), 1e-6);
		assertEquals(0, new Feed(STEVE, 0, GivenBack.MOST + 1).room(), 1e-6);
	}
}
