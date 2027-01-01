package com.mcumod.client.gui.jarvis;

import com.mcumod.phases.stark.jarvis.DeviceKind;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Small drawings in one colour, twelve by twelve at most. */
enum Pictogram {

	/** A lever on its base. */
	RELAY(
			".........##.",
			"........####",
			"........####",
			".......####.",
			"......##....",
			".....##.....",
			"....##......",
			"..########..",
			".##########.",
			".##########.",
			".##########.",
			"............"),
	/** A dial and its needle. */
	SENSOR(
			"............",
			"...######...",
			"..#......#..",
			".#......#.#.",
			"#......##..#",
			"#.....##...#",
			"#....##....#",
			"#....##....#",
			".#........#.",
			".##########.",
			"............",
			"............"),
	/** Somebody in armour, on a stand. */
	STATION(
			"....####....",
			"....#..#....",
			"....####....",
			"..########..",
			"..#.####.#..",
			"..#.####.#..",
			"..#.####.#..",
			"....#..#....",
			"....#..#....",
			"....#..#....",
			"............",
			".##########."),
	SPEAKER(
			"............",
			".....#...#..",
			"....##....#.",
			"...###.#..#.",
			"######..#.#.",
			"######..#.#.",
			"######..#.#.",
			"######..#.#.",
			"...###.#..#.",
			"....##....#.",
			".....#...#..",
			"............"),
	/** A hammer over a table. */
	WORKSHOP(
			"...#####....",
			"..######....",
			"...#####....",
			".....##.....",
			".....##.....",
			".....##.....",
			"............",
			".##########.",
			".##########.",
			"..##....##..",
			"..##....##..",
			"..##....##.."),
	PENCIL(
			".......##.",
			"......####",
			".....#.###",
			"....###.#.",
			"...#####..",
			"..#####...",
			".#####....",
			"#.###.....",
			"#..#......",
			"###......."),
	RUN(
			"#....",
			"##...",
			"###..",
			"####.",
			"###..",
			"##...",
			"#...."),
	BACK(
			"...#....",
			"..##....",
			".#######",
			"########",
			".#######",
			"..##....",
			"...#...."),
	UP(
			"...#...",
			"..###..",
			".#####.",
			"#######"),
	DOWN(
			"#######",
			".#####.",
			"..###..",
			"...#..."),
	CROSS(
			"#...#",
			".#.#.",
			"..#..",
			".#.#.",
			"#...#");

	private final String[] rows;

	Pictogram(String... rows) {
		this.rows = rows;
	}

	static Pictogram of(DeviceKind kind) {
		return switch (kind) {
			case RELAY -> RELAY;
			case SENSOR -> SENSOR;
			case STATION, PLATFORM, RING, POD_STATION, LINE -> STATION;
			case WORKSHOP -> WORKSHOP;
			case SPEAKER, SERVER -> SPEAKER;
		};
	}

	int width() {
		return rows[0].length();
	}

	void draw(GuiGraphicsExtractor g, int x, int y, int color) {
		for (int row = 0; row < rows.length; row++) {
			String line = rows[row];
			for (int from = line.indexOf('#'); from >= 0; ) {
				int to = from;
				while (to < line.length() && line.charAt(to) == '#') to++;
				g.fill(x + from, y + row, x + to, y + row + 1, color);
				from = line.indexOf('#', to);
			}
		}
	}

	/** In the middle of that. */
	void draw(GuiGraphicsExtractor g, int x, int y, int width, int height, int color) {
		draw(g, x + (width - width()) / 2, y + (height - rows.length) / 2, color);
	}
}
