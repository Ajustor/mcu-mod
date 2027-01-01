package com.mcumod.client.gui;

import com.mcumod.client.input.McuKeyMappings;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.network.SuitStonePayload;
import com.mcumod.phases.phase2.stone.GauntletStones;
import com.mcumod.phases.phase2.stone.InfinityGauntletItem;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase3.ability.NanoGauntlet;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The six sockets of the Mark 85: click one, or press its number, to set the stone one carries or to take it out. */
public class SuitStonesScreen extends Screen {

	private static final int WIDTH = 250, HEIGHT = 192, ROW = 22, TOP = 26, WELL = 20;
	private static final int GOLD = 0xFFE4C078;

	public SuitStonesScreen() {
		super(Component.translatable("screen.mcu.suit_stones"));
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return Math.max(4, (height - HEIGHT) / 2);
	}

	private int rowAt(double x, double y) {
		int row = (int) Math.floor((y - top() - TOP) / ROW);
		return x >= left() + 6 && x < left() + WIDTH - 6 && row >= 0 && row < GauntletStones.STONES ? row : -1;
	}

	@Override
	public void tick() {
		if (minecraft.player == null || NanoGauntlet.chest(minecraft.player).isEmpty()) onClose(); // taken off meanwhile
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		LocalPlayer player = minecraft.player;
		if (player == null) return;
		GauntletStones stones = InfinityGauntletItem.stones(NanoGauntlet.chest(player));
		int x = left(), y = top(), hovered = rowAt(mouseX, mouseY);
		Sheet.sheet(g, x, y, WIDTH, HEIGHT);
		g.text(font, title, x + 10, y + 10, GOLD);
		String count = Integer.bitCount(stones.set()) + "/" + GauntletStones.STONES;
		g.text(font, count, x + WIDTH - Sheet.CUT - 6 - font.width(count), y + 10, stones.isComplete() ? GOLD : Sheet.SOFT);
		for (InfinityStone stone : InfinityStone.values()) {
			int i = stone.ordinal(), line = y + TOP + i * ROW, colour = 0xFF000000 | stone.color;
			boolean set = stones.has(i), carried = !NanoGauntlet.carried(player, stone).isEmpty();
			if (i == hovered) g.fill(x + 6, line, x + WIDTH - 6, line + ROW, Sheet.HOVER);
			Sheet.well(g, x + 10, line + 1, WELL - 1, i == hovered ? Sheet.WHITE : Sheet.EDGE, set ? colour : Sheet.EDGE);
			if (set) g.item(new ItemStack(stone.bare()), x + 11, line + 2);
			g.text(font, (i + 1) + "  " + stone.title().getString(), x + 36, line + 7, set ? colour : carried ? Sheet.INK : Sheet.SOFT);
			Component state = Component.translatable("screen.mcu.stone_" + (set ? "set" : carried ? "carried" : "missing"));
			g.text(font, state, x + WIDTH - 10 - font.width(state), line + 7, set ? GOLD : carried ? Sheet.WHITE : Sheet.SOFT);
		}
		g.centeredText(font, Component.translatable("screen.mcu.suit_stones_hint"), width / 2, y + HEIGHT - 30, Sheet.SOFT);
		if (canForm()) McuKeyMappings.crouching(player, NanoGauntlet.ID).ifPresent(key -> Sheet.key(g, font,
				Component.translatable("screen.mcu.suit_stones_key", key.getTranslatedKeyMessage()), x + 40, y + HEIGHT - 18, WIDTH - 80, 14, GOLD, isOnForm(mouseX, mouseY)));
	}

	/** There is something to make a gauntlet of. */
	private boolean canForm() {
		return minecraft.player != null && NanoGauntlet.worn(minecraft.player).isEmpty() && !InfinityGauntletItem.stones(NanoGauntlet.chest(minecraft.player)).isEmpty();
	}

	private boolean isOnForm(double x, double y) {
		return canForm() && x >= left() + 40 && x < left() + WIDTH - 40 && y >= top() + HEIGHT - 18 && y < top() + HEIGHT - 4;
	}

	private void form() {
		if (canForm()) toggle(NanoGauntlet.FORM);
		onClose();
	}

	private static void toggle(int stone) {
		ClientPlayNetworking.send(new SuitStonePayload(stone));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		if (isOnForm(event.x(), event.y())) {
			form();
			return true;
		}
		int row = rowAt(event.x(), event.y());
		if (row < 0) return super.mouseClicked(event, doubled);
		toggle(row);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (McuKeyMappings.crouching(minecraft.player, NanoGauntlet.ID).filter(key -> key.matches(event)).isPresent()) {
			form();
			return true;
		}
		if (McuKeyMappings.key(ActionSlot.SLOT_5).matches(event)) {
			onClose();
			return true;
		}
		for (int i = 0; i < GauntletStones.STONES; i++) {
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
