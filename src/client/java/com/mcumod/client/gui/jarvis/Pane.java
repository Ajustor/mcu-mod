package com.mcumod.client.gui.jarvis;

/** A window on something higher than it, which slides to where it is asked to go. Nothing is drawn here, unit-tested. */
final class Pane {

	/** Milliseconds in which it makes most of the way. */
	private static final double PACE = 45;

	private int x, y, width, height, content;
	private double at, to;
	private long last;

	void place(int x, int y, int width, int height) {
		this.x = x;
		this.y = y;
		this.width = width;
		this.height = height;
		hold();
	}

	/** How high what it shows is: it never goes beyond the end. */
	void content(int content) {
		this.content = content;
		hold();
	}

	private void hold() {
		at = Math.clamp(at, 0, most());
		to = Math.clamp(to, 0, most());
	}

	int most() {
		return Math.max(0, content - height);
	}

	int x() {
		return x;
	}

	int y() {
		return y;
	}

	int width() {
		return width;
	}

	int height() {
		return height;
	}

	/** What is at its top. */
	int at() {
		return (int) Math.round(at);
	}

	/** On the screen, for something that far down. */
	int screen(int down) {
		return y - at() + down;
	}

	boolean contains(double mouseX, double mouseY) {
		return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}

	/** Back to the beginning, at once. */
	void top() {
		at = to = 0;
	}

	void by(double down) {
		to = Math.clamp(to + down, 0, most());
	}

	/** What it shows has moved by that much: it follows at once, and nothing seems to move. */
	void follow(int moved) {
		at += moved;
		to += moved;
		hold();
	}

	/** Goes no further than it takes to show all of that, its top if it is too high. */
	void reveal(int from, int tall) {
		if (from + tall > to + height) to = from + tall - height;
		if (from < to) to = from;
		hold();
	}

	void step(long now) {
		double gone = Math.clamp(now - last, 0, 100);
		last = now;
		at += (to - at) * (1 - Math.exp(-gone / PACE));
		if (Math.abs(to - at) < 0.5) at = to;
	}

	/** Of the mark at its side: how long, then how far down. */
	int[] mark() {
		int tall = Math.max(8, height * height / Math.max(height, content));
		return new int[] {tall, most() == 0 ? 0 : (int) Math.round((height - tall) * at / most())};
	}
}
