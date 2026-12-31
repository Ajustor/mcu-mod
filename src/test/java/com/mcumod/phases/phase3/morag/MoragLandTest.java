package com.mcumod.phases.phase3.morag;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.phase3.morag.MoragLand.Mat;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class MoragLandTest {

	/** Blocks in a second, on foot, less than the game allows. */
	private static final double WALKS = 3.8;
	private static final Map<Long, MoragLand.Column> COLUMNS = new HashMap<>();

	private static MoragLand.Column column(int x, int z) {
		return COLUMNS.computeIfAbsent(key(x, 0, z), k -> MoragLand.column(x, z));
	}

	private static Mat at(int x, int y, int z) {
		return column(x, z).at(y);
	}

	private static long key(int x, int y, int z) {
		return (x + 4096L) << 40 | (z + 4096L) << 16 | y;
	}

	/** Stairs and slabs are stood in, so to say: their upper half is where the next step begins. */
	private static boolean ground(Mat mat) {
		return !mat.open();
	}

	/** Whether somebody can be there, feet at that height, and go no further down. Fields of light count as walls unless {@code through}. */
	private static boolean stands(int x, int y, int z, boolean through) {
		return ground(at(x, y - 1, z)) && free(x, y, z, through) && free(x, y + 1, z, through);
	}

	private static boolean free(int x, int y, int z, boolean through) {
		Mat mat = at(x, y, z);
		return mat.open() && (through || mat != Mat.FIELD_X && mat != Mat.FIELD_Z);
	}

	/** Steps from there to everywhere one can walk to, a block up at most, three down. {@code dry}: never under the high sea. */
	private static Map<Long, Integer> walk(int[] from, boolean dry, boolean through, boolean back) {
		Map<Long, Integer> far = new HashMap<>();
		ArrayDeque<int[]> next = new ArrayDeque<>();
		next.add(new int[]{from[0], from[1], from[2], 0});
		while (!next.isEmpty()) {
			int[] at = next.poll();
			if (Math.abs(at[0]) > 60 || at[2] < -90 || at[2] > 112 || far.putIfAbsent(key(at[0], at[1], at[2]), at[3]) != null) continue;
			for (int[] way : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				int x = at[0] + way[0], z = at[2] + way[1];
				for (int y = at[1] + (back ? 3 : 1); y >= at[1] - (back ? 1 : 3); y--) {
					if (y < 40 || dry && y < Tide.HIGH || !stands(x, y, z, through)) continue;
					// Up, one needs room over where one was; down, over where one goes.
					int top = Math.max(y, at[1]) + 1, low = y > at[1] ? at[0] : x, lowZ = y > at[1] ? at[2] : z;
					if (y != at[1] && !free(low, top, lowZ, through)) continue;
					next.add(new int[]{x, y, z, at[3] + 1});
				}
			}
		}
		return far;
	}

	private static final int[] LANDING = {MoragLand.LAND_X, MoragLand.SHORE, MoragLand.LAND_Z};

	@Test
	void shipsComeDownOnDryLandThroughClearAir() {
		for (int x = -17; x <= 17; x++) for (int z = -17; z <= 17; z++) {
			double r = Math.hypot(x, z);
			MoragLand.Column column = column(MoragLand.LAND_X + x, MoragLand.LAND_Z + z);
			if (r <= MoragLand.PAD) {
				assertTrue(column.at(MoragLand.SHORE - 1).full(), x + " " + z);
				assertEquals(Mat.AIR, column.at(MoragLand.SHORE), x + " " + z);
			}
			if (r <= 17) for (int y = MoragLand.SHORE + 5; y <= MoragLand.HIGHEST; y++) assertEquals(Mat.AIR, column.at(y), x + " " + y + " " + z);
		}
		assertTrue(MoragLand.SHORE > Tide.HIGH);
	}

	/** The rim holds the open sea back, and the doors of the temple open on nothing but the basin: it would throw otherwise. */
	@Test
	void theBasinIsClosed() {
		int all = 0;
		for (int y = Tide.LOW; y < Tide.HIGH; y++) {
			java.util.Set<Long> open = new java.util.HashSet<>();
			for (DrownedTemple.Cell cell : DrownedTemple.layer(y)) if (cell.open()) open.add(key(cell.x(), y, cell.z()));
			for (long one : open) {
				int x = (int) (one >> 40) - 4096, z = (int) (one >> 16 & 0xFFFFFF) - 4096;
				for (int[] way : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
					assertTrue(open.contains(key(x + way[0], y, z + way[1])) || at(x + way[0], y, z + way[1]).full(), "the water would run at " + x + " " + y + " " + z);
				}
			}
			all += open.size();
		}
		System.out.println("[morag] " + all + " blocks of water move");
		assertTrue(all > 20000 && all < 60000, all + " blocks of water move");
	}

	@Test
	void theLowSeaOpensTheWayToTheFieldAndTheHighOneShutsIt() {
		Map<Long, Integer> low = walk(LANDING, false, false, false), high = walk(LANDING, true, false, false);
		int[] plate = DrownedTemple.PLATE;
		assertTrue(low.containsKey(key(plate[0], plate[1], plate[2])), "no way to the stone the light obeys");
		assertFalse(high.containsKey(key(plate[0], plate[1], plate[2])), "one gets in without waiting for the sea");
		int[] orb = DrownedTemple.ORB;
		assertFalse(low.containsKey(key(orb[0], orb[1] - 1, orb[2] + 3)), "the field shuts nothing");
		assertTrue(walk(LANDING, false, true, false).containsKey(key(orb[0], orb[1] - 1, orb[2] + 3)), "no way to the Orb");
		System.out.println("[morag] " + low.get(key(plate[0], plate[1], plate[2])) + " steps from the ship to the stone");
	}

	/** From the Orb to the ship without ever being under the high sea. */
	@Test
	void theWayOutStaysDry() {
		int[] orb = DrownedTemple.ORB;
		Map<Long, Integer> out = walk(new int[]{orb[0], orb[1] - 1, orb[2] + 3}, true, true, false);
		assertTrue(out.containsKey(key(LANDING[0], LANDING[1], LANDING[2])), "one waits for the sea to go home");
		for (int[] plate : new int[][]{DrownedTemple.PLATE, DrownedTemple.INNER_PLATE, DrownedTemple.OUT_PLATE}) {
			assertEquals(Mat.PLATE, at(plate[0], plate[1], plate[2]));
			assertTrue(out.containsKey(key(plate[0], plate[1], plate[2])));
			assertTrue(plate[1] > Tide.HIGH, "water would wash it away");
		}
	}

	/** Wherever one stands when the water comes back, one walks out of it before it is over one's head. */
	@Test
	void nobodyIsCaughtByTheWater() {
		Map<Long, Integer> inside = walk(LANDING, false, false, false);
		// From every dry place, backwards: how far each other place is from the nearest of them.
		Map<Long, Integer> far = new HashMap<>();
		ArrayDeque<int[]> next = new ArrayDeque<>();
		for (long one : inside.keySet()) if ((one & 0xFFFF) >= Tide.HIGH) next.add(new int[]{(int) (one >> 40) - 4096, (int) (one & 0xFFFF), (int) (one >> 16 & 0xFFFFFF) - 4096, 0});
		while (!next.isEmpty()) {
			int[] at = next.poll();
			if (far.putIfAbsent(key(at[0], at[1], at[2]), at[3]) != null) continue;
			for (int[] way : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int y = at[1] + 3; y >= at[1] - 1; y--) {
				int x = at[0] + way[0], z = at[2] + way[1];
				if (inside.containsKey(key(x, y, z)) && !far.containsKey(key(x, y, z))) next.add(new int[]{x, y, z, at[3] + 1});
			}
		}
		// Only the basin: whoever goes down into the open sea knows what they do.
		java.util.Set<Long> moving = new java.util.HashSet<>();
		for (int y = Tide.LOW; y < Tide.HIGH; y++) for (DrownedTemple.Cell cell : DrownedTemple.layer(y)) if (cell.open()) moving.add(key(cell.x(), y, cell.z()));
		int worst = 0, caught = 0;
		for (long one : inside.keySet()) {
			int y = (int) (one & 0xFFFF);
			if (y >= Tide.HIGH || !moving.contains(one)) continue;
			assertTrue(far.containsKey(one), "no way up from " + ((one >> 40) - 4096) + " " + y + " " + ((one >> 16 & 0xFFFFFF) - 4096));
			worst = Math.max(worst, far.get(one));
			caught++;
		}
		double seconds = worst / WALKS, over = (Tide.WARNING + Tide.TURNS) / 20.0;
		System.out.println("[morag] " + caught + " places under the high sea, the furthest " + worst + " steps from a dry one: " + seconds + " s, the water takes " + over);
		assertTrue(seconds < Tide.TURNS / 20.0 * 0.6, worst + " steps, " + seconds + " s");
		// In the rooms with a roof, before the water is as high as they are.
		for (int[] room : new int[][]{{12, -18}, {-10, -18}, {0, -20}}) assertTrue(far.get(key(room[0], Tide.LOW, room[1])) / WALKS < 4 * Tide.PACE / 20.0, Arrays.toString(room));
	}

	@Test
	void theTempleIsTheSameEveryTimeAndHasItsThings() {
		int[] orb = DrownedTemple.ORB;
		assertEquals(Mat.STAND, at(orb[0], orb[1], orb[2]));
		int stands = 0;
		for (int x = -36; x <= 40; x++) for (int z = -88; z <= 68; z++) for (int y = 46; y <= DrownedTemple.TOP; y++) {
			Mat mat = MoragLand.column(x, z).at(y);
			if (y % 9 == 0) assertEquals(mat, MoragLand.column(x, z).at(y));
			if (mat == Mat.STAND) stands++;
			// What a wave would carry away is not where the waves go.
			if (y < Tide.HIGH) assertTrue(mat != Mat.PLATE && mat != Mat.SKULL && mat != Mat.WEB && mat != Mat.FIELD_X && mat != Mat.FIELD_Z && mat != Mat.RUG && mat != Mat.SIGN && mat != Mat.POT, mat + " in the water");
		}
		assertEquals(1, stands);
		for (DrownedTemple.Thing thing : DrownedTemple.things()) {
			Mat mat = at(thing.x(), thing.y(), thing.z());
			if (thing.kind() == DrownedTemple.Kind.ORLONI) assertTrue(thing.y() > Tide.HIGH && mat == Mat.AIR && ground(at(thing.x(), thing.y() - 1, thing.z())), "the beast stands in " + mat);
			else assertEquals(switch (thing.kind()) {
				case LOG -> Mat.LECTERN;
				case SIGN -> Mat.SIGN;
				default -> Mat.BARREL;
			}, mat);
		}
	}

	/** The rock of the cliff holds the sea out of what is dug in it. */
	@Test
	void theTempleIsUnderItsCliff() {
		for (int z = -84; z <= -8; z++) for (int x = -18; x <= 18; x++) for (int y = Tide.LOW; y <= 80; y++) {
			if (DrownedTemple.at(x, y, z) != Mat.AIR) continue;
			int up = y;
			while (up < MoragLand.HIGHEST && !at(x, up, z).full()) up++;
			assertTrue(up < MoragLand.HIGHEST, "the sky shows at " + x + " " + y + " " + z);
		}
	}

	// ------------------------------------------------------------------------------------------------ pictures

	private static int colour(Mat mat) {
		return switch (mat) {
			case BEDROCK -> 0x101010;
			case PRISMARINE -> 0x639C97;
			case TUFF -> 0x6C6D66;
			case DEEPSLATE -> 0x505053;
			case BASALT -> 0x505156;
			case SMOOTH_BASALT -> 0x48484E;
			case BLACKSTONE -> 0x2A2329;
			case SAND -> 0xDBCFA3;
			case GRAVEL -> 0x837F7E;
			case CLAY -> 0xA0A6B3;
			case MOSS -> 0x596D2D;
			case DARK, STEP_N, STEP_S, STEP_E, STEP_W, OVER_E, OVER_W, SLAB, SLAB_TOP, POST, STAND -> 0x335B4B;
			case CRACKED -> 0x767575;
			case LANTERN, CAMPFIRE, SOUL_LANTERN, SOUL_HANGING -> 0xD8F4EA;
			case RUNE -> 0x7EECF6;
			case FIELD_X, FIELD_Z -> 0x5AA0F0;
			case BONE_X, BONE_Y, BONE_Z, SKULL -> 0xE5E1CF;
			case POOL, FALL -> 0x3F76E4;
			case BARREL, LECTERN, CHEST, RUG, SIGN, POT -> 0x86643A;
			default -> 0x63AB9E;
		};
	}

	/** Views of the plan without the game: {@code MORAG_PREVIEW=<folder> ./gradlew test --tests *MoragLand*}. */
	@Test
	void preview() throws Exception {
		String folder = System.getenv("MORAG_PREVIEW");
		if (folder == null) return;
		int half = 260;
		MoragLand.Column[][] land = new MoragLand.Column[half * 2][half * 2];
		Mat[][][] mats = new Mat[half * 2][half * 2][MoragLand.HIGHEST + 1];
		long start = System.nanoTime();
		for (int x = 0; x < half * 2; x++) for (int z = 0; z < half * 2; z++) {
			land[x][z] = MoragLand.column(x - half, z - half);
			for (int y = MoragLand.LOWEST; y <= MoragLand.HIGHEST; y++) mats[x][z][y] = land[x][z].at(y);
		}
		System.out.println("[morag] " + (System.nanoTime() - start) / 1e6 / (half * half * 4 / 256.0) + " ms per chunk");
		BufferedImage map = new BufferedImage(half * 2, half * 2, BufferedImage.TYPE_INT_RGB);
		for (int x = 0; x < half * 2; x++) for (int z = 0; z < half * 2; z++) {
			int y = MoragLand.HIGHEST;
			while (mats[x][z][y] == Mat.AIR) y--;
			int c = shade(colour(mats[x][z][y]), 0.6 + (y - 50) / 110.0);
			map.setRGB(x, z, y < Tide.HIGH ? mix(c, 0x12304A, Math.min(0.9, 0.3 + (Tide.HIGH - y) / 25.0)) : c);
		}
		ImageIO.write(map, "png", new File(folder, "morag_map.png"));
		for (int low = 0; low <= 1; low++) {
			int sea = low == 1 ? Tide.LOW : Tide.HIGH;
			String name = low == 1 ? "low_" : "high_";
			look(mats, half, sea, folder, name + "from_ship", 0, 72, 90, 180, 4);
			look(mats, half, sea, folder, name + "steps", 0, 66, 60, 180, 3);
			look(mats, half, sea, folder, name + "above", 60, 130, 120, 153, 32);
		}
		look(mats, half, Tide.LOW, folder, "front", 4, 54, 24, 178, -14);
		look(mats, half, Tide.LOW, folder, "corridor", 0, 54, -6, 180, 0);
		look(mats, half, Tide.LOW, folder, "crypt", 6, 54, -18, 270, 6);
		look(mats, half, Tide.LOW, folder, "cistern", -6, 54, -18, 80, 0);
		look(mats, half, Tide.HIGH, folder, "hall", 0, 68, -43, 180, 2);
		look(mats, half, Tide.HIGH, folder, "stone", 9, 67, -52, 270, 10);
		look(mats, half, Tide.HIGH, folder, "camp", -11, 67, -47, 140, 8);
		look(mats, half, Tide.HIGH, folder, "orb", 0, 68, -62, 180, 2);
		look(mats, half, Tide.HIGH, folder, "way_out", 40, 68, -45, 250, 2);
		look(mats, half, Tide.HIGH, folder, "shore", 40, 69, 4, 150, 6);
		look(mats, half, Tide.HIGH, folder, "sea", -60, 90, 150, 110, 10);
		look(mats, half, Tide.HIGH, folder, "back", -80, 112, -140, 325, 14);
	}

	/** Rays through the blocks; the sea lies over what is under it. */
	private static void look(Mat[][][] land, int half, int sea, String folder, String name, double ex, double ey, double ez, double yaw, double pitch) throws Exception {
		int w = 800, h = 450;
		BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		double a = Math.toRadians(yaw), b = Math.toRadians(pitch);
		double fx = -Math.sin(a) * Math.cos(b), fy = -Math.sin(b), fz = Math.cos(a) * Math.cos(b), rx = -Math.cos(a), rz = -Math.sin(a);
		double ux = -Math.sin(a) * Math.sin(b), uy = Math.cos(b), uz = Math.cos(a) * Math.sin(b);
		for (int i = 0; i < w; i++) for (int j = 0; j < h; j++) {
			double s = (i - w / 2.0) / h * 1.4, t = (h / 2.0 - j) / h * 1.4;
			double dx = fx + rx * s + ux * t, dy = fy + uy * t, dz = fz + rz * s + uz * t, l = Math.sqrt(dx * dx + dy * dy + dz * dz);
			dx /= l;
			dy /= l;
			dz /= l;
			int bx = (int) Math.floor(ex), by = (int) Math.floor(ey), bz = (int) Math.floor(ez), face = 1;
			double tx = ((dx > 0 ? bx + 1 : bx) - ex) / dx, ty = ((dy > 0 ? by + 1 : by) - ey) / dy, tz = ((dz > 0 ? bz + 1 : bz) - ez) / dz, far = 0, wet = -1, water = 0;
			int colour = 0x4A6470;
			while (far < 300) {
				double before = far;
				if (tx < ty && tx < tz) {
					far = tx;
					bx += dx > 0 ? 1 : -1;
					tx += 1 / Math.abs(dx);
					face = 0;
				} else if (ty < tz) {
					far = ty;
					by += dy > 0 ? 1 : -1;
					ty += 1 / Math.abs(dy);
					face = 1;
				} else {
					far = tz;
					bz += dz > 0 ? 1 : -1;
					tz += 1 / Math.abs(dz);
					face = 2;
				}
				if (wet >= 0) water += far - before;
				if (bx < -half || bz < -half || bx >= half || bz >= half || by < MoragLand.LOWEST) break;
				boolean basin = by >= Tide.LOW && by < Tide.HIGH && sea == Tide.LOW && Math.abs(bx) < 40 && bz > -60 && bz < 68;
				Mat mat = by > MoragLand.HIGHEST ? Mat.AIR : land[bx + half][bz + half][by];
				if (mat == Mat.AIR) {
					wet = by < (basin ? Tide.LOW : Tide.HIGH) && by > 20 ? wet < 0 ? far : wet : -1;
					continue;
				}
				int c = shade(colour(mat), (face == 1 ? dy < 0 ? 1.05 : 0.5 : face == 0 ? 0.65 : 0.82) * (0.94 + 0.1 * Math.floorMod(bx * 7 + by * 13 + bz * 5, 3) / 2));
				double fog = 1 - Math.exp(-far / 170);
				colour = mix(mix(c, 0x1C4458, 1 - Math.exp(-water / 9)), 0x4A6470, fog * fog);
				break;
			}
			image.setRGB(i, j, colour);
		}
		ImageIO.write(image, "png", new File(folder, "morag_" + name + ".png"));
	}

	private static int shade(int c, double k) {
		int out = 0;
		for (int s = 0; s < 24; s += 8) out |= (int) Math.clamp((c >> s & 255) * k, 0, 255) << s;
		return out;
	}

	private static int mix(int a, int b, double t) {
		int out = 0;
		for (int s = 0; s < 24; s += 8) out |= (int) ((a >> s & 255) * (1 - t) + (b >> s & 255) * t) << s;
		return out;
	}
}
