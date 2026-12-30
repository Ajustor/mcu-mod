package com.mcumod.client.render;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class LineCutTest {

	private static final List<float[]> SQUARE = List.of(new float[]{0, 0, 0, 0, 0}, new float[]{1, 0, 0, 1, 0}, new float[]{1, 1, 0, 1, 1}, new float[]{0, 1, 0, 0, 1});

	private static float area(List<float[]> corners) {
		float sum = 0;
		for (int i = 0; i < corners.size(); i++) {
			float[] a = corners.get(i), b = corners.get((i + 1) % corners.size());
			sum += a[0] * b[1] - b[0] * a[1];
		}
		return sum / 2;
	}

	/** Both sides together are the whole of it, facing the same way. */
	@Test
	void nothingIsLostNorTurned() {
		List<float[]> slanted = List.of(new float[]{0.5f, 0, 0, 0, 0}, new float[]{1, 0.5f, 0, 1, 0}, new float[]{0.5f, 1, 0, 1, 1}, new float[]{0, 0.5f, 0, 0, 1});
		for (List<float[]> face : List.of(SQUARE, slanted)) for (float at = -0.2f; at < 1.3f; at += 0.1f) {
			float painted = area(LineCut.cut(face, at, true)), bare = area(LineCut.cut(face, at, false));
			assertTrue(painted >= 0 && bare >= 0);
			assertEquals(area(face), painted + bare, 1e-5f);
		}
		assertTrue(LineCut.cut(SQUARE, 2f, true).isEmpty());
		assertEquals(SQUARE, LineCut.cut(SQUARE, 2f, false));
	}

	/** What is drawn on it stays where it was. */
	@Test
	void thePictureStaysInPlace() {
		for (float[] corner : LineCut.cut(SQUARE, 0.3f, true)) {
			assertTrue(corner[0] >= 0.3f - 1e-6f);
			assertEquals(corner[0], corner[3], 1e-6f);
			assertEquals(corner[1], corner[4], 1e-6f);
		}
	}

	@Test
	void quadsCoverItAll() {
		List<float[]> five = LineCut.cut(List.of(new float[]{0, 0.5f, 0, 0, 0}, new float[]{0.5f, 0, 0, 0, 0}, new float[]{1, 0.5f, 0, 0, 0}, new float[]{0.5f, 1, 0, 0, 0}), 0.2f, true);
		assertEquals(5, five.size());
		List<float[]> quads = LineCut.quads(five);
		assertEquals(8, quads.size());
		assertEquals(area(five), area(quads.subList(0, 4)) + area(quads.subList(4, 8)), 1e-6f);
		assertEquals(4, LineCut.quads(five.subList(0, 3)).size());
	}
}
