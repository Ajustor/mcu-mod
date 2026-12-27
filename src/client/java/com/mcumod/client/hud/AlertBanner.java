package com.mcumod.client.hud;

import com.mcumod.McuMod;
import com.mcumod.client.gui.Sheet;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.core.hud.HudSpace;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/** An alert across the top of the screen, below the bars of bosses: it unrolls, stays, and rolls up again. One at a time. */
public final class AlertBanner {

	private static final int OPENS = 7, TOP = 44, SIDE = 36;
	private static final Deque<Alert> WAITING = new ArrayDeque<>();
	private static final List<Consumer<Alert>> LISTENERS = new ArrayList<>();
	private static Alert shown;
	private static int age;

	private AlertBanner() {
	}

	/** Told of every alert when it appears: a voice in a helmet may want to read it. */
	public static void listen(Consumer<Alert> listener) {
		LISTENERS.add(listener);
	}

	/** For the tests. */
	public static Alert shown() {
		return shown;
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(Alerts.AlertPayload.TYPE, (payload, context) -> WAITING.add(payload.alert()));
		HudElementRegistry.addLast(McuMod.id("alert"), AlertBanner::extract);
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.level == null) {
				WAITING.clear();
				shown = null;
				return;
			}
			if (mc.isPaused()) return;
			if (shown != null && ++age >= shown.ticks()) shown = null;
			if (shown != null || WAITING.isEmpty()) return;
			shown = WAITING.poll();
			age = 0;
			mc.getSoundManager().play(SimpleSoundInstance.forUI(shown.sound(), 1f, 0.6f));
			LISTENERS.forEach(listener -> listener.accept(shown));
		});
	}

	private static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Alert alert = shown;
		if (alert == null) return;
		Font font = Minecraft.getInstance().font;
		float time = age + delta.getGameTimeDeltaPartialTick(false);
		float open = Mth.clamp(Math.min(time, alert.ticks() - time) / OPENS, 0f, 1f);
		open = 1 - (1 - open) * (1 - open);
		// Between the panel of a helmet and the abilities, when there is one.
		int from = 10, to = g.guiWidth() - 10;
		for (HudSpace.Area panel : HelmetHud.covered()) if (panel.bottom() > TOP) {
			from = panel.right() + 4;
			to = g.guiWidth() - SIDE;
		}
		int whole = Math.min(to - from, Math.max(190, Math.max(font.width(alert.title()) * 3 / 2, font.width(alert.text())) + 44));
		List<FormattedCharSequence> lines = font.split(alert.text(), whole - 20);
		int height = 24 + 10 * lines.size(), middle = Mth.clamp(g.guiWidth() / 2, from + whole / 2, to - whole / 2);
		int w = Math.round(whole * open);
		if (w < 28) return;
		int x = middle - w / 2, colour = 0xFF000000 | alert.colour();
		Sheet.sheet(g, x, TOP, w, height, 8);
		g.fill(x, TOP + 1, x + 3, TOP + height - 8, colour);
		g.enableScissor(x + 5, TOP, x + w - 5, TOP + height);
		int wide = Math.min(whole - 24, font.width(alert.title()) * 3 / 2);
		g.pose().pushMatrix();
		g.pose().translate(middle - wide / 2f, TOP + 6);
		g.pose().scale(wide / (float) font.width(alert.title()));
		g.text(font, alert.title(), 0, 0, colour, false);
		g.pose().popMatrix();
		for (int i = 0; i < lines.size(); i++) g.text(font, lines.get(i), middle - font.width(lines.get(i)) / 2, TOP + 21 + 10 * i, Sheet.INK, false);
		g.disableScissor();
	}
}
