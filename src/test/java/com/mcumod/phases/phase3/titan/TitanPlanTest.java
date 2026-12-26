package com.mcumod.phases.phase3.titan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.phase3.titan.TitanPlan.Mat;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class TitanPlanTest {

	private static final Map<Mat, Integer> COLOURS = Map.ofEntries(Map.entry(Mat.BEDROCK, 0), Map.entry(Mat.ROCK, 0x8E4B2E), Map.entry(Mat.SAND, 0xBE6621), Map.entry(Mat.SANDSTONE, 0xB5611F),
			Map.entry(Mat.BAND, 0xA15325), Map.entry(Mat.BAND_DARK, 0x6B4030), Map.entry(Mat.RUBBLE, 0x89684F), Map.entry(Mat.WALL, 0xD1B2A1), Map.entry(Mat.WALL_WORN, 0xB59A80), Map.entry(Mat.TRIM, 0x4D3323),
			Map.entry(Mat.FLOOR, 0x8E6A4F), Map.entry(Mat.PAVING, 0x89684F), Map.entry(Mat.INLAY, 0xD1B2A1), Map.entry(Mat.DARK_INLAY, 0x333338), Map.entry(Mat.IRON, 0x36363B), Map.entry(Mat.IRON_WORN, 0x5A4640),
			Map.entry(Mat.PADDLE, 0x9B7A62), Map.entry(Mat.AXLE, 0x222226), Map.entry(Mat.MOON, 0xA0A0A4), Map.entry(Mat.MOON_DARK, 0x55555A), Map.entry(Mat.HULL, 0x4F9983), Map.entry(Mat.HULL_WORN, 0x6B9A72),
			Map.entry(Mat.FRAME, 0x26262C), Map.entry(Mat.DECK, 0x5C5C66), Map.entry(Mat.LAMP, 0xE0FFF0));

	/** First free block above the ground, seen from low down. */
	private static int stand(int x, int z) {
		TitanPlan.Column column = TitanPlan.column(x, z);
		int y = TitanPlan.GROUND - 12;
		while (column.at(y) != Mat.AIR) y++;
		return y;
	}

	@Test
	void theSquareIsFlatAndEmpty() {
		for (int x = -TitanPlan.DIAL; x <= TitanPlan.DIAL; x++) for (int z = -TitanPlan.DIAL; z <= TitanPlan.DIAL; z++) {
			if (Math.hypot(x, z) > TitanPlan.DIAL) continue;
			TitanPlan.Column column = TitanPlan.column(x, z);
			assertEquals(TitanPlan.GROUND, stand(x, z), x + " " + z);
			for (int y = TitanPlan.GROUND; y <= TitanPlan.HIGHEST; y++) assertEquals(Mat.AIR, column.at(y), x + " " + y + " " + z);
		}
	}

	@Test
	void shipsComeDownThroughClearAir() {
		for (int x = -16; x <= 16; x++) for (int z = TitanPlan.LAND_Z - 16; z <= TitanPlan.LAND_Z + 16; z++) {
			TitanPlan.Column column = TitanPlan.column(TitanPlan.LAND_X + x, z);
			if (Math.hypot(x, z - TitanPlan.LAND_Z) < 14) assertTrue(Math.abs(stand(x, z) - TitanPlan.GROUND) <= 1, x + " " + z);
			for (int y = TitanPlan.GROUND + 4; y <= TitanPlan.HIGHEST; y++) assertEquals(Mat.AIR, column.at(y), x + " " + y + " " + z);
		}
	}

	/** On foot, with steps of a block, from where one lands to every chest. */
	@Test
	void oneWalksToEveryChest() {
		java.util.Set<Long> seen = new java.util.HashSet<>();
		java.util.ArrayDeque<int[]> next = new java.util.ArrayDeque<>();
		Map<Long, TitanPlan.Column> columns = new java.util.HashMap<>();
		next.add(new int[]{TitanPlan.LAND_X, TitanPlan.GROUND, TitanPlan.LAND_Z});
		while (!next.isEmpty()) {
			int[] at = next.poll();
			if (at[0] < -130 || at[0] > 10 || at[2] < 20 || at[2] > 120 || !seen.add(key(at[0], at[1], at[2]))) continue;
			for (int[] way : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				int x = at[0] + way[0], z = at[2] + way[1];
				TitanPlan.Column column = columns.computeIfAbsent(key(x, 0, z), k -> TitanPlan.column(x, z));
				for (int y = at[1] + 1; y >= at[1] - 3; y--) {
					if (column.at(y) != Mat.AIR || column.at(y + 1) != Mat.AIR || column.at(y - 1) == Mat.AIR) continue;
					next.add(new int[]{x, y, z});
				}
			}
		}
		assertEquals(4, TitanPlan.Wreck.chests().size());
		for (int[] chest : TitanPlan.Wreck.chests()) assertTrue(seen.contains(key(chest[0], chest[1], chest[2])), "no way to " + chest[0] + " " + chest[1] + " " + chest[2]);
	}

	private static long key(int x, int y, int z) {
		return (x + 4096L) << 40 | (z + 4096L) << 16 | y;
	}

	/** Views of the plan without the game: {@code TITAN_PREVIEW=<folder> ./gradlew test --tests *TitanPlan*}. */
	@Test
	void preview() throws Exception {
		String folder = System.getenv("TITAN_PREVIEW");
		if (folder == null) return;
		int half = 260;
		TitanPlan.Column[][] land = new TitanPlan.Column[half * 2][half * 2];
		long start = System.nanoTime();
		long blocks = 0;
		for (int x = 0; x < half * 2; x++) for (int z = 0; z < half * 2; z++) {
			land[x][z] = TitanPlan.column(x - half, z - half);
			for (int y = TitanPlan.LOWEST; y <= land[x][z].top(); y++) if (land[x][z].at(y) != Mat.AIR) blocks++;
		}
		System.out.println("[titan] " + (System.nanoTime() - start) / 1e6 / (half * half * 4 / 256.0) + " ms per chunk, " + blocks + " blocks");
		BufferedImage map = new BufferedImage(half * 2, half * 2, BufferedImage.TYPE_INT_RGB);
		for (int x = 0; x < half * 2; x++) for (int z = 0; z < half * 2; z++) {
			int y = land[x][z].top();
			while (land[x][z].at(y) == Mat.AIR) y--;
			map.setRGB(x, z, shade(COLOURS.get(land[x][z].at(y)), 0.55 + (y - 40) / 130.0));
		}
		ImageIO.write(map, "png", new File(folder, "titan_map.png"));
		look(land, half, folder, "dial", 0, 74, 100, 180, 2);
		look(land, half, folder, "city", 60, 120, 30, 200, 12);
		look(land, half, folder, "wreck", -45, 82, 100, 125, 14);
		look(land, half, folder, "wreck_door", -52, 68, 73, 95, 2);
		look(land, half, folder, "east", 40, 80, 60, 235, 0);
		look(land, half, folder, "sky", 30, 230, 200, 195, 38);
	}

	/** Rays through the blocks. */
	private static void look(TitanPlan.Column[][] land, int half, String folder, String name, double ex, double ey, double ez, double yaw, double pitch) throws Exception {
		int w = 640, h = 360;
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
			double tx = ((dx > 0 ? bx + 1 : bx) - ex) / dx, ty = ((dy > 0 ? by + 1 : by) - ey) / dy, tz = ((dz > 0 ? bz + 1 : bz) - ez) / dz, far = 0;
			int colour = 0xD79A5C;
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
				if (bx < -half || bz < -half || bx >= half || bz >= half || by < TitanPlan.LOWEST) break;
				Mat mat = by > TitanPlan.HIGHEST ? Mat.AIR : land[bx + half][bz + half].at(by);
				if (mat == Mat.AIR) continue;
				int c = shade(COLOURS.get(mat), face == 1 ? dy < 0 ? 1.05 : 0.5 : face == 0 ? 0.65 : 0.82);
				double fog = 1 - Math.exp(-far / 260);
				colour = mix(c, 0xD79A5C, fog * fog);
				break;
			}
			image.setRGB(i, j, colour);
		}
		ImageIO.write(image, "png", new File(folder, "titan_" + name + ".png"));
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
