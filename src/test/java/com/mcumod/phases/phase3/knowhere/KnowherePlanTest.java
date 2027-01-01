package com.mcumod.phases.phase3.knowhere;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.phase3.knowhere.KnowherePlan.Mat;
import com.mcumod.phases.phase3.knowhere.KnowherePlan.Place;
import com.mcumod.phases.phase3.space.Planet;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class KnowherePlanTest {

	private static final int G = KnowherePlan.GROUND;

	private static boolean free(int x, int y, int z) {
		return KnowherePlan.at(x, y, z) == Mat.AIR;
	}

	/** From open space through either eye, and down onto the square: room for the wings all the way. */
	@Test
	void aShipFliesInThroughEitherEye() {
		for (int side = -1; side <= 1; side += 2) for (double t = 0; t <= 1; t += 0.01) {
			double z = 130 + (KnowherePlan.LAND_Z - 130) * t, in = Math.clamp((48 - z) / (48.0 - KnowherePlan.LAND_Z), 0, 1);
			double x = side * KnowherePlan.EYE_X * (1 - in), y = KnowherePlan.EYE_Y * (1 - in) + (G + 2) * in;
			for (int dx = -6; dx <= 6; dx++) for (int dy = -1; dy <= 4; dy++) {
				assertTrue(free((int) Math.round(x + dx), (int) Math.round(y + dy), (int) Math.round(z)), "wing at " + x + " " + y + " " + z + " + " + dx + " " + dy);
			}
		}
	}

	@Test
	void theSquareIsFlatAndOpen() {
		for (int x = -14; x <= 14; x++) for (int z = -14; z <= 14; z++) {
			if (Math.hypot(x, z) > 14) continue;
			assertTrue(!free(x, G - 1, KnowherePlan.LAND_Z + z), "floor " + x + " " + z);
			for (int y = G; y < G + 16; y++) assertTrue(free(x, y, KnowherePlan.LAND_Z + z), x + " " + y + " " + z);
		}
	}

	private static Set<Long> walked() {
		Set<Long> seen = new HashSet<>();
		ArrayDeque<int[]> next = new ArrayDeque<>();
		next.add(new int[]{0, G, KnowherePlan.LAND_Z});
		while (!next.isEmpty()) {
			int[] at = next.poll();
			if (!seen.add(key(at[0], at[1], at[2]))) continue;
			for (int[] way : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				int x = at[0] + way[0], z = at[2] + way[1];
				for (int y = at[1] + 1; y >= at[1] - 1; y--) if (free(x, y, z) && free(x, y + 1, z) && !free(x, y - 1, z)) next.add(new int[]{x, y, z});
			}
		}
		return seen;
	}

	private static long key(int x, int y, int z) {
		return (x + 4096L) << 40 | (z + 4096L) << 16 | y;
	}

	/** Whoever keeps a stall stands on firm ground, and a customer comes within reach of them. */
	@Test
	void oneWalksToEveryStall() {
		Set<Long> seen = walked();
		for (Place place : Place.values()) {
			assertTrue(free(place.x, G, place.z) && free(place.x, G + 1, place.z), place + " has no room");
			assertTrue(!free(place.x, G - 1, place.z), place + " has no floor");
			boolean near = false;
			for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) near |= Math.hypot(dx, dz) <= 3 && seen.contains(key(place.x + dx, G, place.z + dz));
			assertTrue(near, "no way to " + place);
		}
	}

	@Test
	void passersByHaveRoomToo() {
		Set<Long> seen = walked();
		for (int[] at : KnowherePlan.crew()) assertTrue(seen.contains(key(at[0], G, at[1])), "crew " + at[0] + " " + at[1]);
		for (int[] at : KnowherePlan.passers()) assertTrue(seen.contains(key(at[0], G, at[1])), at[0] + " " + at[1]);
	}

	/** Nobody falls out of the city: every step in it has walls or the ledge of an eye. */
	@Test
	void theWholeOfItIsWithinTheWorldOneEnters() {
		for (int x = -170; x <= 170; x += 3) for (int y = KnowherePlan.LOWEST; y <= KnowherePlan.HIGHEST; y += 3) for (int z = -170; z <= 170; z += 3) {
			if (!free(x, y, z)) assertTrue(Math.sqrt(x * x + Math.pow(y - KnowherePlan.MIDDLE, 2) + z * z) < Planet.ENTERED - 150, x + " " + y + " " + z);
		}
		for (int x = -140; x <= 140; x++) for (int z = -140; z <= 140; z++) {
			assertTrue(free(x, KnowherePlan.LOWEST - 1, z) && free(x, KnowherePlan.HIGHEST + 1, z), "cut off at " + x + " " + z);
			if (KnowherePlan.isVoid(x, z)) for (int y = KnowherePlan.LOWEST; y <= KnowherePlan.HIGHEST; y++) assertTrue(free(x, y, z));
		}
	}

	@Test
	void theFarPictureStaysInsideTheBlocks() {
		for (int i = 0; i < 400; i++) {
			double turn = i * 2.399963, up = 1 - 2 * (i + 0.5) / 400, flat = Math.sqrt(1 - up * up);
			double wx = Math.cos(turn) * flat, wz = Math.sin(turn) * flat, out = KnowherePlan.surface(wx, up, wz);
			assertTrue(out > 10 && out < 130, "surface " + out);
			for (double more = out + 1.5; more < 140; more += 0.5) assertEquals(Mat.AIR, KnowherePlan.shell((int) Math.floor(wx * more), (int) Math.floor(KnowherePlan.MIDDLE + up * more), (int) Math.floor(wz * more)));
		}
	}

	/** Views without the game: {@code KNOWHERE_PREVIEW=<folder> ./gradlew test --tests *KnowherePlan*}. */
	@Test
	void preview() throws Exception {
		String folder = System.getenv("KNOWHERE_PREVIEW");
		if (folder == null) return;
		int n = 220;
		for (String view : new String[]{"front", "side", "ground", "cut"}) {
			BufferedImage image = new BufferedImage(n, n, BufferedImage.TYPE_INT_RGB);
			for (int a = 0; a < n; a++) for (int b = 0; b < n; b++) {
				int u = a - n / 2, v = n / 2 - b;
				if (view.equals("ground") || view.equals("cut")) {
					int x = view.equals("cut") ? 0 : u, y = view.equals("cut") ? KnowherePlan.MIDDLE + v : G + 1, z = view.equals("cut") ? u : -v;
					Mat mat = KnowherePlan.at(x, y, z);
					if (mat == Mat.AIR && view.equals("ground")) mat = KnowherePlan.at(x, G - 1, z);
					image.setRGB(a, b, mat.colour);
					continue;
				}
				for (int d = 130; d > -130; d--) {
					int x = view.equals("front") ? u : d, z = view.equals("front") ? d : -u, y = KnowherePlan.MIDDLE + v;
					Mat mat = KnowherePlan.at(x, y, z);
					if (mat == Mat.AIR) continue;
					int sx = view.equals("front") ? x + 2 : x, sz = view.equals("front") ? z : z + 2;
					double k = (free(x, y + 2, z) ? 1.0 : 0.75) * (free(sx, y + 1, sz) ? 1 : 0.82) * Math.clamp((d + 90) / 170.0, 0.25, 1);
					int c = mat.colour;
					image.setRGB(a, b, (int) ((c >> 16) * k) << 16 | (int) ((c >> 8 & 255) * k) << 8 | (int) ((c & 255) * k));
					break;
				}
			}
			ImageIO.write(image, "png", new File(folder, "knowhere_" + view + ".png"));
		}
	}
}
