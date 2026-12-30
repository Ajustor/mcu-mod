package com.mcumod.client.gui;

import com.mcumod.core.network.ChooseStartPayload;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.Serum;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.StartingPower;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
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
			return SkillTree.all().stream().filter(node -> node.path().equals(path) && node.isFor(Serum.ERSKINE) && node.isInnate() && node.ability() != null)
					.map(node -> (Component) Component.translatable("skill.mcu." + node.id())).toList();
		}

		Component description() {
			return Component.translatable("start.mcu." + (path.isEmpty() ? "human" : path) + ".desc");
		}
	}

	private final List<Beginning> all = new ArrayList<>();
	private int chosen;
	private Sheet.Press go;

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

	/** All of them fit, however many there are. */
	private int rowHeight() {
		return Math.min(ROW, (HEIGHT - 46) / all.size());
	}

	private int rowY(int row) {
		return top() + 24 + row * rowHeight();
	}

	private int rowAt(double mx, double my) {
		int row = (int) Math.floor((my - rowY(0)) / rowHeight());
		return mx >= left() + 6 && mx < left() + LIST && row >= 0 && row < all.size() ? row : -1;
	}

	@Override
	protected void init() {
		addRenderableWidget(go = new Sheet.Press(left() + LIST + 10, top() + HEIGHT - 40, WIDTH - LIST - 18, 18, Component.translatable("screen.mcu.start_go"), all.get(chosen).color, b -> {
			ClientPlayNetworking.send(new ChooseStartPayload(all.get(chosen).path));
			onClose();
		}));
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		Beginning now = all.get(chosen);
		Sheet.sheet(g, left(), top(), WIDTH, HEIGHT);
		Sheet.plan(g, now.path.isEmpty() ? "human" : now.path, left() + WIDTH - 104, top() + 84);
		g.fill(left() + LIST + 3, top() + 24, left() + LIST + 4, top() + HEIGHT - 22, Sheet.EDGE);
		g.text(font, title, left() + 10, top() + 9, Sheet.INK);
		int hovered = rowAt(mouseX, mouseY);
		for (int i = 0; i < all.size(); i++) {
			int y = rowY(i);
			if (i == chosen || i == hovered) g.fill(left() + 6, y, left() + LIST, y + rowHeight() - 1, Sheet.HOVER);
			g.fill(left() + 6, y, left() + (i == chosen ? 9 : 7), y + rowHeight() - 1, all.get(i).color);
			g.text(font, font.plainSubstrByWidth(all.get(i).title().getString(), LIST - 18), left() + 13, y + (rowHeight() - 9) / 2, i == chosen ? all.get(i).color : i == hovered ? Sheet.WHITE : Sheet.INK);
		}
		int x = left() + LIST + 10, y = rowY(0) + 2;
		Sheet.title(g, font, now.title(), x, y, WIDTH - LIST - 18, now.color);
		Sheet.paragraph(g, font, now.description(), x, y + 22, WIDTH - LIST - 18, 40, Sheet.INK);
		int line = y + 66;
		List<Component> powers = now.powers();
		if (!powers.isEmpty()) g.text(font, Component.translatable("screen.mcu.start_powers"), x, line, Sheet.SOFT);
		for (Component power : powers) g.text(font, power, x + 4, line += 10, now.color);
		if (!now.kit.isEmpty()) {
			g.text(font, Component.translatable("screen.mcu.start_kit"), x, kitY() - 12, Sheet.SOFT);
			for (int i = 0; i < now.kit.size(); i++) g.fakeItem(now.kit.get(i), x + i * 20, kitY());
			int item = mouseY >= kitY() && mouseY < kitY() + 16 && mouseX >= x ? (mouseX - x) / 20 : -1;
			if (item >= 0 && item < now.kit.size()) g.setTooltipForNextFrame(font, now.kit.get(item), mouseX, mouseY);
		}
		g.centeredText(font, Component.translatable("screen.mcu.start_hint"), width / 2, top() + HEIGHT - 13, Sheet.SOFT);
	}

	private int kitY() {
		return top() + HEIGHT - 64;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		int row = rowAt(event.x(), event.y());
		if (row < 0) return super.mouseClicked(event, doubled);
		chosen = row;
		go.color = all.get(row).color;
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
