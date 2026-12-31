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
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** The missions, and the contracts once somebody gives any: see {@link ContractsPage}. The missions: on the left those behind and the one at hand, on the right what it asks for, how far one is, and which way to go. */
public class JournalScreen extends Screen {

	static final int WIDTH = 330, HEIGHT = 214, LIST = 112, ROW = 17;
	private static final int ROWS = 9;
	static final int DONE = 0xFF7FB58A, NOW = 0xFFE3C06A;

	/** Of an act when there is no mission. */
	private record Row(String act, Story.Entry entry) {
	}

	private String chosen;
	private int scroll;
	private Sheet.Press quiet;
	/** Null until it opens: the page is chosen then, never again. */
	private Boolean contracts;
	private final ContractsPage page = new ContractsPage(this);
	private final Tab[] tabs = new Tab[2];

	public JournalScreen() {
		super(Component.translatable("screen.mcu.journal"));
	}

	int left() {
		return (width - WIDTH) / 2;
	}

	int top() {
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
		if (!open.isEmpty()) return open.getFirst();
		// Nothing to do: the last thing they did, for their side if they did any.
		List<Story.Entry> done = story().entries().stream().filter(entry -> progress.isDone(entry.id())).toList();
		return done.stream().filter(entry -> story().isTold(progress, entry)).reduce((first, last) -> last).orElse(done.isEmpty() ? null : done.getLast());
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
		page.read(minecraft.player);
		if (contracts == null) contracts = ContractSums.isPressing(page.view());
		contracts &= page.exists();
		StoryProgress progress = Stories.progress(minecraft.player);
		Story.Entry now = shown(progress);
		if (now != null) scroll = Math.max(0, rows(progress).indexOf(new Row(now.act(), now)) - ROWS + 2);
		if (contracts) page.init();
		else addRenderableWidget(quiet = new Sheet.Press(left() + LIST + 10, top() + HEIGHT - 26, WIDTH - LIST - 32, 16, Component.empty(), 0, b ->
				ClientPlayNetworking.send(new QuietPayload(!Stories.progress(minecraft.player).quiet()))));
		if (!page.exists()) return;
		int right = left() + WIDTH - 18; // short of the corner that is cut off
		for (boolean to : new boolean[]{true, false}) {
			Tab tab = new Tab(right, to);
			right -= tab.getWidth() + 12;
			tabs[to ? 1 : 0] = tab;
		}
		for (Tab tab : tabs) addRenderableWidget(tab);
	}

	<T extends AbstractWidget> T take(T widget) {
		return addRenderableWidget(widget);
	}

	/** With the keyboard, one starts from the contract that is shown: nothing happens for having pressed Enter once too often. */
	@Override
	protected void setInitialFocus() {
		if (contracts && minecraft.getLastInputType().isKeyboard()) setFocused(page.row());
		else super.setInitialFocus();
	}

	/** Its widgets again, for there are others now. Whoever goes by the keyboard stays where they were, if that is still there. */
	void again() {
		GuiEventListener had = getFocused();
		int from = scroll;
		rebuildWidgets();
		scroll = from;
		for (GuiEventListener one : children()) {
			if (had instanceof Tab tab && one instanceof Tab other && tab.to == other.to || ContractsPage.isSame(had, one)) setFocused(one);
		}
	}

	private void show(boolean page) {
		if (contracts == page) return;
		contracts = page;
		again();
	}

	@Override
	public void tick() {
		if (minecraft.player != null && page.tick(minecraft.player)) again();
	}

	/** What the server answers would be behind the sheet. */
	public static void register() {
		ClientReceiveMessageEvents.GAME.register((said, overlay) -> {
			if (overlay && Minecraft.getInstance().gui.screen() instanceof JournalScreen journal) journal.page.hear(said);
		});
	}

	/** One of the two names in the title bar. */
	private final class Tab extends Button {

		private final boolean to;

		private Tab(int right, boolean to) {
			super(0, top() + 5, 0, 15, Component.translatable("screen.mcu.contracts." + (to ? "contracts" : "missions")), b -> show(to), name -> {
				MutableComponent all = Component.translatable("gui.narrate.tab", Component.translatable("screen.mcu.contracts." + (to ? "contracts" : "missions")));
				return to && page.view().invitation().isPresent() ? all.append(", ").append(Component.translatable("screen.mcu.contracts.waiting")) : all;
			});
			this.to = to;
			setWidth(font.width(getMessage()));
			setX(right - getWidth());
		}

		@Override
		protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
			boolean here = contracts == to;
			g.text(font, getMessage(), getX(), top() + 9, here ? Sheet.WHITE : isHoveredOrFocused() ? Sheet.INK : Sheet.SOFT, false);
			if (here) g.fill(getX(), top() + 19, getRight(), top() + 20, to ? page.accent() : NOW);
			else if (isFocused()) g.fill(getX(), top() + 19, getRight(), top() + 20, Sheet.EDGE);
			if (to) page.view().invitation().ifPresent(one -> g.fill(getRight() + 2, top() + 8, getRight() + 5, top() + 11, ContractsPage.accent(minecraft.player, one.contract(), one.rival())));
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		LocalPlayer player = minecraft.player;
		if (player == null) return;
		Sheet.sheet(g, left(), top(), WIDTH, HEIGHT);
		g.text(font, title, left() + 10, top() + 9, Sheet.INK);
		if (contracts) {
			page.draw(g, player, mouseX, mouseY);
			return;
		}
		StoryProgress progress = Stories.progress(player);
		quiet.setMessage(Component.translatable(progress.quiet() ? "screen.mcu.journal_remind" : "screen.mcu.journal_quiet"));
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
			StoryHud.way(g, font, player, next.place(), StoryHud.distance(player, next), x, foot);
		}
		rewards(g, now.mission().rewards(), done, x + wide, foot, mouseX, mouseY);
	}

	void rewards(GuiGraphicsExtractor g, List<Mission.Reward> rewards, boolean done, int right, int y, int mouseX, int mouseY) {
		int x = right;
		for (Mission.Reward reward : rewards.reversed()) {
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
		if (contracts) return super.mouseClicked(event, doubled);
		int row = rowAt(event.x(), event.y());
		List<Row> rows = rows(Stories.progress(minecraft.player));
		if (row < 0 || row >= rows.size() || rows.get(row).entry() == null) return super.mouseClicked(event, doubled);
		chosen = rows.get(row).entry().id();
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sideways, double up) {
		if (!contracts) scroll -= (int) Math.signum(up);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		page.release();
		return super.mouseReleased(event);
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		page.release();
		return super.keyReleased(event);
	}

	/** The key that opened it closes it. Left and right turn the page, but between two buttons side by side. */
	@Override
	public boolean keyPressed(KeyEvent event) {
		if (page.exists() && event.isCycleFocus() && event.hasControlDown()) {
			show(!contracts);
			return true;
		}
		if (page.exists() && (event.isLeft() || event.isRight()) && !(contracts && page.isBeside(getFocused()))) {
			show(event.isRight());
			return true;
		}
		if (!McuKeyMappings.journalKey().matches(event)) return super.keyPressed(event);
		onClose();
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
