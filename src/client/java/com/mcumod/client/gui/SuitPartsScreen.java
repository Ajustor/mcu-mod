package com.mcumod.client.gui;

import com.mcumod.client.input.McuKeyMappings;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.network.SuitPartPayload;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.ability.ModularSuit;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/** The Mark 42 laid out like a tailor's dummy: click a part, or press its number, to call it or send it off. */
public class SuitPartsScreen extends Screen {

	private static final int WIDTH = 250;
	private static final int HEIGHT = 196;
	private static final int UNIT = 5;
	private static final int ROW = 18;
	private static final int GOLD = 0xFFE4C078;

	/** A part on the dummy, facing us: its right arm is on our left. In model units from the top of the middle. */
	private record Zone(SuitPart part, int x, int y, int w, int h) {
	}

	/** From head to toe, also the order of the numbers. */
	private static final List<Zone> ZONES = List.of(
			new Zone(SuitPart.HELMET, -4, 0, 8, 8),
			new Zone(SuitPart.TORSO, -4, 8, 8, 12),
			new Zone(SuitPart.RIGHT_ARM, -8, 8, 4, 7),
			new Zone(SuitPart.LEFT_ARM, 4, 8, 4, 7),
			new Zone(SuitPart.RIGHT_GLOVE, -8, 15, 4, 5),
			new Zone(SuitPart.LEFT_GLOVE, 4, 15, 4, 5),
			new Zone(SuitPart.LEGS, -4, 20, 8, 8),
			new Zone(SuitPart.BOOTS, -4, 28, 8, 4));

	public SuitPartsScreen() {
		super(Component.translatable("screen.mcu.suit_parts"));
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return Math.max(4, (height - HEIGHT) / 2);
	}

	private int zoneX(Zone zone) {
		return left() + 54 + zone.x * UNIT;
	}

	private int zoneY(Zone zone) {
		return top() + 20 + zone.y * UNIT;
	}

	private int zoneAt(double mx, double my) {
		for (int i = 0; i < ZONES.size(); i++) {
			Zone zone = ZONES.get(i);
			if (mx >= zoneX(zone) && mx < zoneX(zone) + zone.w * UNIT && my >= zoneY(zone) && my < zoneY(zone) + zone.h * UNIT) return i;
			int y = top() + 24 + i * ROW;
			if (mx >= left() + 104 && mx < left() + WIDTH - 6 && my >= y - 4 && my < y - 4 + ROW) return i;
		}
		return -1;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		LocalPlayer player = minecraft.player;
		if (player == null) return;
		g.fill(left(), top(), left() + WIDTH, top() + HEIGHT, 0xE0121519);
		g.outline(left(), top(), WIDTH, HEIGHT, GOLD);
		g.centeredText(font, title, width / 2, top() + 7, GOLD);
		Set<SuitPart> worn = ModularSuit.worn(player), coming = ModularSuit.coming(player), near = ModularSuit.near(player);
		int hovered = zoneAt(mouseX, mouseY);
		boolean blink = player.tickCount / 4 % 2 == 0;
		for (int i = 0; i < ZONES.size(); i++) {
			Zone zone = ZONES.get(i);
			SuitPart part = zone.part;
			boolean on = worn.contains(part), flying = coming.contains(part), ready = near.contains(part);
			int fill = on ? 0xFF9C1F24 : flying && blink ? 0xFF2E8FA6 : ready ? 0xFF1D3A46 : 0xFF22262B;
			int edge = on ? GOLD : flying || ready ? 0xFF5FE6FF : 0xFF454B52;
			int x = zoneX(zone), y = zoneY(zone), w = zone.w * UNIT, h = zone.h * UNIT;
			g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
			g.outline(x + 1, y + 1, w - 2, h - 2, i == hovered ? 0xFFFFFFFF : edge);
			String number = String.valueOf(i + 1);
			g.text(font, number, x + (w - font.width(number)) / 2 + 1, y + h / 2 - 4, on ? 0xFFFFE9B8 : edge);

			int line = top() + 24 + i * ROW;
			if (i == hovered) g.fill(left() + 104, line - 4, left() + WIDTH - 6, line + ROW - 5, 0xFF20252A);
			g.text(font, number + "  " + SuitParts.name(part).getString(), left() + 108, line, on || flying || ready ? 0xFFE0E0E0 : 0xFF6A6F75);
			Component state = Component.translatable("screen.mcu.part_" + (on ? "on" : flying ? "coming" : ready ? "ready" : "away"));
			g.text(font, state, left() + WIDTH - 10 - font.width(state), line, edge);
		}
		g.centeredText(font, Component.translatable("screen.mcu.suit_parts_hint"), width / 2, top() + HEIGHT - 12, 0xFF8A8A8A);
	}

	private void toggle(int zone) {
		ClientPlayNetworking.send(new SuitPartPayload(ZONES.get(zone).part.ordinal()));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		int zone = zoneAt(event.x(), event.y());
		if (zone < 0) return super.mouseClicked(event, doubled);
		toggle(zone);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (McuKeyMappings.key(ActionSlot.SLOT_5).matches(event)) {
			onClose();
			return true;
		}
		for (int i = 0; i < ZONES.size(); i++) {
			if (event.key() != InputConstants.KEY_1 + i && event.key() != InputConstants.KEY_NUMPAD1 + i) continue;
			toggle(i);
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
