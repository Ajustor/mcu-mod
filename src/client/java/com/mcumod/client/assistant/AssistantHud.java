package com.mcumod.client.assistant;

import com.mcumod.McuMod;
import com.mcumod.client.assistant.mind.Mind;
import com.mcumod.client.assistant.voice.Listener;
import com.mcumod.client.assistant.voice.Speaker;
import com.mcumod.client.config.ClientSettings;
import com.mcumod.client.gui.Sheet;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** What the assistant says, written, for as long as it takes to read or to hear. And a mark for as long as the microphone is open. */
public final class AssistantHud {

	private static final int WIDTH = 220, BOTTOM = 74;

	private record Subtitle(String name, String words, int color) {
	}

	private static final Deque<Subtitle> WAITING = new ArrayDeque<>();
	private static long since;
	private static String last;

	private AssistantHud() {
	}

	static void register() {
		HudElementRegistry.addLast(McuMod.id("assistant"), AssistantHud::extract);
	}

	public static void show(String name, String words) {
		show(name, words, ClientSettings.get().assistant.color);
	}

	/** @param who theirs, or that of a base */
	static void show(Assistant who, String words) {
		show(ClientSettings.get().name(who), words, who.color);
	}

	private static void show(String name, String words, int color) {
		last = words;
		if (WAITING.size() >= 3) WAITING.removeLast();
		if (WAITING.isEmpty()) since = System.nanoTime();
		WAITING.add(new Subtitle(name, words, color));
	}

	/** Said without being written. */
	static void spoken(String words) {
		last = words;
	}

	public static void clear() {
		WAITING.clear();
	}

	/** The last thing said, once; null for nothing since. For the scenes. */
	public static String last() {
		String words = last;
		last = null;
		return words;
	}

	private static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Font font = mc.font;
		Subtitle now = WAITING.peek();
		if (now == null) {
			if (Mind.isThinking()) thinking(g, font);
			microphone(g, g.guiWidth() / 2 - 3, g.guiHeight() - BOTTOM - 9);
			return;
		}
		long shown = (System.nanoTime() - since) / 1_000_000, enough = 1800 + 55L * now.words.length();
		if (shown > enough && !(WAITING.size() == 1 && Speaker.busy() && shown < 3 * enough)) {
			WAITING.poll();
			since = System.nanoTime();
			if ((now = WAITING.peek()) == null) return;
		}
		List<FormattedCharSequence> lines = font.split(Component.literal(now.words), WIDTH - 16);
		int wide = font.width(now.name) + 16;
		for (FormattedCharSequence line : lines) wide = Math.max(wide, font.width(line));
		int w = wide + 16, h = 16 + 10 * lines.size(), x = (g.guiWidth() - w) / 2, y = g.guiHeight() - BOTTOM - h;
		Sheet.plate(g, x, y, w, h, 0xD0111B26, 4, 0);
		g.fill(x, y, x + 2, y + h, now.color);
		g.text(font, now.name, x + 8, y + 4, now.color, false);
		for (int i = 0; i < lines.size(); i++) g.text(font, lines.get(i), x + 8, y + 14 + 10 * i, Sheet.WHITE, false);
		microphone(g, x + w - 12, y + 4);
	}

	/** Its name, and dots that come and go: orders are heard all the same. */
	private static void thinking(GuiGraphicsExtractor g, Font font) {
		ClientSettings settings = ClientSettings.get();
		int w = font.width(settings.name()) + 34, x = (g.guiWidth() - w) / 2, y = g.guiHeight() - BOTTOM - 26;
		Sheet.plate(g, x, y, w, 14, 0xD0111B26, 4, 0);
		g.fill(x, y, x + 2, y + 14, settings.assistant.color);
		g.text(font, settings.name(), x + 8, y + 3, settings.assistant.color, false);
		for (int i = 0; i < 3; i++) {
			int dot = x + w - 20 + 5 * i;
			g.fill(dot, y + 7, dot + 2, y + 9, System.currentTimeMillis() / 300 % 4 > i ? Sheet.WHITE : Sheet.SOFT);
		}
	}

	/** Only while it is open, brighter when it hears something. */
	private static void microphone(GuiGraphicsExtractor g, int x, int y) {
		if (!Listener.open()) return;
		int color = Listener.level() > 0.08f ? ClientSettings.get().assistant.color : Sheet.SOFT;
		g.fill(x + 2, y, x + 5, y + 5, color);
		g.fill(x, y + 3, x + 1, y + 6, color);
		g.fill(x + 6, y + 3, x + 7, y + 6, color);
		g.fill(x + 1, y + 6, x + 6, y + 7, color);
		g.fill(x + 3, y + 7, x + 4, y + 9, color);
	}
}
