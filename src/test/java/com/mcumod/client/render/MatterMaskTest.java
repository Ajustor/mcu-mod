package com.mcumod.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** The holes of the nanites, on the real pictures. A pixel is drawn where the opacity of the colour is not less than that of the mask. */
class MatterMaskTest {

	private static final String[] SUITS = {"mark50", "mark85"};
	/** Texels of a unit of the models, in the masks. */
	private static final int FINE = 4;

	private static BufferedImage picture(String name) throws IOException {
		try (InputStream in = MatterMaskTest.class.getResourceAsStream("/assets/mcu/textures/entity/suit/" + name + ".png")) {
			assertNotNull(in, name);
			return ImageIO.read(in);
		}
	}

	private static int opacity(BufferedImage image, int x, int y) {
		return image.getRGB(x, y) >>> 24;
	}

	private static boolean draws(int colour, int mask) {
		return colour >>> 24 >= mask;
	}

	/** One face of the shape of a limb, in the masks. @param face 0 right, 1 front, 2 left, 3 back */
	private record Face(String limb, int face, int u, int v, int width, int height) {
	}

	/** Those of all the limbs, each of the left ones for itself. */
	private static List<Face> faces(String suit) throws IOException {
		List<Face> faces = new ArrayList<>();
		try (InputStream in = MatterMaskTest.class.getResourceAsStream("/assets/mcu/suit_models/" + suit + ".json")) {
			JsonObject model = JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject(), slots = model.getAsJsonObject("slots");
			int below = model.getAsJsonArray("texture_size").get(1).getAsInt();
			for (String slot : slots.keySet()) {
				for (String part : slots.getAsJsonObject(slot).keySet()) {
					JsonObject limb = slots.getAsJsonObject(slot).getAsJsonArray(part).get(0).getAsJsonObject();
					JsonArray uv = limb.getAsJsonArray("uv"), size = limb.getAsJsonArray("size");
					int w = size.get(0).getAsInt(), h = size.get(1).getAsInt(), d = size.get(2).getAsInt(), u = uv.get(0).getAsInt(), v = uv.get(1).getAsInt() + d;
					for (int side = 0; side < (part.equals("arm") || part.equals("leg") ? 2 : 1); side++) {
						String name = (side == 1 ? "left " : "") + (part.equals("body") && slot.equals("legs") ? "waist" : part);
						int[] at = {0, d, d + w, d + w + d}, wide = {d, w, d, w};
						for (int i = 0; i < 4; i++) faces.add(new Face(name, i, (u + at[i]) * FINE, (v + side * below) * FINE, wide[i] * FINE, h * FINE));
					}
				}
			}
		}
		return faces;
	}

	/** Of the pixels of those faces that are ever covered, how many have that much of the second mask or less. */
	private static float share(BufferedImage holes, List<Face> faces, float cover) {
		int all = 0, shown = 0;
		for (Face face : faces) {
			for (int y = face.v; y < face.v + face.height; y++) {
				for (int x = face.u; x < face.u + face.width; x++) {
					int rank = opacity(holes, x, y);
					if (rank == MatterMask.NEVER) continue;
					all++;
					if (MatterMask.covers(rank, cover)) shown++;
				}
			}
		}
		return shown / (float) all;
	}

	private static List<Face> of(List<Face> faces, String limb) {
		return faces.stream().filter(face -> face.limb.equals(limb)).toList();
	}

	@Test
	void thePicturesGoTogether() throws IOException {
		for (String suit : SUITS) {
			BufferedImage body = picture(suit), holes = picture(suit + "_holes"), rim = picture(suit + "_rim"), under = picture(suit + "_circuits"), lit = picture(suit + "_circuits_lit"), wave = picture(suit + "_mask");
			assertEquals(body.getWidth(), holes.getWidth());
			assertEquals(body.getHeight() * 2, holes.getHeight(), "the left limbs have their own");
			assertEquals(0, holes.getWidth() % wave.getWidth());
			for (BufferedImage other : new BufferedImage[]{rim, under, lit}) assertTrue(other.getWidth() == holes.getWidth() && other.getHeight() == holes.getHeight());
			for (int y = 0; y < holes.getHeight(); y++) {
				for (int x = 0; x < holes.getWidth(); x++) {
					int rank = opacity(holes, x, y);
					assertTrue(rank == 0 || rank == MatterMask.NEVER || rank >= MatterMask.FIRST && rank <= MatterMask.LAST);
					if (rank == 0) continue;
					assertEquals(rank == MatterMask.NEVER, opacity(body, x, y % body.getHeight()) == 0, suit + ": nothing where the suit has nothing, " + x + " " + y);
					assertTrue(opacity(rim, x, y) <= rank && opacity(rim, x, y) > 0, "the edge is around what covers");
					if (opacity(under, x, y) != 0) assertTrue(rank != MatterMask.NEVER);
					if (opacity(lit, x, y) != 0) assertEquals(under.getRGB(x, y), lit.getRGB(x, y));
				}
			}
			for (Face face : faces(suit)) for (int x = face.u; x < face.u + face.width; x++) for (int y = face.v; y < face.v + face.height; y++) {
				assertEquals(opacity(holes, x, y) == MatterMask.NEVER, opacity(under, x, y) == 0, "something is seen under all of a limb");
			}
		}
	}

	/** What is covered is what was asked for, on the limb itself: plates go with what they stand on. */
	@Test
	void asMuchAsAsked() throws IOException {
		for (String suit : SUITS) {
			BufferedImage holes = picture(suit + "_holes");
			List<Face> all = faces(suit);
			for (String limb : new String[]{"head", "body", "arm", "left arm"}) {
				float before = -1;
				for (int step = 0; step <= 32; step++) {
					float cover = step / 32f, shown = share(holes, of(all, limb), cover);
					assertEquals(cover, shown, 0.01f, suit + " " + limb);
					assertTrue(shown >= before, "more of it never opens a hole");
					before = shown;
				}
			}
			// The legs and the boots are one limb, in two pictures.
			for (String limb : new String[]{"leg", "left leg"}) for (int step = 0; step <= 8; step++) assertEquals(step / 8f, share(holes, of(all, limb), step / 8f), 0.03f, suit + " " + limb);
		}
	}

	@Test
	void threeDepths() {
		for (float cover = 0; cover <= 1f; cover += 0.01f) {
			float under = MatterMask.under(cover);
			assertTrue(under > cover - 1e-6f && under <= 1f);
			assertTrue(cover < 0.6f || under == 1f, "no body down to 60 %, at " + cover);
			assertTrue(MatterMask.under(cover + 0.01f) >= under, "a repair hides the body again");
		}
		assertEquals(1f / 3, (1 - MatterMask.under(0.28f)) / (1 - 0.28f), 1e-3f, "a third of the holes");
	}

	/** On the pictures: nothing but the body where neither is, always inside what is under the metal, and never where they live. */
	@Test
	void theBodyIsInTheHeartOfTheHoles() throws IOException {
		for (String suit : SUITS) {
			BufferedImage holes = picture(suit + "_holes");
			List<Face> all = faces(suit);
			for (String limb : new String[]{"head", "body", "arm", "left arm", "leg", "left leg"}) {
				List<Face> faces = of(all, limb);
				assertEquals(1f, share(holes, faces, MatterMask.under(0.6f)));
				float open = 1 - share(holes, faces, 0.28f), body = 1 - share(holes, faces, MatterMask.under(0.28f));
				assertEquals(1f / 3, body / open, 0.03f, suit + " " + limb);
				// From the metal to the body, there is always something else between them.
				for (Face face : faces) for (int y = face.v; y < face.v + face.height; y++) for (int x = face.u + 1; x < face.u + face.width; x++) {
					int one = opacity(holes, x - 1, y), other = opacity(holes, x, y);
					if (one == MatterMask.NEVER || other == MatterMask.NEVER) continue;
					assertTrue(!MatterMask.covers(Math.min(one, other), 0.28f) || MatterMask.covers(Math.max(one, other), MatterMask.under(0.28f)), suit + " " + limb + " " + x + " " + y);
				}
			}
			// Around the reactor, in the middle of the chest, 3.5 units down: all of it is there with the quarter that is always left.
			Face chest = of(all, "body").get(1);
			for (int y = 2 * FINE; y < 5 * FINE; y++) for (int x = 5 * FINE / 2; x < 11 * FINE / 2; x++) assertTrue(MatterMask.covers(opacity(holes, chest.u + x, chest.v + y), 0.25f), suit + " " + x + " " + y);
			assertTrue(1 - share(holes, List.of(of(all, "head").get(1)), MatterMask.under(0.25f)) < 0.1f, "little of the face");
		}
	}

	/** Few of them, and each in one piece: on the front, the sides and the back of a chest, and on each arm. */
	@Test
	void aFewBigHoles() throws IOException {
		for (String suit : SUITS) {
			BufferedImage holes = picture(suit + "_holes");
			for (String limb : new String[]{"body", "arm", "left arm", "leg", "left leg"}) {
				int count = 0, crumbs = 0;
				List<Face> faces = of(faces(suit), limb).stream().limit(4).toList(); // those of the boots begin where the legs end
				int width = faces.stream().mapToInt(Face::width).sum(), height = faces.getFirst().height;
				boolean[] seen = new boolean[width * height];
				for (int start = 0; start < seen.length; start++) {
					int size = 0;
					java.util.ArrayDeque<Integer> next = new java.util.ArrayDeque<>(List.of(start));
					while (!next.isEmpty()) {
						int at = next.pop(), x = at % width, y = at / width;
						if (seen[at] || MatterMask.covers(opacity(holes, faces.getFirst().u + x, faces.getFirst().v + y), 0.73f)) continue;
						seen[at] = true;
						size++;
						next.push((x + 1) % width + y * width); // round the limb
						next.push((x + width - 1) % width + y * width);
						if (y > 0) next.push(at - width);
						if (y < height - 1) next.push(at + width);
					}
					if (size > 16) count++;
					else if (size > 0) crumbs++;
				}
				assertTrue(count >= 3 && count <= 6, suit + " " + limb + ": " + count);
				assertEquals(0, crumbs, suit + " " + limb);
			}
		}
	}

	@Test
	void aWaveStillRunsOverWhatIsLeft() {
		assertTrue(draws(MatterMask.reach(0.5f), MatterMask.both(100, 50, 0.5f)));
		assertTrue(!draws(MatterMask.reach(0.5f), MatterMask.both(200, 50, 0.5f)), "not there yet");
		assertTrue(!draws(MatterMask.reach(1f), MatterMask.both(100, 200, 0.5f)), "a hole for good");
		assertTrue(!draws(MatterMask.reach(0f), MatterMask.both(2, 2, 1f)), "nothing has come out");
		assertTrue(!draws(MatterMask.reach(1f), MatterMask.both(100, MatterMask.NEVER, 1f)), "nothing there to cover");
	}

	@Test
	void theColourSaysHowMuch() {
		for (int rank = MatterMask.FIRST; rank <= MatterMask.LAST; rank++) {
			for (float cover = 0; cover <= 1f; cover += 0.05f) assertEquals(MatterMask.covers(rank, cover), draws(MatterMask.share(cover, 0), rank));
			assertTrue(!MatterMask.covers(rank, 0f) && MatterMask.covers(rank, 1f));
		}
		assertTrue(!MatterMask.covers(MatterMask.NEVER, 1f));
	}

	/** At rest, time changes nothing. */
	@Test
	void theEdgeOnlyMovesWithThem() {
		boolean moves = false;
		for (float cover = 0; cover <= 1f; cover += 0.05f) {
			for (float ticks = 0; ticks < 40; ticks += 0.25f) {
				assertEquals(cover, MatterMask.crawling(cover, 0f, ticks, 0.45f), 0f);
				float crawling = MatterMask.crawling(cover, 1f, ticks, 0.45f);
				assertTrue(crawling >= cover && crawling - cover <= (1f - cover) / 2 + 1e-6f, "never hides the holes");
				moves |= crawling != MatterMask.crawling(cover, 1f, 0f, 0.45f);
			}
		}
		assertTrue(moves);
	}
}
