package com.mcumod.client.gui;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillTree;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/**
 * The common look of the screens and of the ability bar: a workshop sheet, plain, with two corners cut off. Greys for what
 * is there, white for what is pointed at, and one colour, the hero's, for what one has. No glow, no ornament.
 */
public final class Sheet {

	public static final int PAPER = 0xF6111B26;
	public static final int WELL = 0xFF0B1219;
	public static final int HOVER = 0xFF1A2733;
	public static final int EDGE = 0xFF33495C;
	public static final int FAINT = 0xFF2A3B4A;
	public static final int PLAN = 0xFF1D2F40;
	public static final int INK = 0xFFC9D3DC;
	public static final int SOFT = 0xFF7B8C9B;
	public static final int WHITE = 0xFFFFFFFF;
	public static final int REFUSED = 0xFFE0705F;
	/** Of the corners of a sheet. */
	public static final int CUT = 12;

	private Sheet() {
	}

	public static void sheet(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		sheet(g, x, y, w, h, CUT);
	}

	public static void sheet(GuiGraphicsExtractor g, int x, int y, int w, int h, int cut) {
		plate(g, x, y, w, h, PAPER, cut, cut);
		frame(g, x, y, w, h, EDGE, cut, cut);
	}

	/** Filled, without the top right and the bottom left corners. */
	public static void plate(GuiGraphicsExtractor g, int x, int y, int w, int h, int color, int topRight, int bottomLeft) {
		for (int i = 0; i < topRight; i++) g.fill(x, y + i, x + w - topRight + i, y + i + 1, color);
		g.fill(x, y + topRight, x + w, y + h - bottomLeft, color);
		for (int i = 0; i < bottomLeft; i++) g.fill(x + i + 1, y + h - bottomLeft + i, x + w, y + h - bottomLeft + i + 1, color);
	}

	public static void frame(GuiGraphicsExtractor g, int x, int y, int w, int h, int color, int topRight, int bottomLeft) {
		g.fill(x, y, x + w - topRight, y + 1, color);
		g.fill(x + bottomLeft, y + h - 1, x + w, y + h, color);
		g.fill(x, y + 1, x + 1, y + h - bottomLeft, color);
		g.fill(x + w - 1, y + topRight, x + w, y + h - 1, color);
		for (int i = 0; i < topRight; i++) g.fill(x + w - topRight + i, y + i, x + w - topRight + i + 1, y + i + 1, color);
		for (int i = 0; i < bottomLeft; i++) g.fill(x + i, y + h - bottomLeft + i, x + i + 1, y + h - bottomLeft + i + 1, color);
	}

	/** A square that holds something, underlined when it does. */
	public static void well(GuiGraphicsExtractor g, int x, int y, int size, int edge, int under) {
		g.fill(x, y, x + size, y + size, WELL);
		g.outline(x, y, size, size, edge);
		g.fill(x, y + size - 1, x + size, y + size + 1, under);
	}

	/** On the edge of a map, towards something out of sight: {@code dx} or {@code dy} is 1 or -1. */
	public static void arrow(GuiGraphicsExtractor g, int x, int y, int w, int h, int dx, int dy, int color, boolean hovered) {
		g.fill(x, y, x + w, y + h, hovered ? HOVER : WELL);
		g.outline(x, y, w, h, hovered ? WHITE : EDGE);
		int middleX = x + w / 2, middleY = y + h / 2;
		for (int i = 0; i < 4; i++) {
			int along = 2 - i; // from the point backwards
			if (dx != 0) g.fill(middleX + dx * along, middleY - i, middleX + dx * along + 1, middleY + i + 1, color);
			else g.fill(middleX - i, middleY + dy * along, middleX + i + 1, middleY + dy * along + 1, color);
		}
	}

	/** Seven by eight, on a ground that cuts it out of what is behind. */
	public static void padlock(GuiGraphicsExtractor g, int x, int y, int color, int ground) {
		g.fill(x - 1, y - 1, x + 8, y + 9, ground);
		g.fill(x + 2, y, x + 5, y + 1, color);
		g.fill(x + 1, y + 1, x + 2, y + 3, color);
		g.fill(x + 5, y + 1, x + 6, y + 3, color);
		g.fill(x, y + 3, x + 7, y + 8, color);
		g.fill(x + 3, y + 5, x + 4, y + 7, ground);
	}

	/** A colour of a hero, half way to the paper. */
	public static int dim(int color) {
		int mixed = 0xFF000000;
		for (int shift = 0; shift < 24; shift += 8) mixed |= ((color >> shift & 0xFF) + (PAPER >> shift & 0xFF)) / 2 << shift;
		return mixed;
	}

	/** The object of a hero, drawn as on a plan: {@code textures/gui/blueprint/<name>.png}. */
	public static void plan(GuiGraphicsExtractor g, String name, int x, int y) {
		g.blit(RenderPipelines.GUI_TEXTURED, McuMod.id("textures/gui/blueprint/" + name + ".png"), x, y, 0f, 0f, 96, 80, 96, 80, 96, 80, PLAN);
	}

	/** At twice the size, or less for it to fit. */
	public static void title(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int width, int color) {
		float scale = Math.min(2f, width / (float) font.width(text));
		g.pose().pushMatrix();
		g.pose().translate(x, y + 8 - 4 * scale);
		g.pose().scale(scale);
		g.text(font, text, 0, 0, color);
		g.pose().popMatrix();
	}

	/** Wrapped, and smaller when it would not fit. Returns the height it takes. */
	public static int paragraph(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int width, int height, int color) {
		int whole = Math.max(4, Minecraft.getInstance().getWindow().getGuiScale()), step = whole; // whole pixels
		while (step * 2 > whole && step > 2 && font.split(text, width * whole / step).size() * 10 * step > height * whole) step--;
		float scale = step / (float) whole;
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale);
		int line = 0;
		for (var row : font.split(text, width * whole / step)) {
			g.text(font, row, 0, line, color, false);
			line += 10;
		}
		g.pose().popMatrix();
		return Math.round(line * scale);
	}

	/** Of the same text on lines of that width, at its size or at the first one smaller. */
	public static int height(Font font, Component text, int width, boolean smaller) {
		int whole = Math.max(4, Minecraft.getInstance().getWindow().getGuiScale()), step = smaller ? whole - 1 : whole;
		return Math.ceilDiv(font.split(text, width * whole / step).size() * 10 * step, whole);
	}

	/** On one line, cut short with an ellipsis when it would not fit. */
	public static String fit(Font font, Component text, int width) {
		String all = text.getString();
		return font.width(all) <= width ? all : font.plainSubstrByWidth(all, width - font.width("…")).stripTrailing() + "…";
	}

	/** The colour of the hero an ability belongs to; grey for that of an object. */
	public static int color(AbilityId ability) {
		SkillNode node = SkillTree.forAbility(ability);
		HeroPath path = node == null ? null : HeroPath.byId(node.path());
		Player player = Minecraft.getInstance().player;
		return path == null ? SOFT : (player == null ? path : path.as(HeroPowers.serum(player))).color();
	}

	/** Text on a plate, dark on the colour: the one thing to press on a sheet. */
	public static void key(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int w, int h, int color, boolean hovered) {
		plate(g, x, y, w, h, hovered ? WHITE : color, 4, 0);
		g.text(font, text, x + (w - font.width(text)) / 2, y + (h - 8) / 2 + 1, 0xFF10161C, false);
	}

	/** A button of the game in the look of the sheets: filled with a colour, or outlined. */
	public static final class Press extends Button {

		/** 0: outlined. */
		public int color;
		/** Of the text, when outlined. */
		public int ink = INK;

		public Press(int x, int y, int w, int h, Component text, int color, OnPress onPress) {
			super(x, y, w, h, text, onPress, DEFAULT_NARRATION);
			this.color = color;
		}

		@Override
		protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
			Font font = Minecraft.getInstance().font;
			if (color != 0) {
				key(g, font, getMessage(), getX(), getY(), width, height, color, isHoveredOrFocused());
				return;
			}
			plate(g, getX(), getY(), width, height, isHoveredOrFocused() ? HOVER : WELL, 4, 0);
			frame(g, getX(), getY(), width, height, isHoveredOrFocused() ? WHITE : EDGE, 4, 0);
			String text = font.plainSubstrByWidth(getMessage().getString(), width - 6);
			g.text(font, text, getX() + (width - font.width(text)) / 2, getY() + (height - 8) / 2, ink, false);
		}
	}
}
