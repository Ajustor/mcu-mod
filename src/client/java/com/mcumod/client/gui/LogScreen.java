package com.mcumod.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** What a machine kept, to read: a title and a few entries, on the same sheet as the journal. */
public class LogScreen extends Screen {

	private static final int WIDTH = 270, HEIGHT = 214, ENTRIES = 4;

	private final String key;

	/** @param place its texts are {@code log.mcu.<place>}, {@code .1}, {@code .2}... */
	public LogScreen(String place) {
		super(Component.translatable("log.mcu." + place));
		this.key = "log.mcu." + place;
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return Math.max(2, (height - HEIGHT) / 2);
	}

	@Override
	protected void init() {
		addRenderableWidget(new Sheet.Press(left() + WIDTH - 92, top() + HEIGHT - 25, 78, 16, Component.translatable("gui.done"), 0, b -> onClose()));
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		Sheet.sheet(g, left(), top(), WIDTH, HEIGHT);
		Sheet.title(g, font, title, left() + 12, top() + 10, WIDTH - 36, Sheet.INK);
		int y = top() + 31;
		for (int i = 1; i <= ENTRIES; i++) {
			g.text(font, Component.translatable(key + "." + i + ".when"), left() + 12, y, Sheet.SOFT, false);
			y += 10;
			y += Sheet.paragraph(g, font, Component.translatable(key + "." + i), left() + 12, y, WIDTH - 24, 40, Sheet.INK) + 5;
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
