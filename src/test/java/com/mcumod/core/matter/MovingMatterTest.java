package com.mcumod.core.matter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

/** A body of four parts, the first of which always keeps a quarter. Nothing here knows what the matter is. */
class MovingMatterTest {

	private static final float[] SIZES = {4, 2, 1, 3}, LEAST = {0.25f, 0, 0, 0}, REST = {1, 1, 1, 1};
	private static final int ALL = 0b1111, TICKS = 8;

	private static float total(float[] cover) {
		float sum = 0;
		for (int i = 0; i < SIZES.length; i++) sum += SIZES[i] * cover[i];
		return sum / 10f;
	}

	private static float[] covers(MovingMatter matter, float partial) {
		float[] all = new float[SIZES.length];
		for (int i = 0; i < all.length; i++) all[i] = matter.cover(i, partial);
		return all;
	}

	@Test
	void allOfItCoversEverythingWhateverIsWanted() {
		for (float[] wanted : new float[][]{REST, {1, 8, 1, 1}, {1, 1, 24, 8}}) {
			for (float cover : MovingMatter.share(SIZES, LEAST, 1f, wanted, ALL)) assertEquals(1f, cover, 0f, "exactly: it is then drawn as it always was");
		}
	}

	@Test
	void atRestAllPartsShareAlike() {
		for (float cover : MovingMatter.share(SIZES, LEAST, 0.6f, REST, ALL)) assertEquals(0.6f, cover, 1e-4f);
	}

	@Test
	void noneIsLostAndNoneIsMade() {
		Random random = new Random(7);
		for (int n = 0; n < 2000; n++) {
			float matter = random.nextFloat();
			float[] wanted = {1 + random.nextInt(9), 1 + random.nextInt(9), 1 + random.nextInt(9), 1 + random.nextInt(9)}, cover = MovingMatter.share(SIZES, LEAST, matter, wanted, ALL);
			assertEquals(matter, total(cover), 1e-4f);
			for (float share : cover) assertTrue(share >= 0f && share <= 1f);
			if (matter >= 0.1f) assertTrue(cover[0] >= 0.25f - 1e-5f, "the first one keeps its quarter");
		}
	}

	@Test
	void thePartsThatServeAreCoveredFirst() {
		float[] cover = MovingMatter.share(SIZES, LEAST, 0.6f, new float[]{1, 8, 1, 1}, ALL);
		assertEquals(1f, cover[1], 1e-4f);
		assertTrue(cover[3] < 0.6f && cover[3] > 0f);
		cover = MovingMatter.share(SIZES, LEAST, 0.3f, new float[]{1, 8, 1, 24}, ALL);
		assertTrue(cover[3] > cover[1] && cover[1] > cover[2], "the most wanted one has the most of it");
		cover = MovingMatter.share(SIZES, LEAST, 0.05f, new float[]{1, 8, 1, 1}, ALL);
		assertEquals(0.05f, total(cover), 1e-4f);
		assertEquals(0f, cover[1], "nothing to spare for anything but what is never bare");
	}

	@Test
	void whatIsNotThereTakesNone() {
		float[] cover = MovingMatter.share(SIZES, LEAST, 0.5f, new float[]{1, 1, 1, 8}, 0b0111);
		assertEquals(0.5f, (4 * cover[0] + 2 * cover[1] + cover[2]) / 7f, 1e-4f);
		assertEquals(0.5f, cover[0], 1e-4f);
	}

	@Test
	void itFlowsInAQuarterToHalfASecond() {
		MovingMatter matter = new MovingMatter(SIZES, LEAST, TICKS);
		matter.tick(0.5f, REST, ALL);
		for (float cover : covers(matter, 0f)) assertEquals(0.5f, cover, 1e-4f, "at once for whoever comes into sight");
		float[] legs = {1, 1, 1, 8}, to = MovingMatter.share(SIZES, LEAST, 0.5f, legs, ALL);
		int ticks = 0;
		float was = 0.5f;
		while (matter.cover(3, 1f) != to[3]) {
			matter.tick(0.5f, legs, ALL);
			ticks++;
			assertEquals(0.5f, total(covers(matter, 1f)), 1e-4f, "none of it is lost on the way");
			assertEquals(0.5f, total(covers(matter, 0.3f)), 1e-4f);
			assertEquals(was, matter.cover(3, 0f), 1e-6f, "from where it was");
			assertTrue(matter.cover(3, 1f) - was < 0.15f, "it flows, it does not jump");
			was = matter.cover(3, 1f);
			assertTrue(ticks <= 10);
		}
		assertTrue(ticks >= 5, "in " + ticks);
	}

	@Test
	void mendedItIsExactlyWhole() {
		MovingMatter matter = new MovingMatter(SIZES, LEAST, TICKS);
		for (int i = 0; i <= 100; i++) matter.tick(0.5f + 0.005f * i, REST, ALL);
		for (int i = 0; i < 2; i++) matter.tick(1f, REST, ALL);
		for (float cover : covers(matter, 0.37f)) assertEquals(1f, cover, 0f);
	}

	/** What is seen of it along the edges: only while some comes or goes, less and less afterwards, and then nothing at all. */
	@Test
	void itOnlyStirsWhileItFlows() {
		MovingMatter matter = new MovingMatter(SIZES, LEAST, TICKS);
		float[] legs = {1, 1, 1, 8};
		for (int i = 0; i < 40; i++) {
			matter.tick(0.4f + 0.01f * i / 2, REST, ALL); // mended little by little
			for (int part = 0; part < SIZES.length; part++) assertTrue(matter.stirs(part, 0.5f) == 0f && !matter.gathers(part), "still, whatever comes back meanwhile");
		}
		for (int i = 0; i < TICKS; i++) {
			matter.tick(0.6f, legs, ALL);
			assertEquals(1f, matter.stirs(3, 1f));
			assertEquals(1f, matter.stirs(1, 1f), "where they leave from too");
			assertTrue(matter.gathers(3) && !matter.gathers(1));
		}
		float before = 1f;
		for (int i = 0; i <= MovingMatter.SETTLES; i++) {
			matter.tick(0.6f, legs, ALL);
			assertTrue(matter.stirs(3, 1f) < before || before == 0f);
			assertTrue(!matter.gathers(3));
			before = matter.stirs(3, 1f);
		}
		assertEquals(0f, matter.stirs(3, 0f), 0f, "exactly");
		matter.stir(2);
		assertTrue(matter.stirs(2, 1f) == 1f && matter.stirs(1, 1f) == 0f);
	}

	@Test
	void aSituationThatHesitatesMovesNothing() {
		Needs needs = new Needs(new int[]{2, 0}, new int[]{10, 10});
		int changes = 0, before = 0;
		for (int tick = 0; tick < 200; tick++) {
			int now = needs.tick(tick % 2); // the first one, every other tick
			if (now != before) changes++;
			before = now;
		}
		assertEquals(0, changes, "too short to count");
		for (int tick = 0; tick < 200; tick++) {
			int now = needs.tick(tick % 6 < 4 ? 1 : 0);
			if (now != before) changes++;
			before = now;
		}
		assertEquals(1, changes, "once there, it stays through the gaps");
	}

	@Test
	void aSituationBeginsAndEndsInTime() {
		Needs needs = new Needs(new int[]{2, 0}, new int[]{10, 3});
		assertEquals(0b10, needs.tick(0b11), "the second one at once");
		assertEquals(0b10, needs.tick(0b11));
		assertEquals(0b11, needs.tick(0b11));
		for (int i = 0; i < 3; i++) assertEquals(0b11, needs.tick(0));
		assertEquals(0b01, needs.tick(0));
		for (int i = 0; i < 6; i++) assertEquals(0b01, needs.tick(0));
		assertEquals(0, needs.tick(0));
	}
}
