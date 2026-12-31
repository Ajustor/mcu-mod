package com.mcumod.client.gui;

import com.mcumod.client.input.McuKeyMappings;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.network.SuitPartPayload;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.ability.ModularSuit;
import com.mcumod.phases.phase3.ability.NanoGauntlet;
import com.mcumod.phases.phase3.ability.NanoSuit;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** The Mark 42, or a suit of nanites, laid out like a tailor's dummy: click a part, or press its number, to call it or send it off. */
public class SuitPartsScreen extends Screen {

	private static final int WIDTH = 250;
	private static final int HEIGHT = 196, STONES = 20;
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

	private final boolean nano;

	private SuitPartsScreen(boolean nano) {
		super(Component.translatable(nano ? "screen.mcu.nano_parts." + NanoSuit.called(Minecraft.getInstance().player).id() : "screen.mcu.suit_parts"));
		this.nano = nano;
	}

	/** The one that is worn, else the one around; the nanites if both are. Null when there is neither. */
	public static SuitPartsScreen of(Player player) {
		if (!NanoSuit.worn(player).isEmpty()) return new SuitPartsScreen(true);
		if (!ModularSuit.worn(player).isEmpty()) return new SuitPartsScreen(false);
		if (!NanoSuit.near(player).isEmpty()) return new SuitPartsScreen(true);
		return isAround(player) ? new SuitPartsScreen(false) : null;
	}

	private static boolean isAround(Player player) {
		return !(ModularSuit.worn(player).isEmpty() && ModularSuit.near(player).isEmpty() && ModularSuit.coming(player).isEmpty());
	}

	/** The other suit, if it is there as well. */
	private boolean hasOther() {
		return nano ? isAround(minecraft.player) : !(NanoSuit.worn(minecraft.player).isEmpty() && NanoSuit.near(minecraft.player).isEmpty());
	}

	/** The Mark 85, whose torso is on, holds stones too. */
	private boolean hasStones() {
		return nano && minecraft.player != null && !NanoGauntlet.chest(minecraft.player).isEmpty();
	}

	private int tall() {
		return nano && NanoSuit.called(Minecraft.getInstance().player) == Phase3Suits.MARK_85 ? HEIGHT + STONES : HEIGHT;
	}

	private boolean isOnStones(double x, double y) {
		return hasStones() && x >= left() + 108 && x < left() + WIDTH - 10 && y >= top() + HEIGHT - 17 && y < top() + HEIGHT - 1;
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return Math.max(4, (height - tall()) / 2);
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
			int y = top() + 28 + i * ROW;
			if (mx >= left() + 104 && mx < left() + WIDTH - 6 && my >= y - 4 && my < y - 4 + ROW) return i;
		}
		return -1;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		LocalPlayer player = minecraft.player;
		if (player == null) return;
		Sheet.sheet(g, left(), top(), WIDTH, tall());
		g.text(font, title, left() + 108, top() + 9, GOLD);
		Set<SuitPart> worn = nano ? NanoSuit.worn(player) : ModularSuit.worn(player), coming = nano ? Set.of() : ModularSuit.coming(player), near = nano ? NanoSuit.near(player) : ModularSuit.near(player);
		int hovered = zoneAt(mouseX, mouseY);
		boolean blink = player.tickCount / 4 % 2 == 0;
		for (int i = 0; i < ZONES.size(); i++) {
			Zone zone = ZONES.get(i);
			SuitPart part = zone.part;
			boolean on = worn.contains(part), flying = coming.contains(part), leaving = nano && NanoSuit.isLeaving(player, part), ready = near.contains(part);
			int fill = on && !(leaving && blink) ? 0xFF9C1F24 : flying && blink ? Sheet.SOFT : ready ? Sheet.HOVER : Sheet.WELL;
			int edge = on ? GOLD : flying || ready ? Sheet.INK : Sheet.EDGE;
			int x = zoneX(zone), y = zoneY(zone), w = zone.w * UNIT, h = zone.h * UNIT;
			g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
			g.outline(x + 1, y + 1, w - 2, h - 2, i == hovered ? 0xFFFFFFFF : edge);
			String number = String.valueOf(i + 1);
			g.text(font, number, x + (w - font.width(number)) / 2 + 1, y + h / 2 - 4, on ? 0xFFFFE9B8 : edge);

			int line = top() + 28 + i * ROW;
			if (i == hovered) g.fill(left() + 104, line - 4, left() + WIDTH - 6, line + ROW - 5, Sheet.HOVER);
			g.text(font, number + "  " + SuitParts.name(part).getString(), left() + 108, line, on || flying || ready ? Sheet.INK : Sheet.SOFT);
			Component state = Component.translatable("screen.mcu.part_" + (leaving ? "leaving" : on ? "on" : flying ? "coming" : ready ? "ready" : "away"));
			g.text(font, state, left() + WIDTH - 10 - font.width(state), line, on ? GOLD : flying || ready ? Sheet.WHITE : Sheet.SOFT);
		}
		if (nano) {
			ResourcePool pool = player.getAttachedOrElse(McuAttachments.RESOURCES, null);
			int left = pool == null ? 100 : Math.round(pool.ratio(NanoSuit.NANITES) * 100), bar = left() + 108, y = top() + 27 + ZONES.size() * ROW;
			g.fill(bar, y, left() + WIDTH - 10, y + 3, Sheet.WELL);
			g.fill(bar, y, bar + (WIDTH - 118) * left / 100, y + 3, GOLD);
		}
		if (hasStones()) Sheet.key(g, font, Component.translatable("screen.mcu.suit_stones"), left() + 108, top() + HEIGHT - 17, WIDTH - 118, 16, GOLD, isOnStones(mouseX, mouseY));
		g.centeredText(font, Component.translatable(hasOther() ? "screen.mcu.suit_parts_other" : "screen.mcu.suit_parts_hint"), width / 2, top() + tall() - 12, Sheet.SOFT);
	}

	private void toggle(int zone) {
		ClientPlayNetworking.send(new SuitPartPayload(ZONES.get(zone).part.ordinal(), nano));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		if (isOnStones(event.x(), event.y())) {
			minecraft.setScreenAndShow(new SuitStonesScreen());
			return true;
		}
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
		if (event.key() == InputConstants.KEY_TAB && hasOther()) {
			minecraft.setScreenAndShow(new SuitPartsScreen(!nano));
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
