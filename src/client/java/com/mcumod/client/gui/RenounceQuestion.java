package com.mcumod.client.gui;

import com.mcumod.core.progression.HeroPath;
import com.mcumod.phases.RenounceRules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/**
 * Asked over the skill screen before a power is given up: what leaves, what stays, how it comes back. To give nothing up is what every key does; the
 * other button only answers once the question has been there for a while, and only the server decides.
 */
final class RenounceQuestion {

	private static final int MARGIN = 10, GAP = 4, BUTTON = 17, BETWEEN = 8;
	/** Kept free for the answer of the server: two lines. */
	private static final int ANSWER = 22;

	final HeroPath hero;
	private final Component name;
	private final long since = Util.getMillis();
	private boolean sent;
	private Component refused;
	private int x, y, w, h;

	/** @param hero as this player is one: a Red Skull is no Captain America */
	RenounceQuestion(HeroPath hero, Component name) {
		this.hero = hero;
		this.name = name;
	}

	private List<Component> said() {
		String own = "renounce.mcu." + hero.id();
		List<Component> all = new ArrayList<>();
		all.add(Component.translatable("screen.mcu.renounce_goes"));
		all.add(Component.translatable("screen.mcu.renounce_kept"));
		all.add(Component.translatable(Language.getInstance().has(own + ".items") ? own + ".items" : "screen.mcu.renounce_items"));
		all.add(Component.translatable("screen.mcu.renounce_again", Component.translatable(own)));
		return all;
	}

	/** In the middle of that sheet, never larger. */
	void draw(GuiGraphicsExtractor g, Font font, int left, int top, int width, int height, int mouseX, int mouseY) {
		g.nextStratum();
		g.fill(left + 1, top + 1, left + width - 1, top + height - 1, 0xA0060A0E);
		w = Math.min(300, width - 20);
		int inside = w - 2 * MARGIN, fixed = MARGIN + 22 + 14 + ANSWER + BUTTON + MARGIN;
		List<Component> said = said();
		boolean smaller = fixed + heightOf(font, said, inside, false) > height - 8;
		h = Math.min(height - 8, fixed + heightOf(font, said, inside, smaller));
		x = left + (width - w) / 2;
		y = top + (height - h) / 2;
		Sheet.sheet(g, x, y, w, h);
		Sheet.title(g, font, name, x + MARGIN, y + MARGIN, inside - 12, hero.color());
		int line = y + MARGIN + 22;
		g.text(font, Component.translatable("screen.mcu.renounce_ask"), x + MARGIN, line, Sheet.WHITE);
		line += 14;
		for (Component one : said) line += Sheet.paragraph(g, font, one, x + MARGIN, line, inside, Sheet.height(font, one, inside, smaller), Sheet.INK) + GAP;
		if (refused != null) Sheet.paragraph(g, font, refused, x + MARGIN, buttonY() - ANSWER + 2, inside, ANSWER - 4, Sheet.REFUSED);

		Sheet.key(g, font, Component.translatable("gui.cancel"), x + MARGIN, buttonY(), buttonWidth(), BUTTON, hero.color(), onCancel(mouseX, mouseY));
		boolean ready = isReady(), pointed = ready && onConfirm(mouseX, mouseY);
		int tone = !ready ? Sheet.FAINT : pointed ? Sheet.WHITE : Sheet.REFUSED;
		Sheet.plate(g, confirmX(), buttonY(), buttonWidth(), BUTTON, Sheet.WELL, 4, 0);
		Sheet.frame(g, confirmX(), buttonY(), buttonWidth(), BUTTON, tone, 4, 0);
		Component yes = Component.translatable("screen.mcu.renounce");
		g.text(font, yes, confirmX() + (buttonWidth() - font.width(yes)) / 2, buttonY() + 5, ready ? tone : Sheet.SOFT, false);
	}

	private static int heightOf(Font font, List<Component> said, int width, boolean smaller) {
		return said.stream().mapToInt(one -> Sheet.height(font, one, width, smaller) + GAP).sum();
	}

	private int buttonWidth() {
		return (w - 2 * MARGIN - BETWEEN) / 2;
	}

	private int buttonY() {
		return y + h - MARGIN - BUTTON;
	}

	private int confirmX() {
		return x + MARGIN + buttonWidth() + BETWEEN;
	}

	private boolean on(double mx, double my, int from) {
		return mx >= from && mx < from + buttonWidth() && my >= buttonY() && my < buttonY() + BUTTON;
	}

	boolean onCancel(double mx, double my) {
		return on(mx, my, x + MARGIN);
	}

	private boolean onConfirm(double mx, double my) {
		return on(mx, my, confirmX());
	}

	/** It has been there long enough, and nothing is on its way to the server. */
	boolean isReady() {
		return !sent && RenounceRules.isArmed(Util.getMillis() - since);
	}

	/** Whether that click says yes: once, until the server has answered. */
	boolean confirms(double mx, double my) {
		if (!isReady() || !onConfirm(mx, my)) return false;
		sent = true;
		refused = null;
		return true;
	}

	void refuse(Component why) {
		sent = false;
		refused = why;
	}

	Component refused() {
		return refused;
	}

	int[] centreOfCancel() {
		return new int[]{x + MARGIN + buttonWidth() / 2, buttonY() + BUTTON / 2};
	}

	int[] centreOfConfirm() {
		return new int[]{confirmX() + buttonWidth() / 2, buttonY() + BUTTON / 2};
	}
}
