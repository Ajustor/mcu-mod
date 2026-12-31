package com.mcumod.phases.phase3.svartalfheim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.phase3.svartalfheim.SvartalfPlan.Mat;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The world of the Dark Elves: one arrives on firm ground, walks everywhere, and back. */
class SvartalfPlanTest {

	private static final int HALF = 200, WIDE = HALF * 2, GROUND = SvartalfPlan.GROUND, TALL = SvartalfPlan.HIGHEST + 4;
	private static final Mat[][][] LAND = new Mat[WIDE][WIDE][];

	@BeforeAll
	static void draw() {
		for (int x = 0; x < WIDE; x++) for (int z = 0; z < WIDE; z++) {
			SvartalfPlan.Column column = SvartalfPlan.column(x - HALF, z - HALF);
			LAND[x][z] = new Mat[column.top() + 1];
			for (int y = SvartalfPlan.LOWEST; y <= column.top(); y++) LAND[x][z][y] = column.at(y);
		}
	}

	private static Mat at(int x, int y, int z) {
		if (Math.abs(x) >= HALF || Math.abs(z) >= HALF || y < SvartalfPlan.LOWEST) return Mat.BEDROCK;
		Mat[] column = LAND[x + HALF][z + HALF];
		return y >= column.length ? Mat.AIR : column[y];
	}

	private static boolean open(int x, int y, int z) {
		return at(x, y, z).open();
	}

	private static boolean stands(int x, int y, int z) {
		return open(x, y, z) && open(x, y + 1, z) && !open(x, y - 1, z);
	}

	/** Every place one walks to from there, a block up at a time, and never down more than so many. */
	private static BitSet walked(int[] from, int down) {
		BitSet seen = new BitSet();
		ArrayDeque<int[]> next = new ArrayDeque<>(List.of(from));
		seen.set(key(from));
		while (!next.isEmpty()) {
			int[] at = next.poll();
			for (int[] way : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				int x = at[0] + way[0], z = at[2] + way[1];
				for (int y = at[1] + 1; y >= at[1] - down; y--) {
					if (!stands(x, y, z) || y > at[1] && !open(at[0], at[1] + 2, at[2]) || y < at[1] && !open(x, at[1] + 1, z)) continue;
					int[] there = {x, y, z};
					if (seen.get(key(there))) break;
					seen.set(key(there));
					next.add(there);
					break;
				}
			}
		}
		return seen;
	}

	private static int key(int[] at) {
		return ((at[0] + HALF) * WIDE + at[2] + HALF) * TALL + at[1];
	}

	private static final int[] ARRIVAL = {SvartalfPlan.ARRIVAL_X, GROUND, SvartalfPlan.ARRIVAL_Z};

	@Test
	void whereOneArrivesIsSafe() {
		for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) {
			if (Math.hypot(x, z) > 8) continue;
			int wx = SvartalfPlan.ARRIVAL_X + x, wz = SvartalfPlan.ARRIVAL_Z + z;
			assertFalse(open(wx, GROUND - 1, wz) || open(wx, GROUND - 6, wz), "ground at " + x + " " + z);
			for (int y = GROUND; y < TALL; y++) assertEquals(Mat.AIR, at(wx, y, wz), "the way of the Bifrost at " + x + " " + y + " " + z);
		}
		// No chasm anywhere near, whatever they are made of.
		for (int x = -45; x <= 45; x++) for (int z = -45; z <= 45; z++) assertFalse(open(x, GROUND - 7, SvartalfPlan.ARRIVAL_Z + z), "a hole at " + x + " " + z);
	}

	@Test
	void oneWalksToTheAetherToTheShipsAndBack() {
		List<int[]> goals = new ArrayList<>();
		goals.add(new int[] {0, AetherMonolith.FLOOR, 5});
		goals.add(new int[] {0, GROUND, 3});
		goals.add(new int[] {SvartalfPlan.FIELD_X, GROUND, SvartalfPlan.FIELD_Z});
		goals.addAll(AetherMonolith.chests());
		goals.addAll(DarkShip.chests());
		BitSet there = walked(ARRIVAL, 3);
		for (int[] goal : goals) {
			String name = goal[0] + " " + goal[1] + " " + goal[2];
			assertTrue(stands(goal[0], goal[1], goal[2]), "one stands at " + name + ", in " + at(goal[0], goal[1], goal[2]) + " on " + at(goal[0], goal[1] - 1, goal[2]));
			assertTrue(there.get(key(goal)), "no way to " + name);
			assertTrue(walked(goal, 3).get(key(ARRIVAL)), "no way back from " + name);
		}
	}

	/** Whoever falls into the rift and lives walks out of it: from a ledge of its walls, six blocks further down at most, which nobody dies of. */
	@Test
	void oneWalksOutOfTheRift() {
		int out = 0;
		for (int x = -90; x <= 90; x += 3) for (int z = -30; z <= 98; z += 3) {
			int y = SvartalfPlan.LOWEST + 1;
			while (!stands(x, y, z)) y++;
			if (y > GROUND - 10 || Math.abs(Math.hypot(x, z) - 88) > 12) continue;
			out++;
			assertTrue(walked(new int[] {x, y, z}, 6).get(key(ARRIVAL)), "stuck at " + x + " " + y + " " + z);
			z += 12;
		}
		assertTrue(out > 15, out + " places down there");
	}

	/** Nor out of those of the desert, wherever they are. */
	@Test
	void theOthersHaveTheirEndsAtTheHeightOfTheLand() {
		int some = 0;
		for (int cx = -6; cx <= 6; cx++) for (int cz = -6; cz <= 6; cz++) {
			SvartalfPlan.Chasm one = SvartalfPlan.Chasm.in(cx, cz);
			if (one == null) continue;
			some++;
			double before = 0;
			for (double t = -1; t <= 1; t += 1 / one.half()) {
				double deep = 0;
				for (double b = -12; b <= 12; b++) deep = Math.max(deep, one.cut((int) Math.round(one.x() + Math.cos(one.way()) * t * one.half() - Math.sin(one.way()) * b), (int) Math.round(one.z() + Math.sin(one.way()) * t * one.half() + Math.cos(one.way()) * b)));
				assertTrue(Math.abs(deep - before) < 2.5, "a step of " + (deep - before) + " in " + one);
				before = deep;
			}
			assertTrue(before < 2.5, "a wall at the end of " + one);
		}
		assertTrue(some > 40, some + " of them");
	}

	@Test
	void theFieldIsFlatAndEmpty() {
		assertTrue(SvartalfPlan.FIELD >= 20);
		for (int x = -SvartalfPlan.FIELD; x <= SvartalfPlan.FIELD; x++) for (int z = -SvartalfPlan.FIELD; z <= SvartalfPlan.FIELD; z++) {
			if (Math.hypot(x, z) > SvartalfPlan.FIELD) continue;
			int wx = SvartalfPlan.FIELD_X + x, wz = SvartalfPlan.FIELD_Z + z;
			for (int y = GROUND - 1; y > GROUND - 5; y--) assertFalse(open(wx, y, wz), "a hole at " + wx + " " + wz);
			for (int y = GROUND; y < GROUND + SvartalfPlan.FIELD_HIGH; y++) assertEquals(Mat.AIR, at(wx, y, wz), wx + " " + y + " " + wz);
		}
	}

	/** Ash falls as sand does: there is always something under it. */
	@Test
	void theAshLies() {
		for (int x = -HALF; x < HALF; x++) for (int z = -HALF; z < HALF; z++) for (int y = SvartalfPlan.LOWEST + 1; y < LAND[x + HALF][z + HALF].length; y++) {
			Mat mat = at(x, y, z);
			if (mat == Mat.ASH || mat == Mat.ASH_GREY || mat == Mat.CLOTH || mat == Mat.CANDLES) assertFalse(open(x, y - 1, z), mat + " over nothing at " + x + " " + y + " " + z);
		}
	}

	@Test
	void thereIsOneAetherWithItsLight() {
		int altars = 0, hearts = 0;
		for (int x = -60; x <= 60; x++) for (int z = -60; z <= 60; z++) for (int y = SvartalfPlan.LOWEST; y < TALL; y++) {
			if (at(x, y, z) == Mat.ALTAR) altars++;
			if (at(x, y, z) == Mat.HEART) hearts++;
		}
		assertEquals(1, altars);
		assertEquals(1, hearts);
		assertEquals(Mat.ALTAR, at(0, AetherMonolith.ALTAR, 0));
		assertEquals(Mat.HEART, at(0, AetherMonolith.HEART, 0));
		assertTrue(AetherMonolith.lights().size() >= 10 && AetherMonolith.lights().size() < 60, AetherMonolith.lights().size() + " lights");
	}

	@Test
	void theStonesThatMoveAreFewAndMeetNothing() {
		List<AetherMonolith.Stone> all = AetherMonolith.adrift();
		Set<Integer> groups = new HashSet<>();
		for (AetherMonolith.Stone one : all) {
			groups.add(one.group());
			for (int up = -1; up <= 1; up++) assertEquals(Mat.AIR, at(one.x(), AetherMonolith.HEART + one.y() + up, one.z()), "on the way of " + one);
			assertTrue(AetherMonolith.HEART + one.y() > GROUND + 6, "over whoever goes by, " + one);
			assertTrue(all.stream().noneMatch(other -> other.group() != one.group() && other.x() == one.x() && other.z() == one.z() && Math.abs(other.y() - one.y()) < 3), "two of them meet at " + one);
		}
		assertTrue(groups.size() >= 6 && all.size() >= 60 && all.size() <= 180, groups.size() + " stones, " + all.size() + " blocks");
	}

	/** Whatever the order in which it is asked. */
	@Test
	void itIsTheSameEachTime() {
		for (int i = 0; i < 4000; i++) {
			int x = i * 37 % (WIDE - 2) - HALF + 1, z = i * 101 % (WIDE - 2) - HALF + 1;
			SvartalfPlan.Column again = SvartalfPlan.column(x, z);
			for (int y = SvartalfPlan.LOWEST; y <= again.top(); y += 3) assertEquals(at(x, y, z), again.at(y), x + " " + y + " " + z);
		}
	}

	// ------------------------------------------------------------------------------------------------ pictures

	private static final Map<Mat, Integer> COLOURS = new EnumMap<>(Mat.class);

	static {
		Object[] all = {Mat.BEDROCK, 0, Mat.ASH, 0x1C1D22, Mat.ASH_GREY, 0x505458, Mat.CRUST, 0x6C6D66, Mat.ROCK, 0x505156, Mat.ROCK_DEEP, 0x505053, Mat.BASALT, 0x48484E, Mat.BASALT_DARK, 0x2A232B, Mat.PAVING, 0x36363B, Mat.PAVING_WORN, 0x46464A,
				Mat.INLAY, 0x35303B, Mat.LAMP, 0xFFD890, Mat.STONE, 0x35303B, Mat.BRICK, 0x302B33, Mat.BRICK_WORN, 0x2C272E, Mat.SIGN, 0x3A3540, Mat.RAW, 0x2A232B, Mat.OBSIDIAN, 0x0F0A18, Mat.VEIN, 0xE0301A, Mat.LIGHT, 0xFF4A2A, Mat.HEART, 0xFFB090,
				Mat.FLOOR, 0x484849, Mat.TILE, 0x36363B, Mat.STEP, 0x302B33, Mat.SLAB, 0x35303B, Mat.CANDLES, 0xFFE0A0, Mat.CLOTH, 0xA02722, Mat.ALTAR, 0xFFFFFF, Mat.HULL, 0x101216, Mat.HULL_WORN, 0x303034, Mat.SEAM, 0x26262A, Mat.EDGE, 0x58585C, Mat.FRAME, 0x35303B,
				Mat.DECK, 0x484849, Mat.POD, 0x201E30, Mat.WINDOW, 0x606468, Mat.SHIP_LAMP, 0xD0F0F0};
		for (int i = 0; i < all.length; i += 2) COLOURS.put((Mat) all[i], (Integer) all[i + 1]);
	}

	/** Views of the plan without the game: {@code SVARTALF_PREVIEW=<folder> ./gradlew test --tests *SvartalfPlan*}. */
	@Test
	void preview() throws Exception {
		String folder = System.getenv("SVARTALF_PREVIEW");
		if (folder == null) return;
		long start = System.nanoTime();
		for (int x = 0; x < 160; x++) for (int z = 0; z < 160; z++) {
			SvartalfPlan.Column column = SvartalfPlan.column(x - 80, z - 80);
			for (int y = SvartalfPlan.LOWEST; y <= column.top(); y++) column.at(y);
		}
		System.out.println("[svartalf] " + (System.nanoTime() - start) / 1e6 / 100 + " ms per chunk around the monolith");
		int far = 600;
		BufferedImage map = new BufferedImage(far, far, BufferedImage.TYPE_INT_RGB);
		for (int i = 0; i < far; i++) for (int j = 0; j < far; j++) {
			SvartalfPlan.Column column = SvartalfPlan.column(i * 2 - far, j * 2 - far);
			int y = column.top();
			while (column.at(y) == Mat.AIR) y--;
			map.setRGB(i, j, shade(COLOURS.get(column.at(y)), 1.1 + (y - 60) / 50.0));
		}
		ImageIO.write(map, "png", new File(folder, "svartalf_map.png"));
		look(folder, "arrival", 0.5, 65.6, 150.5, 180, -8);
		look(folder, "arrival_left", 0.5, 65.6, 150.5, 100, -2);
		look(folder, "arrival_right", 0.5, 65.6, 150.5, 222, -6);
		look(folder, "bridge", 8, 72, 112, 172, 6);
		look(folder, "field", 0.5, 65.6, 58, 180, -28);
		look(folder, "side", -70, 90, 60, 230, 12);
		look(folder, "behind", 10, 72, -72, 8, 2);
		look(folder, "stair", 0.5, 65.6, -46, 0, 30);
		look(folder, "vestibule", 0.5, AetherMonolith.FLOOR + 1.6, -18.5, 0, -5);
		look(folder, "hall", 2.5, AetherMonolith.FLOOR + 1.6, -8.5, 10, -14);
		look(folder, "tombs", -10.5, AetherMonolith.FLOOR + 2.6, -16.5, 95, 22);
		look(folder, "worlds", 10.2, AetherMonolith.FLOOR + 2.6, -13.5, -125, 12);
		look(folder, "long", -84, 88, 84, 20, 24);
		look(folder, "long_break", -98, 69, 114, 30, 8);
		int[] pods = DarkShip.chests().get(1), top = DarkShip.chests().get(3);
		look(folder, "long_inside", pods[0] + 0.5, pods[1] + 1.6, pods[2] + 0.5, -56, 5);
		look(folder, "sword", 60, 80, 60, 236, -10);
		look(folder, "sword_top", top[0] + 0.5, top[1] + 3.6, top[2] + 0.5, 100, 20);
		look(folder, "rift", 60, 40, 62, 60, -4);
	}

	/** Rays through the blocks. */
	private static void look(String folder, String name, double ex, double ey, double ez, double yaw, double pitch) throws Exception {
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
			double tx = ((dx > 0 ? bx + 1 : bx) - ex) / dx, ty = ((dy > 0 ? by + 1 : by) - ey) / dy, tz = ((dz > 0 ? bz + 1 : bz) - ez) / dz, far = 0, near = Math.acos(Math.clamp(-dz * 0.9 + dy * 0.436, -1, 1));
			int sky = mix(0x7C7F88, 0x24262C, Math.clamp(dy * 2.2, 0, 1)), colour = Math.abs(near - 0.135) < 0.012 ? 0xF0F4FF : near < 0.13 ? 0x08080A : sky;
			while (far < 330) {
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
				if (Math.abs(bx) >= HALF || Math.abs(bz) >= HALF || by < SvartalfPlan.LOWEST) break;
				Mat mat = at(bx, by, bz);
				if (mat == Mat.AIR) continue;
				boolean bright = mat == Mat.VEIN || mat == Mat.LIGHT || mat == Mat.HEART || mat == Mat.LAMP || mat == Mat.SHIP_LAMP || mat == Mat.CANDLES || mat == Mat.ALTAR;
				int c = bright ? COLOURS.get(mat) : shade(COLOURS.get(mat), 1.6 * (face == 1 ? dy < 0 ? 1.05 : 0.5 : face == 0 ? 0.65 : 0.82));
				double fog = 1 - Math.exp(-far / 260);
				colour = mix(c, 0x6A6D76, fog * fog);
				break;
			}
			image.setRGB(i, j, colour);
		}
		ImageIO.write(image, "png", new File(folder, "svartalf_" + name + ".png"));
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

	/** Enough of them to see where one goes, not enough to light it all. */
	@Test
	void aFewLowLightsStillBurnInTheWrecks() {
		int lying = 0, standing = 0;
		for (int x = -190; x < 130; x++) for (int z = -10; z < 230; z++) {
			SvartalfPlan.Column column = SvartalfPlan.column(x, z);
			for (int y = SvartalfPlan.LOWEST + 1; y <= column.top(); y++) if (column.at(y) == SvartalfPlan.Mat.GLIM) {
				assertTrue(!column.at(y - 1).open(), "it stands on something");
				if (x < 0) lying++;
				else standing++;
			}
		}
		assertTrue(lying >= 8 && lying <= 24, lying + " in the two that lie");
		assertTrue(standing >= 2 && standing <= 6, standing + " in the one that stands");
	}
}
