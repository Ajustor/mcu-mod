package com.mcumod.client.gui;

import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.network.ChooseStartPayload;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.Serum;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.StartingPower;
import com.mcumod.phases.phase1.item.Phase1Suits;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * What a newcomer begins as: on the left the powers, on the right what the chosen one is about and what comes with it. Those this server does
 * not give at the start come after, faint and smaller: they cannot be chosen, but whoever points at one is told where it is to be found.
 */
public class StartScreen extends Screen {

	private static final int HEIGHT = 214, LIST = 116, ROW = 17, FOUND = 11, RULE = 15;
	private static final int HUMAN = 0xFFC8CDD3;

	/** @param path empty for an ordinary human @param open whether one may begin with it */
	private record Beginning(String path, int color, List<ItemStack> kit, boolean open) {

		Component title() {
			return path.isEmpty() ? Component.translatable("start.mcu.human") : HeroPowers.pathName(path);
		}

		/** Those that need no skill point: ready from the first minute. Iron Man's are those of the suit on his back, by its keys. */
		List<Component> powers() {
			if (path.equals(HeroProfile.IRON_MAN)) return Arrays.stream(ActionSlot.values()).map(Phase1Suits.MARK_I.abilities()::get).filter(Objects::nonNull).filter(ability -> {
				SkillNode node = SkillTree.forAbility(ability);
				return node == null || node.isInnate();
			}).map(ability -> (Component) Component.translatable("skill.mcu." + ability.path())).toList();
			return SkillTree.all().stream().filter(node -> node.path().equals(path) && node.isFor(Serum.ERSKINE) && node.isInnate() && node.ability() != null)
					.map(node -> (Component) Component.translatable("skill.mcu." + node.id())).toList();
		}

		Component description() {
			return Component.translatable("start.mcu." + (path.isEmpty() ? "human" : path) + (open ? ".desc" : ".where"));
		}
	}

	/** Those that are open first. */
	private final List<Beginning> all = new ArrayList<>();
	private final int open;
	private int chosen;
	/** Clicked, to read where it is found. Out of reach all the same: {@link #chosen} stays. -1 when none. */
	private int asked = -1;
	private Sheet.Press go;

	/** @param open the hero paths the server lets them begin with */
	public StartScreen(List<String> open) {
		super(Component.translatable("screen.mcu.start"));
		all.add(new Beginning("", HUMAN, List.of(), true));
		for (boolean now : new boolean[]{true, false}) for (HeroPath path : HeroPath.all()) {
			if (open.contains(path.id()) == now) all.add(new Beginning(path.id(), path.color(), StartingPower.kit(path.id()), now));
		}
		this.open = (int) all.stream().filter(Beginning::open).count();
	}

	/** The whole screen at its smallest, but for its edges. */
	private int wide() {
		return Math.min(330, width - 6);
	}

	private int left() {
		return (width - wide()) / 2;
	}

	private int top() {
		return Math.max(2, (height - HEIGHT) / 2);
	}

	/** All of them fit, however many there are. */
	private int rowHeight() {
		int found = all.size() - open;
		return Math.min(ROW, (HEIGHT - 46 - (found == 0 ? 0 : RULE + found * FOUND)) / open);
	}

	private int heightOf(int row) {
		return row < open ? rowHeight() : FOUND;
	}

	private int rowY(int row) {
		return top() + 24 + (row < open ? row * rowHeight() : open * rowHeight() + RULE + (row - open) * FOUND);
	}

	private int rowAt(double mx, double my) {
		if (mx < left() + 6 || mx >= left() + LIST) return -1;
		for (int row = 0; row < all.size(); row++) if (my >= rowY(row) && my < rowY(row) + heightOf(row)) return row;
		return -1;
	}

	/** Middle of the row of that path, empty for an ordinary human, on the screen. */
	public int[] centre(String path) {
		for (int row = 0; row < all.size(); row++) if (all.get(row).path.equals(path)) return new int[]{left() + LIST / 2, rowY(row) + heightOf(row) / 2};
		throw new IllegalArgumentException(path);
	}

	/** Middle of the button. */
	public int[] centreOfGo() {
		return new int[]{go.getX() + go.getWidth() / 2, go.getY() + go.getHeight() / 2};
	}

	/** Whether nothing goes past the edges of the screen, nor past the bottom of the sheet. */
	public boolean fits() {
		int last = all.size() - 1;
		return left() >= 0 && top() >= 0 && left() + wide() <= width && top() + HEIGHT <= height && rowY(last) + heightOf(last) <= top() + HEIGHT - 16;
	}

	public String chosen() {
		return all.get(chosen).path;
	}

	@Override
	protected void init() {
		addRenderableWidget(go = new Sheet.Press(left() + LIST + 10, top() + HEIGHT - 40, wide() - LIST - 18, 18, Component.translatable("screen.mcu.start_go"), all.get(chosen).color, b -> {
			ClientPlayNetworking.send(new ChooseStartPayload(all.get(chosen).path));
			onClose();
		}));
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		int hovered = rowAt(mouseX, mouseY);
		Beginning now = all.get(hovered >= open ? hovered : asked >= 0 ? asked : chosen);
		go.visible = now.open;
		Sheet.sheet(g, left(), top(), wide(), HEIGHT);
		Sheet.plan(g, now.path.isEmpty() ? "human" : now.path, left() + wide() - 104, top() + 84);
		g.fill(left() + LIST + 3, top() + 24, left() + LIST + 4, top() + HEIGHT - 22, Sheet.EDGE);
		g.text(font, title, left() + 10, top() + 9, Sheet.INK);
		if (open < all.size()) {
			int y = rowY(open) - RULE + 4;
			g.text(font, Component.translatable("screen.mcu.start_found"), left() + 7, y, Sheet.INK, false);
		}
		for (int i = 0; i < all.size(); i++) {
			int y = rowY(i);
			if (i >= open) {
				boolean told = all.get(i) == now;
				Sheet.padlock(g, left() + 6, y + 1, told ? Sheet.WHITE : Sheet.SOFT, Sheet.PAPER);
				g.text(font, Sheet.fit(font, all.get(i).title(), LIST - 15), left() + 16, y + 1, told ? Sheet.WHITE : Sheet.SOFT, false);
				continue;
			}
			if (i == chosen || i == hovered) g.fill(left() + 6, y, left() + LIST, y + rowHeight() - 1, Sheet.HOVER);
			g.fill(left() + 6, y, left() + (i == chosen ? 9 : 7), y + rowHeight() - 1, all.get(i).color);
			g.text(font, font.plainSubstrByWidth(all.get(i).title().getString(), LIST - 18), left() + 13, y + (rowHeight() - 9) / 2, i == chosen ? all.get(i).color : i == hovered ? Sheet.WHITE : Sheet.INK);
		}
		int x = left() + LIST + 10, y = rowY(0) + 2;
		Sheet.title(g, font, now.title(), x, y, wide() - LIST - 18, now.open ? now.color : Sheet.SOFT);
		if (!now.open) {
			g.text(font, Component.translatable("screen.mcu.start_found"), x, y + 24, Sheet.SOFT);
			Sheet.paragraph(g, font, now.description(), x, y + 40, wide() - LIST - 18, 90, Sheet.INK);
			g.centeredText(font, Component.translatable("screen.mcu.start_hint"), width / 2, top() + HEIGHT - 13, Sheet.SOFT);
			return;
		}
		Sheet.paragraph(g, font, now.description(), x, y + 22, wide() - LIST - 18, 40, Sheet.INK);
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
		asked = row < open ? -1 : row;
		if (row >= open) return true;
		chosen = row;
		go.color = all.get(row).color;
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
