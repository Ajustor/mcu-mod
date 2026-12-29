package com.mcumod.client.gui.jarvis;

import com.mcumod.client.assistant.Assistant;
import com.mcumod.client.assistant.BaseRoutines;
import com.mcumod.client.assistant.JarvisBase;
import com.mcumod.client.gui.Sheet;
import com.mcumod.phases.stark.jarvis.Answer;
import com.mcumod.phases.stark.jarvis.JarvisPayloads.Act;
import com.mcumod.phases.stark.jarvis.JarvisPayloads.View;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.jarvis.ServerState;
import com.mcumod.phases.stark.jarvis.talk.Routine;
import com.mcumod.phases.stark.jarvis.talk.RoutinePayloads;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/**
 * The server of a base: how it is doing, what is on its cables, its routines, and who may command it. It only ever shows what the server said, and
 * asks it for everything. The server goes on telling while the player reads or types: that changes what is shown, never what is being written.
 */
public class JarvisServerScreen extends Screen {

	/** To the server. Tests listen in its place. */
	public interface Link {
		void ask(BlockPos server, Act act, BlockPos device, int value, String text);

		void routine(BlockPos server, RoutinePayloads.Act act, String which, Routine routine);
	}

	public static final int WIDTH = 304, HEIGHT = 232;
	/** The lamps of the block itself. */
	static final int CYAN = 0xFF4CCBFF, AMBER = 0xFFFFA02E;
	private static final int HEADER = 26, TABS = HEADER + 4, TAB = 16, PAGE = TABS + TAB + 4, SAID = HEIGHT - 14;
	/** Ticks between two questions about how it is all doing, those an answer stays, and those a server may say nothing. */
	private static final int LOOK = 10, STAY = 60, SILENCE = 60;
	private static final Link SERVER = new Link() {
		@Override
		public void ask(BlockPos server, Act act, BlockPos device, int value, String text) {
			if (act == Act.LOOK) JarvisBase.look(server);
			else JarvisBase.ask(server, act, device, value, text);
		}

		@Override
		public void routine(BlockPos server, RoutinePayloads.Act act, String which, Routine routine) {
			switch (act) {
				case LOOK -> BaseRoutines.look(server);
				case SAVE -> BaseRoutines.save(server, which, routine);
				case REMOVE -> BaseRoutines.remove(server, which);
				case RUN -> BaseRoutines.run(server, which);
			}
		}
	};

	private final Link link;
	private final RoutinesPage routines;
	/** In the order of their tabs: a new one only has to be here. */
	private final List<JarvisPage> pages;
	private final List<Key> tabs = new ArrayList<>();
	private View view;
	private JarvisPage page;
	private Component said;
	private int saidFor, age, silent;

	public JarvisServerScreen(View view, Link link) {
		super(Component.translatable("block.mcu.jarvis_server"));
		this.view = view;
		this.link = link;
		routines = new RoutinesPage(this);
		pages = List.of(new DevicesPage(this), routines, new AccessPage(this));
		page = pages.getFirst();
		for (JarvisPage one : pages) {
			Key tab = new Key((JarvisPage.WIDTH - 6 * (pages.size() - 1)) / pages.size(), TAB, Component.empty(), () -> choose(one));
			tabs.add(tab);
			one.told(view);
		}
	}

	public static void register() {
		JarvisBase.listen(view -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.gui.screen() instanceof JarvisServerScreen screen && screen.view.server().equals(view.server())) screen.told(view);
			else if (view.open()) mc.setScreenAndShow(new JarvisServerScreen(view, SERVER));
		});
		BaseRoutines.listen(view -> {
			if (Minecraft.getInstance().gui.screen() instanceof JarvisServerScreen screen && screen.view.server().equals(view.server())) screen.told(view);
		});
	}

	// ------------------------------------------------------------------------------------------------ what the server says

	public void told(View now) {
		view = now;
		silent = 0;
		now.answer().ifPresent(this::answered);
		pages.forEach(one -> one.told(now));
		arrange();
	}

	public void told(RoutinePayloads.View now) {
		now.answer().ifPresent(this::answered);
		routines.told(now);
		arrange();
	}

	/** What was done can be seen; only what was not is said. */
	private void answered(Answer answer) {
		if (answer.isDone()) saidFor = 0;
		else say(answer.words());
	}

	/** On the bottom line, for three seconds. */
	void say(Component words) {
		said = words;
		saidFor = STAY;
	}

	/** What is on the bottom line now; null for nothing. */
	public Component said() {
		return saidFor > 0 ? said : null;
	}

	View view() {
		return view;
	}

	boolean manages() {
		return view.right().mayManage();
	}

	/** The colour of all it can do, as that of its lamps. */
	int accent() {
		return switch (view.state()) {
			case ON -> CYAN;
			case RESERVE -> AMBER;
			case OFF, SECOND -> Sheet.SOFT;
		};
	}

	String assistant() {
		return name(view.assistant());
	}

	static String name(String id) {
		for (Assistant one : Assistant.values()) if (one.id().equals(id)) return one.title.toUpperCase(Locale.ROOT);
		return id.toUpperCase(Locale.ROOT);
	}

	// ------------------------------------------------------------------------------------------------ what is asked of it

	void ask(Act act, BlockPos device, int value, String text) {
		link.ask(view.server(), act, device, value, text);
	}

	void ask(Act act, String text) {
		ask(act, view.server(), 0, text);
	}

	void ask(RoutinePayloads.Act act, String which, Routine routine) {
		link.routine(view.server(), act, which, routine);
	}

	// ------------------------------------------------------------------------------------------------ what is there

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return Math.max(2, (height - HEIGHT) / 2);
	}

	@Override
	protected void init() {
		arrange();
	}

	/** At another size, everything is where it was: nothing is made again. */
	@Override
	protected void repositionElements() {
		arrange();
	}

	/** Puts on the screen what there is now. Whatever is still there keeps the keyboard. */
	void arrange() {
		clearWidgets();
		int x = left() + 8;
		for (int i = 0; i < tabs.size(); i++) {
			Key tab = tabs.get(i);
			tab.place(x + i * (tab.getWidth() + 6), top() + TABS);
			tab.setMessage(pages.get(i).title());
			tab.color = pages.get(i) == page ? accent() : 0;
			addWidget(tab);
		}
		page.x = x;
		page.y = top() + PAGE;
		page.arrange();
		if (getFocused() != null && !children().contains(getFocused())) setFocused(null);
	}

	/** For its pages: something that can be pressed or written on, and that they draw. */
	void take(AbstractWidget widget) {
		addWidget(widget);
	}

	private void choose(JarvisPage other) {
		if (other == page) return;
		page.escape();
		page = other;
		page.opened();
		arrange();
	}

	@Override
	public void tick() {
		// It does not answer those who may not command it any more: what is shown would never change again.
		if (!isThere() || ++silent > SILENCE) {
			super.onClose(); // no question about what was not saved: it could not be
			return;
		}
		if (saidFor > 0) saidFor--;
		if (++age % LOOK == 0) ask(Act.LOOK, "");
		pages.forEach(JarvisPage::tick);
	}

	private boolean isThere() {
		BlockPos at = view.server();
		return minecraft.player != null && minecraft.level.getBlockEntity(at) instanceof JarvisServerBlockEntity
				&& (minecraft.player.isWithinBlockInteractionRange(at, 4) || minecraft.player.isWithinBlockInteractionRange(at.above(), 4));
	}

	@Override
	public void onClose() {
		for (JarvisPage one : pages) if (!one.mayLeave()) return;
		super.onClose();
	}

	@Override
	public void removed() {
		pages.forEach(JarvisPage::leave);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ------------------------------------------------------------------------------------------------ mouse and keyboard

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		if (super.mouseClicked(event, doubled)) return true;
		page.clickedAside(event.x(), event.y());
		return false;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
		page.wheel(mouseX, mouseY, -dy * 30);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		return event.isEscape() && page.escape() || super.keyPressed(event);
	}

	@Override
	protected void changeFocus(ComponentPath path) {
		super.changeFocus(path);
		page.focused(getFocused());
	}

	// ------------------------------------------------------------------------------------------------ what is seen

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		int x = left(), y = top(), accent = accent();
		Sheet.sheet(g, x, y, WIDTH, HEIGHT);
		lens(g, x + 17, y + 13, accent);
		Component state = view.state() == ServerState.RESERVE ? Component.translatable("screen.mcu.jarvis_reserve", Math.ceilDiv(view.reserve(), 20))
				: Component.translatable(view.state() == ServerState.ON ? "screen.mcu.jarvis_on" : "screen.mcu.jarvis_off");
		int chip = font.width(state) + 14, from = x + WIDTH - 10 - chip;
		Sheet.plate(g, from, y + 6, chip, 14, Sheet.WELL, 4, 0);
		Sheet.frame(g, from, y + 6, chip, 14, accent, 4, 0);
		g.text(font, state, from + 7, y + 9, accent, false);
		Sheet.title(g, font, Component.literal(assistant()), x + 30, y + 6, from - x - 40, accent);
		g.fill(x + 1, y + HEADER, x + WIDTH - 1, y + HEADER + 1, accent);
	}

	/** That of the block: a ring that breathes while it has current. */
	private void lens(GuiGraphicsExtractor g, int x, int y, int accent) {
		float breath = view.state().works() ? 0.5f + 0.5f * (float) Math.sin(Util.getMillis() % 3000 * Math.PI * 2 / 3000) : 0;
		disc(g, x, y, 7, mix(Sheet.dim(accent), accent, breath));
		disc(g, x, y, 5, Sheet.WELL);
		disc(g, x, y, 2, mix(accent, Sheet.WHITE, breath * 0.5f));
	}

	private static void disc(GuiGraphicsExtractor g, int x, int y, int radius, int color) {
		for (int row = -radius; row < radius; row++) {
			int half = (int) Math.round(Math.sqrt(radius * radius - (row + 0.5) * (row + 0.5)));
			g.fill(x - half, y + row, x + half, y + row + 1, color);
		}
	}

	private static int mix(int from, int to, float part) {
		int mixed = 0xFF000000;
		for (int shift = 0; shift < 24; shift += 8) mixed |= Math.round((from >> shift & 0xFF) * (1 - part) + (to >> shift & 0xFF) * part) << shift;
		return mixed;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		for (Key tab : tabs) tab.extractRenderState(g, mouseX, mouseY, delta);
		page.draw(g, mouseX, mouseY, delta);
		if (saidFor <= 0) return;
		Sheet.plate(g, left() + 8, top() + SAID - 4, JarvisPage.WIDTH, 15, Sheet.dim(Sheet.REFUSED), 0, 4);
		page.line(g, said, left() + 16, top() + SAID, WIDTH - 32, Sheet.WHITE, mouseX, mouseY);
	}
}
