package com.mcumod.client.hud;

import com.mcumod.McuMod;
import com.mcumod.assistant.Suits;
import com.mcumod.client.gui.Sheet;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.network.ActivateSlotPayload;
import com.mcumod.core.network.ReleaseSlotPayload;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.ability.SuitChoice;
import com.mcumod.phases.phase2.ability.SuitChoice.Act;
import com.mcumod.phases.phase2.ability.SuitChoice.Entry;
import com.mcumod.phases.stark.ward.Lent;
import com.mojang.blaze3d.platform.InputConstants;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The suits one may call, around the crosshair while the key of the call is held. It is no screen: one goes on walking or falling, only the mouse
 * is taken. Letting go of the key over one of them calls it, and anywhere else nothing. A mere tap calls as it always did.
 */
public final class SuitWheel {

	/** Ticks the key is held before it opens, and before the server is asked what is in it. */
	private static final int OPENS = 4, ASKS = 1;
	/** Of the ring, and how far from the middle the mouse has to go to point at something. */
	private static final int INNER = 34, OUTER = 88, DEAD = 14;
	private static final int GOLD = 0xFFE4C078;

	/** A stroke of the ring. @param edge along its outside */
	private record Run(int x, int y, int to, int sector, boolean edge) {
	}

	private static ActionSlot slot;
	private static int held;
	private static boolean open;
	private static double x, y;
	private static SuitChoice.View view;
	private static List<Run> runs = List.of();
	private static int cut = -1;

	private SuitWheel() {
	}

	public static void register() {
		HudElementRegistry.addLast(McuMod.id("suit_wheel"), SuitWheel::extract);
		ClientPlayNetworking.registerGlobalReceiver(SuitChoice.View.TYPE, (payload, context) -> view = payload);
	}

	/** Only for whoever wears nothing yet: the key takes a suit off as soon as it goes down. */
	public static boolean isFor(Player player) {
		return !player.isShiftKeyDown() && Suits.worn(player) == null && !Lent.wears(player);
	}

	/** A key that is held is pressed again and again by the system, after a while: that is no new press. */
	public static void press(ActionSlot key) {
		if (slot == key) return;
		if (slot != null && !open) tap();
		close();
		slot = key;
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
			else if (at >= 0) ClientPlayNetworking.send(new SuitChoice.Wish(Act.CALL, view.suits().get(at).suit()));
			close();
			return;
		}
		held++;
		if (held == ASKS) ClientPlayNetworking.send(new SuitChoice.Wish(Act.LOOK, ""));
		if (held >= OPENS) open = true;
	}

	private static void tap() {
		ClientPlayNetworking.send(new ActivateSlotPayload(slot));
		ClientPlayNetworking.send(new ReleaseSlotPayload(slot));
	}

	public static void close() {
		slot = null;
		held = 0;
		open = false;
		x = y = 0;
		view = null;
	}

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

	/** The right button makes the one pointed at the favourite; in the middle, it says what happens when that one cannot come. */
	public static void click(int button) {
		if (button != InputConstants.MOUSE_BUTTON_RIGHT || view == null) return;
		int at = pointed();
		ClientPlayNetworking.send(at >= 0 ? new SuitChoice.Wish(Act.FAVOURITE, view.suits().get(at).suit()) : new SuitChoice.Wish(Act.OR_FIRST, ""));
	}

	/** For the scenes: what is in it, null before that is known. */
	public static SuitChoice.View view() {
		return view;
	}

	/** Which one the mouse points at, -1 for none. */
	public static int pointed() {
		if (view == null || view.suits().isEmpty() || Math.hypot(x, y) < DEAD) return -1;
		return sector(x, y, view.suits().size());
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
		Font font = client.font;
		int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
		List<Entry> suits = view == null ? List.of() : view.suits();
		int at = pointed();
		for (Run run : cut(Math.max(1, suits.size()))) {
			boolean on = run.sector == at;
			g.fill(cx + run.x, cy + run.y, cx + run.to, cy + run.y + 1, run.edge ? on ? GOLD : Sheet.EDGE : on ? 0xF0263B4D : 0xD0111B26);
		}
		if (suits.isEmpty()) {
			if (view != null) lines(g, font, Component.translatable("screen.mcu.suit_wheel.none"), cx, cy - 4, INNER * 2 - 8, Sheet.INK);
			return;
		}
		for (int i = 0; i < suits.size(); i++) {
			Entry entry = suits.get(i);
			double turn = i * 2 * Math.PI / suits.size(), far = (INNER + OUTER) / 2.0;
			int ix = cx + (int) Math.round(Math.sin(turn) * far), iy = cy - (int) Math.round(Math.cos(turn) * far);
			SuitDefinition suit = Suits.byId(entry.suit());
			if (suit != null) g.item(new ItemStack(Phase1Items.piece(suit, SuitPiece.HELMET)), ix - 8, iy - 14);
			boolean favourite = entry.suit().equals(view.favourite());
			g.centeredText(font, name(entry), ix, iy + 4, !entry.comes() ? Sheet.REFUSED : i == at ? Sheet.WHITE : Sheet.INK);
			if (favourite) g.text(font, "★", ix + 9, iy - 14, GOLD);
		}
		if (at >= 0) {
			Entry entry = suits.get(at);
			if (entry.charge() >= 0) {
				g.centeredText(font, entry.charge() + " %", cx, cy - 4, entry.comes() ? GOLD : Sheet.REFUSED);
			}
			if (!entry.comes()) above(g, font, entry.why(), cx, cy, Sheet.REFUSED);
			else above(g, font, Component.translatable("screen.mcu.suit_wheel.favourite"), cx, cy, Sheet.INK);
		} else {
			boolean chosen = !view.favourite().isEmpty();
			above(g, font, Component.translatable("screen.mcu.suit_wheel." + (!chosen ? "pick" : view.orFirst() ? "or_first" : "only"), Suits.name(view.favourite())), cx, cy, Sheet.INK);
		}
		g.fill(cx + (int) x - 1, cy + (int) y - 1, cx + (int) x + 2, cy + (int) y + 2, GOLD);
	}

	private static String name(Entry entry) {
		return Suits.name(entry.suit()).getString().replace("Mark ", "");
	}

	/** Over the ring: what one carries is below it. */
	private static void above(GuiGraphicsExtractor g, Font font, Component text, int x, int middle, int color) {
		lines(g, font, text, x, middle - OUTER - 5 - 10 * font.split(text, 200).size(), 200, color);
	}

	/** Centred, one under the other. */
	private static void lines(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int wide, int color) {
		var all = font.split(text, wide);
		for (int i = 0; i < all.size(); i++) g.centeredText(font, all.get(i), x, y + i * 10, color);
	}
}
