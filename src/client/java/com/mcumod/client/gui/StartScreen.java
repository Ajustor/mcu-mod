package com.mcumod.client.gui;

import com.mcumod.core.network.ChooseStartPayload;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.StartingPower;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** What a newcomer begins as: on the left the powers, on the right what the chosen one is about and what comes with it. */
public class StartScreen extends Screen {

	private static final int WIDTH = 330, HEIGHT = 214, LIST = 116, ROW = 17;
	private static final int HUMAN = 0xFFC8CDD3;

	/** @param path empty for an ordinary human */
	private record Beginning(String path, int color, List<ItemStack> kit) {

		Component title() {
			return path.isEmpty() ? Component.translatable("start.mcu.human") : HeroPowers.pathName(path);
		}

		/** Those that need no skill point: ready from the first minute. Iron Man's are in suits he has yet to build. */
		List<Component> powers() {
			if (path.equals(HeroProfile.IRON_MAN)) return List.of();
			return SkillTree.all().stream().filter(node -> node.path().equals(path) && node.isInnate() && node.ability() != null)
					.map(node -> (Component) Component.translatable("skill.mcu." + node.id())).toList();
		}

		Component description() {
			return Component.translatable("start.mcu." + (path.isEmpty() ? "human" : path) + ".desc");
		}
	}

	private final List<Beginning> all = new ArrayList<>();
	private int chosen;

	public StartScreen() {
		super(Component.translatable("screen.mcu.start"));
		all.add(new Beginning("", HUMAN, List.of()));
		for (HeroPath path : HeroPath.all()) all.add(new Beginning(path.id(), path.color(), StartingPower.kit(path.id())));
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return Math.max(2, (height - HEIGHT) / 2);
	}

	private int rowY(int row) {
		return top() + 24 + row * ROW;
	}

	private int rowAt(double mx, double my) {
		int row = (int) Math.floor((my - rowY(0)) / ROW);
		return mx >= left() + 6 && mx < left() + LIST && row >= 0 && row < all.size() ? row : -1;
	}

	@Override
	protected void init() {
		addRenderableWidget(Button.builder(Component.translatable("screen.mcu.start_go"), b -> {
			ClientPlayNetworking.send(new ChooseStartPayload(all.get(chosen).path));
			onClose();
		}).bounds(left() + LIST + 10, top() + HEIGHT - 40, WIDTH - LIST - 18, 20).build());
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		Beginning now = all.get(chosen);
		g.fill(left(), top(), left() + WIDTH, top() + HEIGHT, 0xE0121519);
		g.outline(left(), top(), WIDTH, HEIGHT, now.color);
		g.centeredText(font, title, width / 2, top() + 8, 0xFFFFFFFF);
		int hovered = rowAt(mouseX, mouseY);
		for (int i = 0; i < all.size(); i++) {
			int y = rowY(i);
			if (i == chosen || i == hovered) g.fill(left() + 6, y, left() + LIST, y + ROW - 1, i == chosen ? 0xFF2A3038 : 0xFF20252A);
			g.fill(left() + 6, y, left() + 8, y + ROW - 1, all.get(i).color);
			g.text(font, font.plainSubstrByWidth(all.get(i).title().getString(), LIST - 18), left() + 13, y + 4, i == chosen ? all.get(i).color : 0xFFB8BEC5);
		}
		int x = left() + LIST + 10, y = rowY(0) + 2;
		g.text(font, now.title(), x, y, now.color);
		g.textWithWordWrap(font, now.description(), x, y + 14, WIDTH - LIST - 18, 0xFFD5D9DE);
		int line = y + 58;
		List<Component> powers = now.powers();
		if (!powers.isEmpty()) g.text(font, Component.translatable("screen.mcu.start_powers"), x, line, 0xFF8A9098);
		for (Component power : powers) g.text(font, power, x + 4, line += 10, now.color);
		if (!now.kit.isEmpty()) {
			g.text(font, Component.translatable("screen.mcu.start_kit"), x, kitY() - 12, 0xFF8A9098);
			for (int i = 0; i < now.kit.size(); i++) g.fakeItem(now.kit.get(i), x + i * 20, kitY());
			int item = mouseY >= kitY() && mouseY < kitY() + 16 && mouseX >= x ? (mouseX - x) / 20 : -1;
			if (item >= 0 && item < now.kit.size()) g.setTooltipForNextFrame(font, now.kit.get(item), mouseX, mouseY);
		}
		g.centeredText(font, Component.translatable("screen.mcu.start_hint"), width / 2, top() + HEIGHT - 13, 0xFF8A8A8A);
	}

	private int kitY() {
		return top() + HEIGHT - 64;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		int row = rowAt(event.x(), event.y());
		if (row < 0) return super.mouseClicked(event, doubled);
		chosen = row;
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
