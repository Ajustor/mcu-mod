package com.mcumod.client.gui;

import com.mcumod.McuMod;
import com.mcumod.phases.phase3.crew.CrewRules.Member;
import com.mcumod.phases.phase3.crew.CrewRules.Order;
import com.mcumod.phases.phase3.crew.Crews;
import com.mcumod.phases.phase3.knowhere.FolkLook;
import com.mcumod.phases.phase3.space.Planet;
import com.mcumod.phases.phase3.space.Space;
import java.util.Locale;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

/** One's crew: who is of it, what each is told, and where the pilot is to go. */
public class CrewScreen extends Screen {

	private static final int WIDTH = 330, ROW = 35, ROWS = 26, ACCENT = 0xFF4FC3D0, FACE = 28, PRESS = 64, ACROSS = 4;
	private static final Order[] ORDERS = {Order.WITH, Order.GUARD, Order.PORT};

	private Crews.View crew;

	public CrewScreen(Crews.View crew) {
		super(Component.translatable("screen.mcu.crew"));
		this.crew = crew;
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(Crews.View.TYPE, (crew, context) -> {
			if (context.client().gui.screen() instanceof CrewScreen open) open.show(crew);
			else context.client().gui.setScreen(new CrewScreen(crew));
		});
	}

	private void show(Crews.View crew) {
		this.crew = crew;
		rebuildWidgets();
	}

	private int tall() {
		return ROWS + Member.values().length * ROW + 6 + (crew.flies() ? 20 + (Planet.values().length + ACROSS - 1) / ACROSS * 20 : 0);
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return Math.max(2, (height - tall()) / 2);
	}

	@Override
	protected void init() {
		for (Member one : Member.values()) {
			int now = crew.orders().get(one.ordinal());
			if (now < 0) continue;
			for (int i = 0; i < ORDERS.length; i++) {
				Order order = ORDERS[i];
				boolean here = (crew.here() >> one.ordinal() & 1) != 0;
				Sheet.Press press = new Sheet.Press(left() + WIDTH - 8 - (ORDERS.length - i) * (PRESS + 3), top() + ROWS + one.ordinal() * ROW + 17, PRESS, 14,
						Component.translatable("screen.mcu.crew." + order.name().toLowerCase(Locale.ROOT)), now == order.ordinal() ? ACCENT : 0, b -> tell(one, order.ordinal(), 0));
				press.active = now == order.ordinal() || order != Order.GUARD || here && !minecraft.player.isPassenger(); // told again to guard, they guard where one is now
				if (!press.active) press.ink = Sheet.SOFT;
				addRenderableWidget(press);
			}
		}
		if (!crew.flies()) return;
		int wide = (WIDTH - 20 - (ACROSS - 1) * 4) / ACROSS, y = top() + ROWS + Member.values().length * ROW + 20;
		for (Planet to : Planet.values()) {
			int i = to.ordinal();
			boolean there = Space.planet(minecraft.level) == to, going = crew.goal() == i;
			Sheet.Press press = new Sheet.Press(left() + 10 + i % ACROSS * (wide + 4), y + i / ACROSS * 20, wide, 16,
					going ? Component.translatable("screen.mcu.crew.helm") : Component.translatable("planet.mcu." + to.name().toLowerCase(Locale.ROOT)), going ? ACCENT : 0, b -> {
				tell(Member.PILOT, Crews.Tell.FLY, going ? -1 : i);
				onClose();
			});
			press.active = !there;
			if (there) press.ink = Sheet.SOFT;
			addRenderableWidget(press);
		}
	}

	private static void tell(Member who, int what, int planet) {
		ClientPlayNetworking.send(new Crews.Tell(who.ordinal(), what, planet));
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		int x = left(), y = top();
		Sheet.sheet(g, x, y, WIDTH, tall());
		Sheet.title(g, font, title, x + 10, y + 7, WIDTH - 40, ACCENT);
		for (Member one : Member.values()) {
			int at = y + ROWS + one.ordinal() * ROW;
			boolean known = crew.orders().get(one.ordinal()) >= 0;
			g.fill(x + 8, at, x + WIDTH - 8, at + ROW - 3, Sheet.WELL);
			g.fill(x + 11, at + 3, x + 12 + FACE, at + 4 + FACE, Sheet.FAINT);
			if (known) g.blit(RenderPipelines.GUI_TEXTURED, McuMod.id("textures/entity/knowhere/" + FolkLook.crew(one.ordinal()).id + ".png"), x + 11, at + 3, 8f, 8f, FACE, FACE, 8, 8, 128, 64);
			else g.centeredText(font, "?", x + 11 + FACE / 2, at + 12, Sheet.SOFT);
			int ink = x + 16 + FACE;
			if (!known) {
				g.text(font, Component.translatable("screen.mcu.crew.unknown"), ink, at + 12, Sheet.SOFT, false);
				continue;
			}
			Component name = Component.translatable("entity.mcu.crew." + one.id);
			g.text(font, name, ink, at + 6, Sheet.WHITE, false);
			Sheet.paragraph(g, font, Component.translatable("screen.mcu.crew." + one.id), ink + 56, at + 6, WIDTH - 66 - 56 - FACE + 30, 10, Sheet.INK);
		}
		if (crew.flies()) g.text(font, Component.translatable("screen.mcu.crew.fly"), x + 10, y + ROWS + Member.values().length * ROW + 7, Sheet.INK, false);
	}

	@Override
	public void tick() {
		if (minecraft.player == null || !minecraft.player.isAlive()) onClose();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
