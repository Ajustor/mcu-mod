package com.mcumod.client.gui;

import com.mcumod.client.hud.StoryHud;
import com.mcumod.client.input.McuKeyMappings;
import com.mcumod.phases.story.Goal;
import com.mcumod.phases.story.Mission;
import com.mcumod.phases.story.QuietPayload;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.Story;
import com.mcumod.phases.story.StoryProgress;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** The missions: on the left those behind and the one at hand, on the right what it asks for, how far one is, and which way to go. */
public class JournalScreen extends Screen {

	private static final int WIDTH = 330, HEIGHT = 214, LIST = 112, ROW = 17, ROWS = 9;
	private static final int DONE = 0xFF7FB58A, NOW = 0xFFE3C06A;

	/** Of an act when there is no mission. */
	private record Row(String act, Story.Entry entry) {
	}

	private String chosen;
	private int scroll;
	private Sheet.Press quiet;

	public JournalScreen() {
		super(Component.translatable("screen.mcu.journal"));
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return Math.max(2, (height - HEIGHT) / 2);
	}

	private Story story() {
		return Stories.of(minecraft.player.registryAccess());
	}

	/** What has not been asked for yet stays unknown. */
	private List<Row> rows(StoryProgress progress) {
		List<Row> rows = new ArrayList<>();
		List<Story.Entry> open = story().open(progress);
		String act = null;
		for (Story.Entry entry : story().entries()) {
			if (!progress.isDone(entry.id()) && !open.contains(entry)) continue;
			if (!entry.act().equals(act)) rows.add(new Row(act = entry.act(), null));
			rows.add(new Row(act, entry));
		}
		return rows;
	}

	private Story.Entry shown(StoryProgress progress) {
		Story.Entry one = chosen == null ? null : story().get(chosen);
		if (one != null) return one;
		List<Story.Entry> open = story().open(progress);
		return !open.isEmpty() ? open.getFirst() : story().entries().isEmpty() ? null : story().entries().getLast();
	}

	private int rowY(int row) {
		return top() + 26 + row * ROW;
	}

	private int rowAt(double mx, double my) {
		int row = (int) Math.floor((my - rowY(0)) / ROW);
		return mx >= left() + 6 && mx < left() + LIST && row >= 0 && row < ROWS ? row + scroll : -1;
	}

	/** Opens on the mission at hand, however many there are behind. */
	@Override
	protected void init() {
		StoryProgress progress = Stories.progress(minecraft.player);
		Story.Entry now = shown(progress);
		if (now != null) scroll = Math.max(0, rows(progress).indexOf(new Row(now.act(), now)) - ROWS + 2);
		addRenderableWidget(quiet = new Sheet.Press(left() + LIST + 10, top() + HEIGHT - 26, WIDTH - LIST - 32, 16, Component.empty(), 0, b ->
				ClientPlayNetworking.send(new QuietPayload(!Stories.progress(minecraft.player).quiet()))));
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		LocalPlayer player = minecraft.player;
		if (player == null) return;
		StoryProgress progress = Stories.progress(player);
		quiet.setMessage(Component.translatable(progress.quiet() ? "screen.mcu.journal_remind" : "screen.mcu.journal_quiet"));
		Sheet.sheet(g, left(), top(), WIDTH, HEIGHT);
		g.text(font, title, left() + 10, top() + 9, Sheet.INK);
		g.fill(left() + LIST + 3, top() + 24, left() + LIST + 4, top() + HEIGHT - 14, Sheet.EDGE);
		Story.Entry now = shown(progress);
		list(g, progress, now, rowAt(mouseX, mouseY));
		if (now != null) mission(g, player, progress, now, mouseX, mouseY);
	}

	private void list(GuiGraphicsExtractor g, StoryProgress progress, Story.Entry now, int hovered) {
		List<Row> rows = rows(progress);
		scroll = Math.clamp(scroll, 0, Math.max(0, rows.size() - ROWS));
		for (int i = scroll; i < Math.min(rows.size(), scroll + ROWS); i++) {
			Row row = rows.get(i);
			int y = rowY(i - scroll);
			if (row.entry() == null) {
				g.text(font, font.plainSubstrByWidth(Component.translatable("story." + row.act().replace(':', '.')).getString(), LIST - 12), left() + 8, y + 5, Sheet.SOFT, false);
				continue;
			}
			boolean picked = row.entry().equals(now), done = progress.isDone(row.entry().id());
			if (picked || i == hovered) g.fill(left() + 6, y, left() + LIST, y + ROW - 1, Sheet.HOVER);
			int colour = done ? DONE : NOW;
			g.fill(left() + 6, y, left() + (picked ? 9 : 7), y + ROW - 1, colour);
			g.text(font, font.plainSubstrByWidth(Component.translatable(row.entry().key()).getString(), LIST - 30), left() + 13, y + 4, picked ? Sheet.WHITE : Sheet.INK, false);
			if (done) tick(g, left() + LIST - 13, y + 5, DONE);
		}
	}

	private void mission(GuiGraphicsExtractor g, LocalPlayer player, StoryProgress progress, Story.Entry now, int mouseX, int mouseY) {
		int x = left() + LIST + 10, wide = WIDTH - LIST - 20, y = top() + 26;
		boolean done = progress.isDone(now.id());
		Sheet.title(g, font, Component.translatable(now.key()), x, y, wide - 12, done ? DONE : NOW);
		y += 21;
		y += Sheet.paragraph(g, font, Component.translatable(now.key() + ".desc"), x, y, wide, 40, Sheet.INK) + 6;
		int current = done ? -1 : story().current(progress, now);
		for (int i = 0; i < now.mission().goals().size(); i++) {
			boolean met = story().isMet(progress, now, i);
			g.outline(x, y, 8, 8, met ? DONE : i == current ? Sheet.WHITE : Sheet.EDGE);
			if (met) tick(g, x, y, DONE);
			Goal goal = now.mission().goals().get(i);
			String count = goal.count() > 1 ? story().count(progress, now, i) + "/" + goal.count() : "";
			g.text(font, font.plainSubstrByWidth(Component.translatable(now.goalKey(i)).getString(), wide - 16 - font.width(count)), x + 13, y, met ? Sheet.SOFT : i == current ? Sheet.WHITE : Sheet.INK, false);
			g.text(font, count, x + wide - 2 - font.width(count), y, met ? Sheet.SOFT : Sheet.INK, false);
			y += 12;
		}
		int foot = top() + HEIGHT - 48;
		if (current >= 0) {
			StoryHud.Next next = new StoryHud.Next(now, current, progress.places().get(now.place(current)));
			boolean near = next.place() != null && StoryHud.here(player, next.place());
			if (near) StoryHud.arrow(g, x + 6, foot + 7, StoryHud.bearing(player, next.place()), Sheet.WHITE);
			g.text(font, StoryHud.distance(player, next), x + (near ? 18 : 0), foot, Sheet.INK, false);
			if (near) g.text(font, Component.translatable("hud.mcu.story_at", next.place().x(), next.place().z()), x + 18, foot + 10, Sheet.SOFT, false);
		}
		rewards(g, now.mission(), done, x + wide, foot, mouseX, mouseY);
	}

	private void rewards(GuiGraphicsExtractor g, Mission mission, boolean done, int right, int y, int mouseX, int mouseY) {
		int x = right;
		for (Mission.Reward reward : mission.rewards().reversed()) {
			var item = BuiltInRegistries.ITEM.getOptional(Identifier.parse(reward.item()));
			if (item.isEmpty()) continue;
			ItemStack stack = new ItemStack(item.get(), reward.count());
			x -= 19;
			g.fakeItem(stack, x, y);
			g.itemDecorations(font, stack, x, y);
			if (done) g.fill(x, y, x + 16, y + 16, 0xA0111B26);
			if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) g.setTooltipForNextFrame(font, stack, mouseX, mouseY);
		}
	}

	private static void tick(GuiGraphicsExtractor g, int x, int y, int colour) {
		for (int i = 0; i < 2; i++) g.fill(x + 1 + i, y + 3 + i, x + 3 + i, y + 5 + i, colour);
		for (int i = 0; i < 4; i++) g.fill(x + 3 + i, y + 4 - i, x + 5 + i, y + 6 - i, colour);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		int row = rowAt(event.x(), event.y());
		List<Row> rows = rows(Stories.progress(minecraft.player));
		if (row < 0 || row >= rows.size() || rows.get(row).entry() == null) return super.mouseClicked(event, doubled);
		chosen = rows.get(row).entry().id();
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sideways, double up) {
		scroll -= (int) Math.signum(up);
		return true;
	}

	/** The key that opened it closes it. */
	@Override
	public boolean keyPressed(KeyEvent event) {
		if (!McuKeyMappings.journalKey().matches(event)) return super.keyPressed(event);
		onClose();
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
