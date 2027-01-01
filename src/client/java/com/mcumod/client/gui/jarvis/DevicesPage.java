package com.mcumod.client.gui.jarvis;

import com.mcumod.client.config.ModLanguage;
import com.mcumod.client.gui.Sheet;
import com.mcumod.client.gui.jarvis.DeviceRows.Part;
import com.mcumod.client.gui.jarvis.DeviceRows.Row;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.jarvis.Device;
import com.mcumod.phases.stark.jarvis.DeviceKind;
import com.mcumod.phases.stark.jarvis.DeviceNames;
import com.mcumod.phases.stark.jarvis.JarvisPayloads.Act;
import com.mcumod.phases.stark.jarvis.JarvisPayloads.Entry;
import com.mcumod.phases.stark.jarvis.JarvisPayloads.View;
import com.mcumod.phases.stark.jarvis.JarvisRules;
import com.mcumod.phases.stark.jarvis.Measure;
import com.mcumod.phases.stark.jarvis.RelayMode;
import com.mcumod.phases.stark.jarvis.RelaySignal;
import com.mcumod.phases.stark.jarvis.talk.Departures;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.Block;

/** Everything on the cables: what each is doing, a switch for the relays, and under the one that is open all that can be set. */
final class DevicesPage extends JarvisPage {

	/** Of a row, without what shows how far down one is; then where its name begins, and what is under it. */
	private static final int ROW = WIDTH - 6, IN = 22, UNDER = ROW - IN - 4;
	private static final int SWITCH = 26, FIELDS = 44, ROUTINES = 72, FILTER = Field.TALL + 4, NOTE = 14;

	/** What can be pressed in a row; what is under it is only made once it is open. */
	private final class Parts {
		final BlockPos pos;
		Entry entry;
		final Key line, toggle;
		NameField name;
		NameDraft draft;
		Key pencil, shorter, longer;
		Bar bar;
		final List<Key> modes = new ArrayList<>();
		final Setting level = new Setting(), length = new Setting();
		/** The routine before and the next one, for when the pod leaves, then for when it is back. */
		final List<Key> leaves = new ArrayList<>(), returns = new ArrayList<>();

		Parts(Entry entry) {
			pos = entry.device().pos();
			this.entry = entry;
			line = new Key(ROW, DeviceRows.ROW, Component.empty(), () -> press(pos)).in(pane).look((g, key, lit) -> {
			});
			toggle = new Key(SWITCH, 12, Component.empty(), () -> screen.ask(Act.TOGGLE, pos, 0, "")).in(pane).look(this::drawSwitch);
		}

		RelaySignal signal() {
			return entry.relay().orElse(RelaySignal.NEW);
		}

		void unfold() {
			if (bar != null) return;
			draft = new NameDraft(entry.device().name());
			name = new NameField(pane, UNDER, Field.TALL + 4, this::rename);
			name.text(entry.device().name());
			pencil = new Key(Field.TALL, Field.TALL, Component.translatable("screen.mcu.jarvis_rename"), this::pencil).in(pane).icon(Pictogram.PENCIL);
			for (RelayMode mode : RelayMode.values()) {
				modes.add(new Key((UNDER - FIELDS - 8) / 3, 16, Component.translatable("screen.mcu.jarvis_mode." + mode.getSerializedName()), () -> screen.ask(Act.MODE, pos, mode.ordinal(), "")).in(pane));
			}
			shorter = new Key(20, 16, Component.translatable("screen.mcu.jarvis_shorter"), () -> last(false)).in(pane).look((g, key, lit) -> sign(g, key, lit, "−"));
			longer = new Key(20, 16, Component.translatable("screen.mcu.jarvis_longer"), () -> last(true)).in(pane).look((g, key, lit) -> sign(g, key, lit, "+"));
			turns(leaves, Act.LEAVES);
			turns(returns, Act.RETURNS);
			bar = new Bar(pane, UNDER - FIELDS, Component.translatable("screen.mcu.jarvis_level"), () -> level.shown(signal().strength()), level::choose);
		}

		void fold() {
			settle();
			bar = null;
			name = null;
			modes.clear();
			leaves.clear();
			returns.clear();
		}

		private void turns(List<Key> both, Act act) {
			both.add(new Key(20, 16, Component.translatable("screen.mcu.jarvis_previous"), () -> screen.ask(act, pos, -1, "")).in(pane).look((g, key, lit) -> sign(g, key, lit, "−")));
			both.add(new Key(20, 16, Component.translatable("screen.mcu.jarvis_next"), () -> screen.ask(act, pos, 1, "")).in(pane).look((g, key, lit) -> sign(g, key, lit, "+")));
		}

		private void last(boolean longer) {
			length.choose(DeviceRows.length(length.shown(signal().length()), longer));
		}

		private void rename() {
			if (name.text().equals(entry.device().name())) return;
			draft.sent(name.text());
			screen.ask(Act.NAME, pos, 0, name.text());
		}

		/** Takes what was written, or lets one write. */
		private void pencil() {
			if (!name.text().equals(entry.device().name())) {
				rename();
				return;
			}
			screen.setFocused(name.field);
			name.field.moveCursorToEnd(false);
			name.field.setHighlightPos(0);
		}

		void told(Entry now, boolean answered) {
			entry = now;
			if (name != null) name.text(draft.told(name.text(), now.device().name()));
			if (!answered) return;
			level.answered();
			length.answered();
		}

		void tick() {
			ask(Act.LEVEL, level.tick());
			ask(Act.PULSE, length.tick());
			if (name != null) name.tick();
		}

		void settle() {
			ask(Act.LEVEL, level.ask());
			ask(Act.PULSE, length.ask());
		}

		private void ask(Act act, int value) {
			if (value != Setting.NOTHING) screen.ask(act, pos, value, "");
		}

		private void drawSwitch(GuiGraphicsExtractor g, Key key, boolean lit) {
			int x = key.getX(), y = key.getY(), w = key.getWidth(), h = key.getHeight(), strength = signal().strength();
			boolean on = strength > 0;
			g.fill(x, y, x + w, y + h, on ? screen.accent() : Sheet.WELL);
			g.outline(x, y, w, h, lit ? Sheet.WHITE : on ? screen.accent() : Sheet.EDGE);
			int knob = on ? x + w - 10 : x + 2;
			g.fill(knob, y + 2, knob + 8, y + h - 2, on ? Key.DARK : Sheet.SOFT);
			if (signal().mode() != RelayMode.LEVEL) return;
			String number = String.valueOf(strength);
			g.text(font, number, (on ? x + 9 : x + w - 8) - font.width(number) / 2, y + 2, on ? Key.DARK : Sheet.SOFT, false);
		}

		private void sign(GuiGraphicsExtractor g, Key key, boolean lit, String sign) {
			Sheet.plate(g, key.getX(), key.getY(), key.getWidth(), key.getHeight(), lit ? Sheet.HOVER : Sheet.WELL, 4, 0);
			Sheet.frame(g, key.getX(), key.getY(), key.getWidth(), key.getHeight(), lit ? Sheet.WHITE : Sheet.EDGE, 4, 0);
			g.text(font, sign, key.getX() + (key.getWidth() - font.width(sign)) / 2, key.getY() + 4, key.active ? Sheet.INK : Sheet.FAINT, false);
		}
	}

	private final Pane pane = new Pane();
	private final Field filter;
	private final Map<BlockPos, Parts> parts = new HashMap<>();
	private List<Row> rows = List.of();
	private BlockPos open;

	DevicesPage(JarvisServerScreen screen) {
		super(screen);
		filter = new Field(null, WIDTH, DeviceNames.LENGTH, Component.translatable("screen.mcu.jarvis_find"), () -> {
		});
		filter.setResponder(text -> screen.arrange());
	}

	@Override
	Component title() {
		return Component.translatable("screen.mcu.jarvis_devices", screen.view().devices().size());
	}

	/** The block of that kind has a name in every language. */
	static MutableComponent kind(DeviceKind kind) {
		Block block = switch (kind) {
			case RELAY -> StarkBlocks.JARVIS_RELAY;
			case SENSOR -> StarkBlocks.JARVIS_SENSOR;
			case SPEAKER -> StarkBlocks.JARVIS_SPEAKER;
			case STATION -> StarkBlocks.STATION;
			case PLATFORM -> StarkBlocks.PLATFORM;
			case RING -> StarkBlocks.RING;
			case POD_STATION -> StarkBlocks.POD_STATION;
			case LINE -> StarkBlocks.LINE;
			case WORKSHOP -> StarkBlocks.WORKSHOP;
			case SERVER -> StarkBlocks.JARVIS_SERVER;
		};
		return Component.translatable(block.getDescriptionId());
	}

	private static Component label(Device device) {
		return device.name().isEmpty() ? kind(device.kind()).withStyle(ChatFormatting.ITALIC) : Component.literal(device.name());
	}

	// ------------------------------------------------------------------------------------------------ what there is

	private boolean hasFilter() {
		return DeviceRows.hasFilter(screen.view().devices().size());
	}

	private void lay() {
		String looked = hasFilter() ? filter.getValue() : "";
		rows = DeviceRows.lay(DeviceRows.order(screen.view().devices(), entry -> DeviceRows.matches(looked, label(entry.device()).getString())), open, screen.manages());
		pane.content(DeviceRows.height(rows) + (screen.view().left() > 0 ? NOTE : 0));
	}

	@Override
	void told(View now) {
		Set<BlockPos> there = new HashSet<>();
		for (Entry entry : now.devices()) {
			BlockPos pos = entry.device().pos();
			there.add(pos);
			parts.computeIfAbsent(pos, key -> new Parts(entry)).told(entry, now.answer().isPresent());
		}
		// The one that is open may only have gone for a moment: what is written there waits for it.
		parts.keySet().removeIf(pos -> !there.contains(pos) && !pos.equals(open));
		Row before = open == null ? null : DeviceRows.at(rows, open);
		lay();
		Row after = open == null ? null : DeviceRows.at(rows, open);
		if (before != null && after != null) pane.follow(after.y() - before.y());
	}

	private void press(BlockPos pos) {
		Row before = DeviceRows.at(rows, pos);
		if (before == null || DeviceRows.parts(before.entry(), screen.manages()).isEmpty()) return;
		if (open != null && parts.get(open) instanceof Parts other) other.fold();
		open = pos.equals(open) ? null : pos;
		if (open != null) parts.get(open).unfold();
		lay();
		Row after = DeviceRows.at(rows, pos);
		pane.follow(after.y() - before.y());
		pane.reveal(after.y(), after.height());
		screen.arrange();
	}

	@Override
	void arrange() {
		int top = hasFilter() ? FILTER : 0;
		pane.place(x, y + top, WIDTH, HEIGHT - top);
		lay();
		if (hasFilter()) {
			filter.place(x, y);
			screen.take(filter);
		}
		for (Row row : rows) {
			Parts one = parts.get(row.pos());
			one.line.active = !DeviceRows.parts(row.entry(), screen.manages()).isEmpty();
			one.line.setMessage(row.entry().device().label());
			screen.take(one.line);
			if (DeviceRows.hasSwitch(row.entry())) {
				one.toggle.setMessage(Component.translatable("screen.mcu.jarvis_switch", row.entry().device().label()));
				screen.take(one.toggle);
			}
			boolean any = row.entry().departures().map(Departures.Chosen::any).orElse(false);
			one.leaves.forEach(key -> key.active = any);
			one.returns.forEach(key -> key.active = any);
			for (Part part : row.parts()) for (AbstractWidget widget : widgets(one, part)) screen.take(widget);
		}
		place();
	}

	private static List<AbstractWidget> widgets(Parts one, Part part) {
		return switch (part) {
			case NAME -> List.of(one.name.field, one.pencil, one.name.instead);
			case MODE -> List.copyOf(one.modes);
			case PULSE -> List.of(one.shorter, one.longer);
			case LEVEL -> List.of(one.bar);
			case LEAVES -> List.copyOf(one.leaves);
			case RETURNS -> List.copyOf(one.returns);
			case MEASURES -> List.of();
		};
	}

	/** Where the list has slid to. */
	private void place() {
		int in = pane.x() + IN, fields = in + FIELDS;
		for (Row row : rows) {
			Parts one = parts.get(row.pos());
			int at = pane.screen(row.y());
			boolean relay = DeviceRows.hasSwitch(row.entry());
			one.line.setWidth(relay ? ROW - SWITCH - 6 : ROW);
			one.line.place(pane.x(), at);
			one.toggle.place(pane.x() + ROW - SWITCH - 4, at + 4);
			for (Part part : row.parts()) {
				int from = pane.screen(row.y(part));
				switch (part) {
					case NAME -> {
						one.name.place(in, from + 1);
						one.pencil.place(in + UNDER - Field.TALL, from + 1);
					}
					case MODE -> {
						for (int i = 0; i < one.modes.size(); i++) one.modes.get(i).place(fields + i * (one.modes.get(i).getWidth() + 4), from + 1);
					}
					case PULSE -> {
						one.shorter.place(fields, from + 1);
						one.longer.place(fields + 76, from + 1);
					}
					case LEVEL -> one.bar.place(fields, from + 3);
					case LEAVES, RETURNS -> {
						List<Key> both = part == Part.LEAVES ? one.leaves : one.returns;
						both.getFirst().place(in + ROUTINES, from + 1);
						both.getLast().place(in + UNDER - both.getLast().getWidth(), from + 1);
					}
					case MEASURES -> {
					}
				}
			}
		}
	}

	@Override
	void tick() {
		parts.values().forEach(Parts::tick);
	}

	@Override
	void leave() {
		parts.values().forEach(Parts::settle);
	}

	@Override
	void wheel(double mouseX, double mouseY, double down) {
		pane.by(down);
	}

	@Override
	void focused(GuiEventListener widget) {
		if (widget == filter || !(widget instanceof AbstractWidget one)) return;
		for (Row row : rows) {
			if (parts.get(row.pos()).line == widget) pane.reveal(row.y(), row.height());
			else if (parts.get(row.pos()).toggle == widget) pane.reveal(row.y(), DeviceRows.ROW);
			else for (Part part : row.parts()) if (widgets(parts.get(row.pos()), part).contains(one)) pane.reveal(row.y(part) - 2, DeviceRows.height(part, row.entry()) + 2);
		}
	}

	// ------------------------------------------------------------------------------------------------ what is seen

	@Override
	void draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		if (hasFilter()) filter.extractRenderState(g, mouseX, mouseY, delta);
		if (rows.isEmpty()) {
			BlockPos older = screen.view().older().orElse(null);
			Component why = older != null ? Component.translatable("message.mcu.jarvis_server.second", older.getX(), older.getY(), older.getZ())
					: Component.translatable(screen.view().devices().isEmpty() ? "screen.mcu.jarvis_no_device" : "screen.mcu.jarvis_none_of_that_name");
			Sheet.paragraph(g, font, why, pane.x() + 4, pane.y() + 6, WIDTH - 8, 40, Sheet.SOFT);
			return;
		}
		open(g, pane);
		place();
		for (Row row : DeviceRows.seen(rows, pane.at(), pane.height())) row(g, row, mouseX, mouseY, delta);
		if (screen.view().left() > 0) line(g, Component.translatable("screen.mcu.jarvis_left_out", screen.view().left(), JarvisRules.DEVICES), pane.x() + 4, pane.screen(DeviceRows.height(rows)) + 4, ROW - 8, Sheet.SOFT, mouseX, mouseY);
		close(g, pane);
	}

	/** What a device says, in few words. @param dot 0 for none */
	private record Value(Component text, int color, int dot) {
	}

	private Value value(Entry entry) {
		Device device = entry.device();
		if (DeviceRows.hasSwitch(entry)) return new Value(Component.empty(), Sheet.SOFT, 0);
		if (!device.here() || device.kind() == DeviceKind.RELAY) return quiet("screen.mcu.jarvis_away");
		if (!device.kind().isRead()) return screen.view().state().works() ? new Value(Component.translatable("screen.mcu.jarvis_listens"), Sheet.INK, 0) : quiet("screen.mcu.jarvis_no_current");
		return switch (entry.reading().state()) {
			case OFF -> quiet("screen.mcu.jarvis_no_current");
			case NOTHING -> quiet("screen.mcu.jarvis_nothing");
			case UNKNOWN -> quiet("screen.mcu.jarvis_unreadable");
			case KNOWN -> DeviceRows.isTrouble(entry) ? new Value(Told.row(entry.reading()), JarvisServerScreen.AMBER, JarvisServerScreen.AMBER) : new Value(Told.row(entry.reading()), Sheet.INK, GREEN);
		};
	}

	private static Value quiet(String key) {
		return new Value(Component.translatable(key), Sheet.SOFT, 0);
	}

	private void row(GuiGraphicsExtractor g, Row row, int mouseX, int mouseY, float delta) {
		Parts one = parts.get(row.pos());
		Device device = row.entry().device();
		int left = pane.x(), at = pane.screen(row.y()), text = at + 6;
		one.line.extractRenderState(g, mouseX, mouseY, delta);
		if (!row.parts().isEmpty()) g.fill(left, at, left + ROW, at + row.height() - 1, Sheet.WELL);
		if (one.line.active && one.line.isLit()) g.fill(left, at, left + ROW, at + DeviceRows.ROW - 1, Sheet.HOVER);
		g.fill(left, at + row.height() - 1, left + ROW, at + row.height(), Sheet.FAINT);
		Pictogram.of(device.kind()).draw(g, left + 4, at + 4, 12, 12, DeviceRows.isTrouble(row.entry()) ? JarvisServerScreen.AMBER : device.here() ? Sheet.INK : Sheet.SOFT);

		boolean relay = DeviceRows.hasSwitch(row.entry());
		Value value = value(row.entry());
		int room = ROW - IN - 4 - (relay ? SWITCH + 6 : 0) - (value.dot != 0 ? 10 : 0);
		Component name = label(device);
		String whole = name.getString(), says = Told.plain(value.text);
		int wide = font.width(value.text);
		int[] share = wide == 0 ? new int[] {room, 0} : DeviceRows.share(room - 8, font.width(name), wide);
		String shown = DeviceRows.cut(whole, share[0], part -> font.width(Component.literal(part).withStyle(name.getStyle())));
		g.text(font, Component.literal(shown).withStyle(name.getStyle()), left + IN, text, device.name().isEmpty() || !device.here() ? Sheet.SOFT : Sheet.WHITE, false);
		boolean told = wide <= share[1];
		Component said = told ? value.text : Component.literal(DeviceRows.cut(says, share[1], font::width));
		int right = left + ROW - 4;
		if (value.dot != 0) {
			g.fill(right - 5, at + 7, right, at + 12, value.dot);
			right -= 10;
		}
		g.text(font, said, right - font.width(said), text, value.color, false);
		if (relay) one.toggle.extractRenderState(g, mouseX, mouseY, delta);

		if (pane.contains(mouseX, mouseY) && mouseY >= at && mouseY < at + DeviceRows.ROW && mouseX < left + ROW) {
			List<Component> tip = new ArrayList<>();
			if (device.name().isEmpty() || !shown.equals(whole)) tip.add(device.label());
			if (!told) tip.add(value.text);
			if (!tip.isEmpty()) tip(g, tip, mouseX, mouseY);
		}
		for (Part part : row.parts()) under(g, row, one, part, mouseX, mouseY, delta);
	}

	private void under(GuiGraphicsExtractor g, Row row, Parts one, Part part, int mouseX, int mouseY, float delta) {
		int in = pane.x() + IN, at = pane.screen(row.y(part));
		switch (part) {
			case NAME -> {
				one.name.draw(g, screen.assistant(), mouseX, mouseY, delta);
				one.pencil.extractRenderState(g, mouseX, mouseY, delta);
			}
			case MODE -> {
				line(g, Component.translatable("screen.mcu.jarvis_mode"), in, at + 5, FIELDS - 4, Sheet.SOFT, mouseX, mouseY);
				for (Key mode : one.modes) {
					mode.color = one.modes.indexOf(mode) == one.signal().mode().ordinal() ? screen.accent() : 0;
					mode.extractRenderState(g, mouseX, mouseY, delta);
				}
			}
			case PULSE -> {
				line(g, Component.translatable("screen.mcu.jarvis_length"), in, at + 5, FIELDS - 4, Sheet.SOFT, mouseX, mouseY);
				one.shorter.extractRenderState(g, mouseX, mouseY, delta);
				one.longer.extractRenderState(g, mouseX, mouseY, delta);
				Component length = Component.translatable("screen.mcu.jarvis_seconds", DeviceRows.seconds(one.length.shown(one.signal().length()), ModLanguage.french() ? ',' : '.'));
				g.text(font, length, in + FIELDS + 48 - font.width(length) / 2, at + 5, Sheet.INK, false);
			}
			case LEVEL -> {
				line(g, Component.translatable("screen.mcu.jarvis_level"), in, at + 5, FIELDS - 4, Sheet.SOFT, mouseX, mouseY);
				one.bar.color = screen.accent();
				one.bar.extractRenderState(g, mouseX, mouseY, delta);
			}
			case LEAVES, RETURNS -> {
				boolean leaves = part == Part.LEAVES;
				line(g, Component.translatable(leaves ? "screen.mcu.jarvis_leaves" : "screen.mcu.jarvis_returns"), in, at + 5, ROUTINES - 4, Sheet.SOFT, mouseX, mouseY);
				for (Key key : leaves ? one.leaves : one.returns) key.extractRenderState(g, mouseX, mouseY, delta);
				String chosen = row.entry().departures().map(all -> leaves ? all.leaves() : all.returns()).orElse("");
				Component routine = chosen.isEmpty() ? Component.translatable("screen.mcu.jarvis_none") : Component.literal(chosen);
				int from = in + ROUTINES + 24, room = UNDER - ROUTINES - 48;
				line(g, routine, from + Math.max(0, room - font.width(routine)) / 2, at + 5, room, chosen.isEmpty() ? Sheet.SOFT : Sheet.INK, mouseX, mouseY);
			}
			case MEASURES -> {
				int down = at + 2;
				for (Measure measure : row.entry().reading().measures()) {
					line(g, Told.words(measure), in, down, UNDER, Sheet.INK, mouseX, mouseY);
					down += DeviceRows.MEASURE;
				}
			}
		}
	}
}
