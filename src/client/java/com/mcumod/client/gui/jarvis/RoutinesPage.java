package com.mcumod.client.gui.jarvis;

import com.mcumod.assistant.Suits;
import com.mcumod.client.gui.Sheet;
import com.mcumod.client.gui.jarvis.RoutineDraft.Action;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.stark.jarvis.Device;
import com.mcumod.phases.stark.jarvis.DeviceKind;
import com.mcumod.phases.stark.jarvis.DeviceNames;
import com.mcumod.phases.stark.jarvis.JarvisPayloads.Entry;
import com.mcumod.phases.stark.jarvis.talk.Routine;
import com.mcumod.phases.stark.jarvis.talk.Routine.Kind;
import com.mcumod.phases.stark.jarvis.talk.RoutinePayloads.Act;
import com.mcumod.phases.stark.jarvis.talk.RoutinePayloads.View;
import com.mcumod.phases.stark.jarvis.talk.Routines;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

/** The routines of a base, and over the whole tab the one that is open: its name, and what it does one thing after the other. */
final class RoutinesPage extends JarvisPage {

	/** Of the list, then of what a routine does, then of what can be chosen. */
	private static final int LINE = 20, STEP = 18, CHOICE = 14;
	/** Without what shows how far down one is. */
	private static final int ROW = WIDTH - 6;
	/** Where the kind of an action is, then what it is about; what is kept at the end of a row to move it or take it away. */
	private static final int KIND = 18, TARGET = 82, MOVES = 42, LEVEL = 78, CHOICES = 170;
	/** Ticks a question waits for its answer, and those before the server is asked again for what it did not tell. */
	private static final int SURE = 60, AGAIN = 40;

	/** What can be pressed in the row of an action, whichever it is. */
	private final class Line {
		final Key kind, target, up, down, cross;
		final Bar bar;

		Line(int index) {
			kind = new Key(TARGET - KIND - 4, 16, Component.empty(), () -> {
				draft.cycle(index, firstRelay());
				screen.arrange();
			}).in(steps);
			target = new Key(10, 16, Component.empty(), () -> choose(index)).in(steps);
			up = small("screen.mcu.jarvis_up", Pictogram.UP, () -> move(index, -1));
			down = small("screen.mcu.jarvis_down", Pictogram.DOWN, () -> move(index, 1));
			cross = small("screen.mcu.jarvis_remove", Pictogram.CROSS, () -> {
				draft.remove(index);
				screen.arrange();
			});
			bar = new Bar(steps, LEVEL, Component.translatable("screen.mcu.jarvis_level"), () -> draft.actions().get(index).level, level -> draft.actions().get(index).level = level);
		}

		private Key small(String name, Pictogram icon, Runnable press) {
			return new Key(12, 16, Component.translatable(name), press).in(steps)
					.look((g, key, lit) -> icon.draw(g, key.getX(), key.getY(), key.getWidth(), key.getHeight(), lit ? icon == Pictogram.CROSS ? Sheet.REFUSED : Sheet.WHITE : Sheet.SOFT));
		}

		List<AbstractWidget> widgets(Action action) {
			return action.kind == Kind.LEVEL ? List.of(kind, target, bar, up, down, cross) : List.of(kind, target, up, down, cross);
		}
	}

	/** Something an action can be about. */
	private record Choice(Component name, int color, Runnable take) {
	}

	private final Pane list = new Pane(), steps = new Pane(), choices = new Pane();
	private final List<Key> rows = new ArrayList<>(), runs = new ArrayList<>(), chosen = new ArrayList<>();
	private final List<Line> lines = new ArrayList<>();
	private final Key fresh, back, add, save, delete;
	private final NameField name;

	/** Null until the server has told them. */
	private List<Routine> routines;
	/** The one that is open; null for the list. */
	private RoutineDraft draft;
	/** Asked to be saved, and what was in the field then; null once that is done or refused. */
	private Routine sent;
	private String typed;
	private boolean asked, removing;
	private int choosing = -1, sure, leaving, waiting;

	RoutinesPage(JarvisServerScreen screen) {
		super(screen);
		for (int i = 0; i < Routines.MOST; i++) {
			int index = i;
			rows.add(new Key(ROW - 70, LINE, Component.empty(), () -> edit(routines.get(index))).in(list).look((g, key, lit) -> {
			}));
			runs.add(new Key(62, 14, Component.translatable("screen.mcu.jarvis_run"), () -> screen.ask(Act.RUN, routines.get(index).name(), null)).in(list).icon(Pictogram.RUN));
		}
		for (int i = 0; i < Routine.STEPS; i++) lines.add(new Line(i));
		fresh = new Key(ROW, LINE, Component.translatable("screen.mcu.jarvis_new_routine"), () -> edit(null)).in(list).look(this::words);
		add = new Key(ROW, STEP, Component.translatable("screen.mcu.jarvis_add"), this::add).in(steps).look(this::words);
		back = new Key(16, 16, Component.translatable("screen.mcu.jarvis_back"), this::back).icon(Pictogram.BACK);
		save = new Key(94, 16, Component.translatable("screen.mcu.jarvis_save"), this::save);
		delete = new Key(94, 16, Component.empty(), this::delete);
		name = new NameField(null, WIDTH - 20, 0, this::save);
	}

	@Override
	Component title() {
		return routines == null ? Component.translatable("screen.mcu.jarvis_routines") : Component.translatable("screen.mcu.jarvis_routines_count", routines.size());
	}

	// ------------------------------------------------------------------------------------------------ what the server says

	@Override
	void opened() {
		asked = true;
		screen.ask(Act.LOOK, "", null);
	}

	void told(View now) {
		routines = now.routines();
		if (now.answer().isPresent() && sent != null) {
			if (routines.contains(sent)) {
				draft.kept(sent);
				if (name.text().equals(typed)) name.text(sent.name());
				sent = null;
			} else if (!now.answer().get().isDone()) sent = null;
		}
		if (draft == null) return;
		if (removing && now.answer().isPresent()) {
			removing = false;
			if (routines.stream().noneMatch(one -> one.name().equals(draft.which()))) {
				shut();
				return;
			}
		}
		if (draft.told(routines, name.text())) {
			choosing = -1;
			name.text(draft.which());
		}
	}

	@Override
	void tick() {
		if (asked && routines == null && ++waiting % AGAIN == 0) screen.ask(Act.LOOK, "", null);
		if (leaving > 0) leaving--;
		if (sure > 0) sure--;
		if (draft != null && screen.manages()) name.tick();
	}

	// ------------------------------------------------------------------------------------------------ what one does

	private void edit(Routine routine) {
		draft = new RoutineDraft(routine);
		sent = null;
		removing = false;
		sure = leaving = 0;
		name.text(routine == null ? "" : routine.name());
		steps.top();
		screen.arrange();
		screen.setFocused(routine == null ? name.field : null);
	}

	private void shut() {
		draft = null;
		sent = null;
		choosing = -1;
		leaving = 0;
	}

	private void back() {
		if (!mayLeave()) return;
		shut();
		screen.arrange();
	}

	@Override
	boolean mayLeave() {
		if (draft == null || !screen.manages() || leaving > 0 || !draft.changed(name.text())) return true;
		leaving = SURE;
		screen.say(Component.translatable("screen.mcu.jarvis_unsaved"));
		return false;
	}

	private void save() {
		if (!draft.canSave(name.text())) return;
		sent = draft.routine(name.text());
		typed = name.text();
		screen.ask(Act.SAVE, draft.which(), sent);
	}

	private void delete() {
		if (sure == 0) {
			sure = SURE;
			return;
		}
		sure = 0;
		removing = true;
		screen.ask(Act.REMOVE, draft.which(), null);
	}

	private void add() {
		draft.add(firstRelay());
		screen.arrange();
		steps.by(steps.most());
	}

	private void move(int index, int by) {
		int to = draft.move(index, by);
		// The keyboard goes with it.
		if (to != index && screen.getFocused() == (by < 0 ? lines.get(index).up : lines.get(index).down)) screen.setFocused(by < 0 ? lines.get(to).up : lines.get(to).down);
		steps.reveal(to * STEP, STEP);
		screen.arrange();
	}

	// ------------------------------------------------------------------------------------------------ what an action is about

	private List<Entry> relays() {
		return screen.view().devices().stream().filter(entry -> entry.device().kind() == DeviceKind.RELAY).sorted(Comparator.comparing((Entry entry) -> entry.device().name().isEmpty())).toList();
	}

	private BlockPos firstRelay() {
		return relays().stream().findFirst().map(entry -> entry.device().pos()).orElse(null);
	}

	/** Those that come when they are called, in the order of their numbers. */
	private static List<String> suits() {
		return BuiltInRegistries.ITEM.stream().filter(item -> item instanceof MarkSuitPieceItem).map(item -> ((MarkSuitPieceItem) item).suit()).filter(suit -> suit.isPowered() && suit.isAutonomous())
				.map(SuitDefinition::id).filter(id -> id.matches("mark\\d{1,4}")).distinct().sorted(Comparator.comparingInt(id -> Integer.parseInt(id.substring(4)))).toList();
	}

	private static Component suit(String id) {
		return id.isEmpty() ? Component.translatable("screen.mcu.jarvis_first_suit") : Suits.name(id);
	}

	private Choice target(Action action) {
		if (action.kind.isSuit()) return new Choice(suit(action.suit), Sheet.INK, null);
		for (Entry entry : relays()) if (entry.device().pos().equals(action.relay)) return new Choice(entry.device().label(), entry.device().name().isEmpty() ? Sheet.SOFT : Sheet.INK, null);
		return new Choice(Component.translatable("screen.mcu.jarvis_gone"), JarvisServerScreen.AMBER, null);
	}

	private List<Choice> choices(Action action) {
		List<Choice> all = new ArrayList<>();
		if (action.kind.isSuit()) {
			all.add(new Choice(suit(""), action.suit.isEmpty() ? screen.accent() : Sheet.INK, () -> action.suit = ""));
			for (String id : suits()) all.add(new Choice(suit(id), action.suit.equals(id) ? screen.accent() : Sheet.INK, () -> action.suit = id));
			return all;
		}
		for (Entry entry : relays()) {
			Device device = entry.device();
			all.add(new Choice(device.label(), device.pos().equals(action.relay) ? screen.accent() : device.name().isEmpty() ? Sheet.SOFT : Sheet.INK, () -> action.relay = device.pos()));
		}
		return all;
	}

	private void choose(int index) {
		if (choices(draft.actions().get(index)).isEmpty()) return;
		choosing = index;
		choices.top();
		steps.reveal(index * STEP, STEP);
		screen.arrange();
	}

	private void chosen(Runnable take) {
		take.run();
		escape();
	}

	@Override
	boolean escape() {
		if (choosing < 0) return false;
		int was = choosing;
		choosing = -1;
		screen.arrange();
		if (Minecraft.getInstance().getLastInputType().isKeyboard()) screen.setFocused(lines.get(was).target);
		return true;
	}

	@Override
	void clickedAside(double mouseX, double mouseY) {
		if (!choices.contains(mouseX, mouseY)) escape();
	}

	// ------------------------------------------------------------------------------------------------ what is there

	@Override
	void arrange() {
		list.place(x, y, WIDTH, HEIGHT);
		int top = screen.manages() ? NameField.HEIGHT + 4 : 20;
		steps.place(x, y + top, WIDTH, HEIGHT - top - (screen.manages() ? 20 : 0));
		if (screen.view().older().isPresent()) return;
		if (draft == null) listed();
		else opened(draft);
		place();
	}

	private void listed() {
		if (routines == null) return;
		list.content((routines.size() + (screen.manages() ? 1 : 0)) * LINE);
		for (int i = 0; i < routines.size(); i++) {
			rows.get(i).setMessage(Component.literal(routines.get(i).name()));
			screen.take(rows.get(i));
			screen.take(runs.get(i));
		}
		if (screen.manages() && routines.size() < Routines.MOST) screen.take(fresh);
	}

	private void opened(RoutineDraft draft) {
		boolean manage = screen.manages();
		if (choosing >= draft.actions().size() || !manage) choosing = -1;
		steps.content(draft.actions().size() * STEP + (manage && !draft.isFull() ? STEP : 0));
		if (choosing >= 0) {
			int held = chosen.indexOf(screen.getFocused());
			chosen.clear();
			for (Choice choice : choices(draft.actions().get(choosing))) {
				chosen.add(new Key(CHOICES, CHOICE, choice.name, () -> chosen(choice.take)).in(choices).look((g, key, lit) -> {
					if (lit) g.fill(key.getX(), key.getY(), key.getX() + CHOICES, key.getY() + CHOICE, Sheet.HOVER);
					line(g, choice.name, key.getX() + 5, key.getY() + 3, CHOICES - 12, choice.color, -1, -1);
				}));
			}
			choices.content(chosen.size() * CHOICE);
			chosen.forEach(screen::take);
			if (held >= 0 && held < chosen.size()) screen.setFocused(chosen.get(held)); // the server has only said something in the meantime
			return;
		}
		screen.take(back);
		if (!manage) return;
		screen.take(name.field);
		screen.take(name.instead);
		for (int i = 0; i < draft.actions().size(); i++) {
			Action action = draft.actions().get(i);
			Line line = lines.get(i);
			line.kind.setMessage(kind(action));
			line.target.setMessage(target(action).name);
			line.widgets(action).forEach(screen::take);
		}
		if (!draft.isFull()) screen.take(add);
		screen.take(save);
		screen.take(delete);
	}

	private static Component kind(Action action) {
		return Component.translatable("screen.mcu.jarvis_do." + action.kind.getSerializedName());
	}

	private boolean isOwner() {
		var player = Minecraft.getInstance().player;
		return player != null && player.getPlainTextName().equals(screen.view().owner());
	}

	/** Room for what an action is about, and what is at its right. */
	private int room() {
		return ROW - TARGET - (screen.manages() ? MOVES : 4);
	}

	/** Where the lists have slid to. */
	private void place() {
		if (draft == null) {
			for (int i = 0; routines != null && i < routines.size(); i++) {
				rows.get(i).place(x, list.screen(i * LINE));
				runs.get(i).place(x + ROW - 66, list.screen(i * LINE) + 3);
			}
			fresh.place(x, list.screen(routines == null ? 0 : routines.size() * LINE));
			return;
		}
		back.place(x, y);
		name.place(x + 20, y);
		save.place(x, y + HEIGHT - 16);
		delete.place(x + WIDTH - 94, y + HEIGHT - 16);
		save.color = screen.accent();
		save.visible = draft.canSave(name.text());
		delete.visible = !draft.isNew();
		delete.setMessage(Component.translatable(sure > 0 ? "screen.mcu.jarvis_sure" : "screen.mcu.jarvis_delete"));
		delete.ink = sure > 0 ? Sheet.REFUSED : 0;
		for (int i = 0; i < draft.actions().size(); i++) {
			Line line = lines.get(i);
			int at = steps.screen(i * STEP) + 1, end = x + ROW;
			line.kind.place(x + KIND, at);
			line.target.place(x + TARGET, at);
			line.bar.place(x + TARGET + room() - LEVEL, at + 2);
			line.up.place(end - 38, at);
			line.down.place(end - 25, at);
			line.cross.place(end - 12, at);
		}
		add.place(x, steps.screen(draft.actions().size() * STEP));
		if (choosing < 0) return;
		int tall = Math.min(chosen.size(), 7) * CHOICE, row = steps.screen(choosing * STEP), under = row + STEP + 1;
		choices.place(x + TARGET, under + tall < y + HEIGHT ? under : Math.max(y, row - tall - 1), CHOICES, tall);
		for (int i = 0; i < chosen.size(); i++) chosen.get(i).place(choices.x(), choices.screen(i * CHOICE));
	}

	@Override
	void wheel(double mouseX, double mouseY, double down) {
		(draft == null ? list : choosing >= 0 ? choices : steps).by(down);
	}

	@Override
	void focused(GuiEventListener widget) {
		if (choosing >= 0) {
			if (chosen.indexOf(widget) >= 0) choices.reveal(chosen.indexOf(widget) * CHOICE, CHOICE);
			return;
		}
		if (draft == null) {
			int row = widget == fresh ? routines.size() : Math.max(rows.indexOf(widget), runs.indexOf(widget));
			if (row >= 0) list.reveal(row * LINE, LINE);
			return;
		}
		if (widget == add) steps.reveal(draft.actions().size() * STEP, STEP);
		for (int i = 0; i < draft.actions().size(); i++) if (widget instanceof AbstractWidget one && lines.get(i).widgets(draft.actions().get(i)).contains(one)) steps.reveal(i * STEP, STEP);
	}

	// ------------------------------------------------------------------------------------------------ what is seen

	/** A row that is only words, to add something. */
	private void words(GuiGraphicsExtractor g, Key key, boolean lit) {
		if (lit) g.fill(key.getX(), key.getY(), key.getX() + ROW, key.getY() + key.getHeight() - 1, Sheet.HOVER);
		g.text(font, key.getMessage(), key.getX() + 4, key.getY() + (key.getHeight() - 8) / 2, lit ? Sheet.WHITE : screen.accent(), false);
	}

	@Override
	void draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		if (screen.view().older().orElse(null) instanceof BlockPos older) {
			Sheet.paragraph(g, font, Component.translatable("message.mcu.jarvis_server.second", older.getX(), older.getY(), older.getZ()), x + 4, y + 6, WIDTH - 8, 40, Sheet.SOFT);
		} else if (draft != null) editor(g, mouseX, mouseY, delta);
		else if (routines != null) list(g, mouseX, mouseY, delta);
	}

	private void list(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		boolean manage = screen.manages();
		if (routines.isEmpty() && !manage) {
			g.text(font, Component.translatable("screen.mcu.jarvis_no_routine"), x + 4, y + 6, Sheet.SOFT, false);
			return;
		}
		open(g, list);
		place();
		for (int i = 0; i < routines.size(); i++) {
			int at = list.screen(i * LINE);
			if (at + LINE <= list.y() || at >= list.y() + list.height()) continue;
			Key row = rows.get(i);
			row.extractRenderState(g, mouseX, mouseY, delta);
			if (row.isLit()) g.fill(x, at, x + ROW, at + LINE - 1, Sheet.HOVER);
			g.fill(x, at + LINE - 1, x + ROW, at + LINE, Sheet.FAINT);
			int size = routines.get(i).steps().size();
			Component count = size == 1 ? Component.translatable("screen.mcu.jarvis_action") : Component.translatable("screen.mcu.jarvis_actions", size);
			int right = x + ROW - 74;
			g.text(font, count, right - font.width(count), at + 6, Sheet.SOFT, false);
			line(g, Component.literal(routines.get(i).name()), x + 4, at + 6, right - font.width(count) - x - 12, Sheet.WHITE, mouseX, mouseY);
			runs.get(i).extractRenderState(g, mouseX, mouseY, delta);
		}
		if (manage && routines.size() < Routines.MOST) fresh.extractRenderState(g, mouseX, mouseY, delta);
		else if (manage) line(g, Component.translatable("screen.mcu.jarvis_routines_full", Routines.MOST), x + 4, list.screen(routines.size() * LINE) + 6, ROW - 8, Sheet.SOFT, mouseX, mouseY);
		close(g, list);
	}

	private void editor(GuiGraphicsExtractor g, int realX, int realY, float delta) {
		boolean manage = screen.manages();
		int mouseX = choosing < 0 ? realX : -1, mouseY = choosing < 0 ? realY : -1; // what is behind the list does not answer
		open(g, steps);
		place();
		for (int i = 0; i < draft.actions().size(); i++) {
			int at = steps.screen(i * STEP);
			if (at + STEP > steps.y() && at < steps.y() + steps.height()) action(g, i, at, manage, mouseX, mouseY, delta);
		}
		if (manage && !draft.isFull()) add.extractRenderState(g, mouseX, mouseY, delta);
		close(g, steps);
		back.extractRenderState(g, mouseX, mouseY, delta);
		if (!manage) {
			line(g, Component.literal(draft.which()), x + 22, y + 4, WIDTH - 26, Sheet.WHITE, mouseX, mouseY);
			return;
		}
		name.draw(g, screen.assistant(), mouseX, mouseY, delta);
		save.extractRenderState(g, mouseX, mouseY, delta);
		delete.extractRenderState(g, mouseX, mouseY, delta);
		if (choosing < 0) return;
		g.nextStratum();
		g.fill(choices.x() - 1, choices.y() - 1, choices.x() + CHOICES + 1, choices.y() + choices.height() + 1, Sheet.EDGE);
		g.fill(choices.x(), choices.y(), choices.x() + CHOICES, choices.y() + choices.height(), Sheet.WELL);
		open(g, choices);
		for (Key choice : chosen) choice.extractRenderState(g, realX, realY, delta);
		close(g, choices);
	}

	private void action(GuiGraphicsExtractor g, int index, int at, boolean manage, int mouseX, int mouseY, float delta) {
		Action action = draft.actions().get(index);
		Line line = lines.get(index);
		String number = index + 1 + ".";
		g.text(font, number, x + KIND - 4 - font.width(number), at + 5, Sheet.SOFT, false);
		Choice target = target(action);
		int room = room();
		if (action.kind == Kind.LEVEL) {
			room -= LEVEL + 6;
			line.bar.color = screen.accent();
			line.bar.extractRenderState(g, manage ? mouseX : -1, manage ? mouseY : -1, delta);
		} else if (action.kind.isSuit() && !isOwner()) {
			Component only = Component.translatable("screen.mcu.jarvis_owner_only");
			int[] share = DeviceRows.share(room - 6, font.width(target.name) + (manage ? 8 : 0), font.width(only));
			line(g, only, x + TARGET + room - share[1], at + 5, share[1], Sheet.SOFT, mouseX, mouseY);
			room = share[0];
		}
		if (!manage) {
			g.text(font, kind(action), x + KIND, at + 5, Sheet.INK, false);
			line(g, target.name, x + TARGET, at + 5, room, target.color, mouseX, mouseY);
			return;
		}
		line.kind.extractRenderState(g, mouseX, mouseY, delta);
		line.target.setWidth(room);
		line.target.ink = target.color;
		line.target.extractRenderState(g, mouseX, mouseY, delta);
		line.up.extractRenderState(g, mouseX, mouseY, delta);
		line.down.extractRenderState(g, mouseX, mouseY, delta);
		line.cross.extractRenderState(g, mouseX, mouseY, delta);
	}
}
