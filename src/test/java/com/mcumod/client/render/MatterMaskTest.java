package com.mcumod.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** The two masks of the nanites, on the real pictures. A pixel is drawn where the opacity of the colour is not less than that of the mask. */
class MatterMaskTest {

	private static final String[] SUITS = {"mark50", "mark85"};

	private static BufferedImage picture(String name) throws IOException {
		try (InputStream in = MatterMaskTest.class.getResourceAsStream("/assets/mcu/textures/entity/suit/" + name + ".png")) {
			assertNotNull(in, name);
			return ImageIO.read(in);
		}
	}

	private static int opacity(BufferedImage image, int x, int y) {
		return image.getRGB(x, y) >>> 24;
	}

	private static boolean draws(float wave, int mask) {
		return MatterMask.reach(wave) >>> 24 >= mask;
	}

	@Test
	void theMasksGoTogether() throws IOException {
		for (String suit : SUITS) {
			BufferedImage wave = picture(suit + "_mask"), holes = picture(suit + "_holes"), lights = picture(suit + "_emissive");
			assertEquals(wave.getWidth(), holes.getWidth());
			assertEquals(wave.getHeight(), holes.getHeight());
			assertEquals(0, lights.getWidth() % holes.getWidth());
			assertEquals(lights.getWidth() / holes.getWidth(), lights.getHeight() / holes.getHeight());
			for (int y = 0; y < wave.getHeight(); y++) {
				for (int x = 0; x < wave.getWidth(); x++) {
					assertEquals(opacity(wave, x, y) == 0, opacity(holes, x, y) == 0, suit + " " + x + " " + y);
					assertTrue(opacity(wave, x, y) <= MatterMask.LAST && opacity(holes, x, y) <= MatterMask.LAST);
					assertTrue(opacity(holes, x, y) == 0 || opacity(holes, x, y) >= MatterMask.FIRST);
				}
			}
		}
	}

	/** What is covered is what was asked for, and more of it never opens a hole. */
	@Test
	void asManyPixelsAsAsked() throws IOException {
		for (String suit : SUITS) {
			BufferedImage wave = picture(suit + "_mask"), holes = picture(suit + "_holes");
			int before = -1;
			for (int level = 0; level <= MatterMask.LEVELS; level++) {
				int drawn = 0, all = 0;
				for (int y = 0; y < wave.getHeight(); y++) {
					for (int x = 0; x < wave.getWidth(); x++) {
						int rank = opacity(holes, x, y);
						if (rank == 0) continue;
						all++;
						boolean shown = draws(1f, MatterMask.both(opacity(wave, x, y), rank, level));
						if (shown) drawn++;
						assertEquals(!MatterMask.isBare(rank, level), shown);
						if (level > 0 && !MatterMask.isBare(rank, level - 1)) assertTrue(shown);
					}
				}
				assertEquals(level / (float) MatterMask.LEVELS, drawn / (float) all, 0.01f, suit + " at " + level);
				assertTrue(drawn >= before);
				before = drawn;
			}
			assertTrue(before > 0);
		}
	}

	@Test
	void aWaveStillRunsOverWhatIsLeft() {
		assertTrue(draws(0.5f, MatterMask.both(100, 50, 16)));
		assertTrue(!draws(0.5f, MatterMask.both(200, 50, 16)), "not there yet");
		assertTrue(!draws(1f, MatterMask.both(100, 200, 16)), "a hole for good");
		assertTrue(!draws(0f, MatterMask.both(2, 2, 32)), "nothing has come out");
	}

	@Test
	void onlyAllOfItIsWhole() {
		assertEquals(MatterMask.LEVELS, MatterMask.level(1f));
		assertEquals(MatterMask.LEVELS - 1, MatterMask.level(0.9999f));
		assertEquals(0, MatterMask.level(0f));
	}

	@Test
	void whatCrawlsNeverHidesTheHoles() {
		boolean moves = false;
		for (int level = 0; level <= MatterMask.LEVELS; level++) {
			for (float ticks = 0; ticks < 40; ticks += 0.25f) {
				int crawling = MatterMask.crawling(level, ticks, 0.45f);
				assertTrue(crawling >= level && crawling <= level + 3);
				assertTrue(level == MatterMask.LEVELS ? crawling == level : crawling < MatterMask.LEVELS, "at " + level);
				moves |= crawling != MatterMask.crawling(level, 0, 0.45f);
			}
		}
		assertTrue(moves);
	}

	/** The chest is the last to be bare around the reactor: that is where they live. */
	@Test
	void theyStayAroundTheReactor() throws IOException {
		// Front of the first box of the chest of each suit: 8 units wide, from u + 4 and v + 4.
		com.google.gson.JsonObject[] models = new com.google.gson.JsonObject[SUITS.length];
		for (int i = 0; i < SUITS.length; i++) {
			try (InputStream in = MatterMaskTest.class.getResourceAsStream("/assets/mcu/suit_models/" + SUITS[i] + ".json")) {
				models[i] = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in)).getAsJsonObject();
			}
			var box = models[i].getAsJsonObject("slots").getAsJsonObject("chest").getAsJsonArray("body").get(0).getAsJsonObject();
			int u = box.getAsJsonArray("uv").get(0).getAsInt(), v = box.getAsJsonArray("uv").get(1).getAsInt();
			assertEquals(8, box.getAsJsonArray("size").get(0).getAsInt());
			BufferedImage holes = picture(SUITS[i] + "_holes");
			int level = MatterMask.level(0.25f), kept = 0, all = 0;
			for (int y = 5; y < 9; y++) for (int x = 6; x < 10; x++) {
				all++;
				if (!MatterMask.isBare(opacity(holes, (u + 4) * 2 + x, (v + 4) * 2 + y), level)) kept++;
			}
			assertTrue(kept >= all * 0.8, SUITS[i] + ": " + kept + " of " + all);
		}
	}
}
