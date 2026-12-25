package com.mcumod.core.hud;

import java.util.List;

/** Where to put a column of cells on the right edge when something else is drawn there already. */
public final class HudSpace {

	private static final int GAP = 4;

	/** @param right, bottom just outside of it */
	public record Area(int left, int top, int right, int bottom) {
		boolean meets(int x, int y, int width, int height) {
			return x < right + GAP && x + width > left - GAP && y < bottom + GAP && y + height > top - GAP;
		}
	}

	public record Spot(int x, int y) {
	}

	private HudSpace() {
	}

	/** On the right edge: in the middle, or as close to it as what is taken allows; failing that, one step to the left. */
	public static Spot column(int screenWidth, int screenHeight, int width, int height, List<Area> taken) {
		int middle = (screenHeight - height) / 2, lowest = Math.max(0, screenHeight - height);
		int x = screenWidth - width;
		for (int tries = 0; tries <= taken.size(); tries++) {
			for (int off = 0; off <= screenHeight; off++) {
				if (middle + off <= lowest && free(x, middle + off, width, height, taken)) return new Spot(x, middle + off);
				if (middle - off >= 0 && free(x, middle - off, width, height, taken)) return new Spot(x, middle - off);
			}
			int at = x, y = Math.max(0, middle);
			int left = taken.stream().filter(area -> area.meets(at, y, width, height)).mapToInt(Area::left).min().orElse(at);
			if (left - GAP - width < screenWidth / 2) break;
			x = Math.min(x - 1, left - GAP - width);
		}
		return new Spot(screenWidth - width, middle);
	}

	private static boolean free(int x, int y, int width, int height, List<Area> taken) {
		return taken.stream().noneMatch(area -> area.meets(x, y, width, height));
	}
}
