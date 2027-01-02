package com.mcumod.client.gui;

import com.mcumod.phases.multiverse.BreacherPayload;
import com.mcumod.phases.multiverse.BreacherPayload.State;
import com.mcumod.phases.multiverse.BreacherPayload.Wish;
import com.mcumod.phases.multiverse.BreacherRules;
import com.mcumod.phases.multiverse.UniverseRules;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Where the breacher leads, and what it has left. The server decides of everything: it is asked again twice a second. */
public class BreacherScreen extends Screen {

	private static final int WIDTH = 240, HEIGHT = 176, ROW = 24, TEAL = 0xFF3FE0C8, ROSE = 0xFFF08CFF;
	private BreacherPayload now;
	private Sheet.Press key;
	private int ticks;

	public BreacherScreen(BreacherPayload first) {
		super(Component.translatable("block.mcu.universe_breacher"));
		now = first;
	}

	public static void receive(Minecraft client, BreacherPayload told) {
		if (client.gui.screen() instanceof BreacherScreen open && open.now.pos().equals(told.pos())) open.now = told;
		else if (told.shows()) client.setScreenAndShow(new BreacherScreen(told));
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return Math.max(4, (height - HEIGHT) / 2);
	}

	private int row(int universe) {
		return top() + 32 + universe * ROW;
	}

	@Override
	protected void init() {
		key = addRenderableWidget(new Sheet.Press(left() + WIDTH - 88, top() + HEIGHT - 28, 78, 18, Component.empty(), TEAL, b -> ask(Wish.SWITCH)));
		update();
	}

	@Override
	public void tick() {
		if (minecraft.player == null || !minecraft.player.blockPosition().closerThan(now.pos(), 8)) {
			onClose();
			return;
		}
		if (++ticks % 10 == 0) ask(Wish.LOOK);
		update();
	}

	private void update() {
		State state = now.says();
		key.setMessage(Component.translatable(state.runs() ? "screen.mcu.breacher_close" : "screen.mcu.breacher_open"));
		key.active = state.runs() || state == State.READY;
		key.color = state.runs() ? ROSE : key.active ? TEAL : 0;
		key.ink = Sheet.SOFT;
	}

	private void ask(int wish) {
		ClientPlayNetworking.send(new Wish(now.pos(), wish));
	}

	private int rowAt(double mx, double my) {
		if (mx < left() + 8 || mx >= left() + WIDTH - 8) return -1;
		for (int i = 0; i < UniverseRules.COUNT; i++) if (my >= row(i) && my < row(i) + ROW - 2) return i;
		return -1;
	}

	private boolean canPick(int universe) {
		return BreacherRules.canAim(now.here(), universe) && !now.says().runs() && now.says() != State.ELSEWHERE;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		int x = left(), y = top(), hovered = rowAt(mouseX, mouseY);
		Sheet.sheet(g, x, y, WIDTH, HEIGHT);
		Sheet.title(g, font, title, x + 10, y + 8, WIDTH - 40, TEAL);
		for (int i = 0; i < UniverseRules.COUNT; i++) {
			boolean here = i == now.here(), aimed = i == now.aim();
			int at = row(i);
			if (aimed || i == hovered && canPick(i)) g.fill(x + 8, at, x + WIDTH - 8, at + ROW - 2, Sheet.HOVER);
			if (aimed) g.fill(x + 8, at, x + 10, at + ROW - 2, TEAL);
			g.text(font, Component.translatable("message.mcu.universe", i + 1), x + 16, at + 7, here ? Sheet.SOFT : aimed ? Sheet.WHITE : Sheet.INK);
			Component about = Component.translatable(here ? "screen.mcu.breacher_here" : (now.known() & 1 << i) != 0 ? "screen.mcu.breacher_known" : "screen.mcu.breacher_unknown");
			g.text(font, about, x + WIDTH - 14 - font.width(about), at + 7, aimed ? TEAL : Sheet.SOFT);
		}
		gauge(g, x + 10, row(UniverseRules.COUNT) + 6, WIDTH - 20);
		Sheet.paragraph(g, font, status(), x + 10, y + HEIGHT - 28, WIDTH - 108, 20, now.says() == State.READY || now.says().runs() ? Sheet.INK : Sheet.REFUSED);
	}

	/** What it holds, with a mark where it is enough to open. */
	private void gauge(GuiGraphicsExtractor g, int x, int y, int w) {
		boolean runs = now.says().runs();
		int full = (int) (w * Math.clamp(now.stored() / (double) BreacherRules.CAPACITY, 0, 1)), mark = (int) (w * BreacherRules.OPENING / BreacherRules.CAPACITY);
		g.fill(x, y, x + w, y + 8, Sheet.WELL);
		g.fill(x, y, x + full, y + 8, runs ? ROSE : BreacherRules.canOpen(now.stored()) ? TEAL : Sheet.SOFT);
		g.outline(x, y, w, 8, Sheet.EDGE);
		g.fill(x + mark, y - 2, x + mark + 1, y + 10, Sheet.WHITE);
		g.text(font, Component.translatable("screen.mcu.breacher_charge", now.stored() * 100 / BreacherRules.CAPACITY), x, y + 12, Sheet.SOFT);
		long seconds = BreacherRules.seconds(now.stored(), now.says() == State.OPEN);
		Component holds = Component.translatable("screen.mcu.breacher_holds", seconds);
		if (seconds > 0) g.text(font, holds, x + w - font.width(holds), y + 12, Sheet.SOFT);
	}

	private Component status() {
		return Component.translatable("screen.mcu.breacher_" + now.says().name().toLowerCase(java.util.Locale.ROOT) + "_now", now.aim() + 1);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		int row = rowAt(event.x(), event.y());
		if (row < 0 || !canPick(row)) return super.mouseClicked(event, doubled);
		ask(row);
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
