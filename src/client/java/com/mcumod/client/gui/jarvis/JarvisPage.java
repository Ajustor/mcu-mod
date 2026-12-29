package com.mcumod.client.gui.jarvis;

import com.mcumod.client.gui.Sheet;
import com.mcumod.phases.stark.jarvis.JarvisPayloads.View;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;

/**
 * One tab of the screen of a server. What it shows is only what the server said last; what the player is changing stays in its fields, which are
 * made once and put on the screen again by {@link #arrange} whenever there is something else to show.
 */
abstract class JarvisPage {

	static final int WIDTH = 288, HEIGHT = 165;
	static final int GREEN = 0xFF7FC98A;

	final JarvisServerScreen screen;
	final Font font = Minecraft.getInstance().font;
	/** Its corner on the screen. */
	int x, y;

	JarvisPage(JarvisServerScreen screen) {
		this.screen = screen;
	}

	abstract Component title();

	/** Hands its widgets to {@link JarvisServerScreen#take}, in the order of the keyboard. It draws them itself. */
	abstract void arrange();

	abstract void draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta);

	/** Its tab was chosen. */
	void opened() {
	}

	/** The server has said something new; with an answer to what was asked, if it was. */
	void told(View now) {
	}

	/** Also when another tab is shown. */
	void tick() {
	}

	void wheel(double mouseX, double mouseY, double down) {
	}

	/** On none of its widgets. */
	void clickedAside(double mouseX, double mouseY) {
	}

	/** @return whether there was something to close before the screen */
	boolean escape() {
		return false;
	}

	/** @return false to stay, having asked whether what was not saved may be lost */
	boolean mayLeave() {
		return true;
	}

	/** The screen goes away: what waits to be asked is asked now. */
	void leave() {
	}

	/** The keyboard has gone to one of its widgets. */
	void focused(GuiEventListener widget) {
	}

	// ------------------------------------------------------------------------------------------------ to draw with

	/** Cut if it is too long, and whole under the mouse then. */
	void line(GuiGraphicsExtractor g, Component text, int x, int y, int width, int color, int mouseX, int mouseY) {
		boolean fits = font.width(text) <= width;
		g.text(font, fits ? text : Component.literal(DeviceRows.cut(Told.plain(text), width, font::width)).withStyle(text.getStyle()), x, y, color, false);
		if (!fits && mouseX >= x && mouseX < x + width && mouseY >= y - 2 && mouseY < y + 10 && g.containsPointInScissor(mouseX, mouseY)) tip(g, List.of(text), mouseX, mouseY);
	}

	void tip(GuiGraphicsExtractor g, List<Component> lines, int mouseX, int mouseY) {
		g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
	}

	/** At the right of what slides, while there is more than it can show. */
	static void mark(GuiGraphicsExtractor g, Pane pane) {
		if (pane.most() == 0) return;
		int[] mark = pane.mark();
		g.fill(pane.x() + pane.width() - 2, pane.y() + mark[1], pane.x() + pane.width(), pane.y() + mark[1] + mark[0], Sheet.SOFT);
	}

	static void open(GuiGraphicsExtractor g, Pane pane) {
		pane.step(net.minecraft.util.Util.getMillis());
		g.enableScissor(pane.x(), pane.y(), pane.x() + pane.width(), pane.y() + pane.height());
	}

	static void close(GuiGraphicsExtractor g, Pane pane) {
		g.disableScissor();
		mark(g, pane);
	}
}
