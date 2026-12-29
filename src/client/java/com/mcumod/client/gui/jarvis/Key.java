package com.mcumod.client.gui.jarvis;

import com.mcumod.client.gui.Sheet;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** Something to press, in the look of {@link Sheet.Press}; one in a list is only there while the list shows it. */
class Key extends AbstractButton {

	interface Look {
		void draw(GuiGraphicsExtractor g, Key key, boolean lit);
	}

	/** On the colour of a key. */
	static final int DARK = 0xFF10161C;

	private final Runnable press;
	/** 0: outlined; then what it is written in, 0 for the usual. */
	int color, ink;
	/** The list it is in; null for none. */
	Pane pane;
	Pictogram icon;
	private Look look = Key::plain;

	Key(int width, int height, Component text, Runnable press) {
		super(0, 0, width, height, text);
		this.press = press;
	}

	Key in(Pane pane) {
		this.pane = pane;
		return this;
	}

	Key icon(Pictogram icon) {
		this.icon = icon;
		return this;
	}

	Key look(Look look) {
		this.look = look;
		return this;
	}

	void place(int x, int y) {
		setX(x);
		setY(y);
	}

	/** Pointed at by the mouse, or by the keyboard: a click does not leave it lit. */
	boolean isLit() {
		return isHovered() || isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
	}

	@Override
	public boolean isMouseOver(double mouseX, double mouseY) {
		return super.isMouseOver(mouseX, mouseY) && (pane == null || pane.contains(mouseX, mouseY));
	}

	@Override
	public void onPress(InputWithModifiers input) {
		press.run();
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		look.draw(g, this, isLit());
	}

	private static void plain(GuiGraphicsExtractor g, Key key, boolean lit) {
		Font font = Minecraft.getInstance().font;
		int x = key.getX(), y = key.getY(), w = key.getWidth(), h = key.getHeight(), ink = key.color != 0 ? DARK : key.ink != 0 ? key.ink : Sheet.INK;
		if (key.color != 0) Sheet.plate(g, x, y, w, h, lit ? Sheet.WHITE : key.color, 4, 0);
		else {
			Sheet.plate(g, x, y, w, h, lit ? Sheet.HOVER : Sheet.WELL, 4, 0);
			Sheet.frame(g, x, y, w, h, lit ? Sheet.WHITE : Sheet.EDGE, 4, 0);
		}
		String whole = key.icon != null && w < 20 ? "" : key.getMessage().getString();
		int taken = key.icon == null || whole.isEmpty() ? 0 : key.icon.width() + 4;
		String text = DeviceRows.cut(whole, w - 6 - taken, font::width);
		int from = x + (w - taken - font.width(text)) / 2;
		if (whole.isEmpty() && key.icon != null) key.icon.draw(g, x, y, w, h, ink);
		else if (key.icon != null) key.icon.draw(g, from, y, key.icon.width(), h, ink);
		g.text(font, text, from + taken, y + (h - 8) / 2, ink, false);
		if (key.isHovered() && !text.equals(whole)) g.setComponentTooltipForNextFrame(font, List.of(key.getMessage()), x + 4, y);
	}

	/** A row with nothing to open is only a row, not something refused. */
	@Override
	protected void handleCursor(GuiGraphicsExtractor g) {
		if (isActive()) super.handleCursor(g);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput out) {
		defaultButtonNarrationText(out);
	}
}
