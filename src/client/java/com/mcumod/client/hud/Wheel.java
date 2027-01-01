package com.mcumod.client.hud;

import com.mcumod.McuMod;
import com.mcumod.client.gui.Sheet;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.network.ActivateSlotPayload;
import com.mcumod.core.network.ReleaseSlotPayload;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * A choice around the crosshair while a key is held. It is no screen: one goes on walking or falling, only the mouse is taken. Letting go of the
 * key over something picks it, and anywhere else nothing. A mere tap of the key does what it always did. What is on it is up to its {@link Content}.
 */
public final class Wheel {

	/** What one chooses from. */
	interface Content {

		/** The key is down, and nothing is shown yet: the time to ask the server for something. */
		default void ask() {
		}

		/** Forget what the server said. */
		default void closed() {
		}

		/** How many there are around, 0 as long as that is not known. */
		int count();

		/** The key was let go of over that one. */
		void pick(int at);

		/** A button of the mouse, over that one or -1 for the middle. */
		void click(int button, int at);

		/** Whatever goes over the ring, which is already there. */
		void draw(GuiGraphicsExtractor g, Font font, LocalPlayer player, int cx, int cy, int at);
	}

	/** Ticks the key is held before it opens, and before the server is asked what is in it. */
	private static final int OPENS = 4, ASKS = 1;
	/** Of the ring, and how far from the middle the mouse has to go to point at something. */
	static final int INNER = 34, OUTER = 88;
	private static final int DEAD = 14;
	static final int GOLD = 0xFFE4C078;

	/** A stroke of the ring. @param edge along its outside */
	private record Run(int x, int y, int to, int sector, boolean edge) {
	}

	private static Content content;
	private static ActionSlot slot;
	private static int held;
	private static boolean open;
	private static double x, y;
	private static List<Run> runs = List.of();
	private static int cut = -1;

	private Wheel() {
	}

	public static void register() {
		HudElementRegistry.addLast(McuMod.id("suit_wheel"), Wheel::extract);
		SuitWheel.register();
	}

	/** A key that is held is pressed again and again by the system, after a while: that is no new press. */
	static void press(ActionSlot key, Content what) {
		if (slot == key) return;
		if (slot != null && !open) tap();
		close();
		slot = key;
		content = what;
	}

	/** Each tick, for the key that was pressed. */
	public static void tick(Minecraft client, ActionSlot key, boolean down) {
		if (slot != key) return;
		if (client.gui.screen() != null || !client.player.isAlive() || client.player.isSpectator()) {
			close();
			return;
		}
		if (!down) {
			int at = pointed();
			if (!open) tap();
			else if (at >= 0) content.pick(at);
			close();
			return;
		}
		held++;
		if (held == ASKS) content.ask();
		if (held >= OPENS) open = true;
	}

	private static void tap() {
		if (content == NOTHING) return;
		ClientPlayNetworking.send(new ActivateSlotPayload(slot));
		ClientPlayNetworking.send(new ReleaseSlotPayload(slot));
	}

	public static void close() {
		if (content != null) content.closed();
		content = null;
		slot = null;
		held = 0;
		open = false;
		x = y = 0;
	}

	/** Gone at once, though its key is still down: nothing is picked when that one comes up. */
	static void dismiss() {
		ActionSlot still = slot;
		close();
		slot = still;
		content = NOTHING;
		held = Integer.MIN_VALUE;
	}

	/** After {@link #dismiss}. */
	private static final Content NOTHING = new Content() {
		@Override
		public int count() {
			return 0;
		}

		@Override
		public void pick(int at) {
		}

		@Override
		public void click(int button, int at) {
		}

		@Override
		public void draw(GuiGraphicsExtractor g, Font font, LocalPlayer player, int cx, int cy, int at) {
		}
	};

	public static boolean isOpen() {
		return open;
	}

	/** By that many pixels of the screen. */
	public static void move(double dx, double dy) {
		double scale = Minecraft.getInstance().getWindow().getGuiScale();
		x += dx / scale;
		y += dy / scale;
		double far = Math.hypot(x, y);
		if (far <= OUTER) return;
		x *= OUTER / far;
		y *= OUTER / far;
	}

	public static void click(int button) {
		if (open) content.click(button, pointed());
	}

	/** Which one the mouse points at, -1 for none. */
	public static int pointed() {
		int count = content == null ? 0 : content.count();
		return count == 0 || Math.hypot(x, y) < DEAD ? -1 : sector(x, y, count);
	}

	/** The first one is at the top, the others follow clockwise. */
	private static int sector(double x, double y, int count) {
		double turn = Math.atan2(x, -y) / (2 * Math.PI);
		return Math.floorMod((int) Math.floor(turn * count + 0.5), count);
	}

	/** The ring, stroke by stroke: cut into that many, with a line between them. */
	private static List<Run> cut(int count) {
		if (cut == count) return runs;
		List<Run> all = new ArrayList<>();
		for (int row = -OUTER; row < OUTER; row++) {
			int from = 0, last = -1;
			for (int column = -OUTER; column <= OUTER; column++) {
				int now = column == OUTER ? -1 : piece(column + 0.5, row + 0.5, count);
				if (now == last) continue;
				if (last >= 0) all.add(new Run(from, row, column, last >> 1, (last & 1) != 0));
				from = column;
				last = now;
			}
		}
		cut = count;
		return runs = List.copyOf(all);
	}

	/** Twice the sector there, one more on the edge; -1 for nothing. */
	private static int piece(double x, double y, int count) {
		double far = Math.hypot(x, y);
		if (far < INNER || far >= OUTER) return -1;
		int sector = sector(x, y, count);
		double off = Math.atan2(x, -y) - sector * 2 * Math.PI / count;
		off = Math.abs(Math.atan2(Math.sin(off), Math.cos(off)));
		if (count > 1 && far * Math.sin(Math.min(Math.PI / 2, Math.PI / count - off)) < 1) return -1;
		return sector * 2 + (far >= OUTER - 2 ? 1 : 0);
	}

	private static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		if (!open || player == null) return;
		int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2, at = pointed();
		for (Run run : cut(Math.max(1, content.count()))) {
			boolean on = run.sector == at;
			g.fill(cx + run.x, cy + run.y, cx + run.to, cy + run.y + 1, run.edge ? on ? GOLD : Sheet.EDGE : on ? 0xF0263B4D : 0xD0111B26);
		}
		content.draw(g, client.font, player, cx, cy, at);
		if (content.count() > 0) g.fill(cx + (int) x - 1, cy + (int) y - 1, cx + (int) x + 2, cy + (int) y + 2, GOLD);
	}

	/** The middle of that sector, from the middle of the ring. */
	static int across(int i, int count) {
		return (int) Math.round(Math.sin(i * 2 * Math.PI / count) * (INNER + OUTER) / 2.0);
	}

	static int down(int i, int count) {
		return -(int) Math.round(Math.cos(i * 2 * Math.PI / count) * (INNER + OUTER) / 2.0);
	}

	/** Over the ring: what one carries is below it. */
	static void above(GuiGraphicsExtractor g, Font font, Component text, int x, int middle, int color) {
		lines(g, font, text, x, middle - OUTER - 5 - 10 * font.split(text, 200).size(), 200, color);
	}

	/** Centred, one under the other. */
	static void lines(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int wide, int color) {
		var all = font.split(text, wide);
		for (int i = 0; i < all.size(); i++) g.centeredText(font, all.get(i), x, y + i * 10, color);
	}
}
