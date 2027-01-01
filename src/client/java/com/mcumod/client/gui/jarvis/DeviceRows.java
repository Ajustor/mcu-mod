package com.mcumod.client.gui.jarvis;

import com.mcumod.phases.stark.jarvis.DeviceNames;
import com.mcumod.phases.stark.jarvis.JarvisPayloads.Entry;
import com.mcumod.phases.stark.jarvis.RelayMode;
import com.mcumod.phases.stark.jarvis.RelaySignal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;

/** What the list of devices shows, in which order and how high. Nothing is drawn here, unit-tested. */
final class DeviceRows {

	/** Height of a row, and of what an open one has under it. */
	static final int ROW = 20, NAME = NameField.HEIGHT + 4, LINE = 20, MEASURE = 11;
	/** With more devices than that, they can be looked for by name. */
	static final int MANY = 8;
	/** Ticks a pulse may be given here. */
	private static final int[] LENGTHS = {2, 4, 10, 20, 40, 60, 100, 200, 300, 600, RelaySignal.LONGEST};

	/** What an open row has under it, from top to bottom. */
	enum Part {
		NAME, MODE, PULSE, LEVEL,
		/** What the pod of a station starts as it leaves, then as it is back. */
		LEAVES, RETURNS,
		MEASURES
	}

	/** @param y from the top of the list; parts: empty for a row that is not open */
	record Row(Entry entry, int y, int height, List<Part> parts) {

		BlockPos pos() {
			return entry.device().pos();
		}

		/** Of one of its parts, from the top of the list. */
		int y(Part part) {
			int at = y + ROW;
			for (Part one : parts) {
				if (one == part) break;
				at += DeviceRows.height(one, entry);
			}
			return at;
		}
	}

	private DeviceRows() {
	}

	// ------------------------------------------------------------------------------------------------ which, and in which order

	static boolean isTrouble(Entry entry) {
		return entry.reading().isKnown() && !entry.reading().troubles().isEmpty();
	}

	private static int kind(Entry entry) {
		return switch (entry.device().kind()) {
			case RELAY -> 1;
			case SENSOR -> 2;
			case STATION -> 3;
			case POD_STATION -> 4;
			case PLATFORM -> 5;
			case RING -> 6;
			case LINE, WORKSHOP -> 7;
			case SPEAKER -> 8;
			case SERVER -> 9;
		};
	}

	/** What is wrong first, then by kind; as the server has them within a group, so that nothing moves by itself. */
	static List<Entry> order(List<Entry> devices, Predicate<Entry> shown) {
		return devices.stream().filter(shown).sorted(Comparator.comparingInt((Entry entry) -> isTrouble(entry) ? 0 : 1).thenComparingInt(DeviceRows::kind)).toList();
	}

	static boolean hasFilter(int devices) {
		return devices > MANY;
	}

	/** However it is written. */
	static boolean matches(String filter, String label) {
		return DeviceNames.key(label).contains(DeviceNames.key(filter));
	}

	// ------------------------------------------------------------------------------------------------ how high

	/** What there is under a row for whoever may do that: with nothing, it does not open. */
	/** Whether it can be commanded from here: nothing can be asked of what is out of reach, whatever was last known of it. */
	static boolean hasSwitch(Entry entry) {
		return entry.device().here() && entry.relay().isPresent();
	}

	static List<Part> parts(Entry entry, boolean manage) {
		if (!entry.device().here()) return List.of();
		List<Part> parts = new ArrayList<>();
		if (manage && entry.device().kind().isNamed()) parts.add(Part.NAME);
		entry.relay().ifPresent(relay -> {
			if (manage) parts.add(Part.MODE);
			if (manage && relay.mode() == RelayMode.PULSE) parts.add(Part.PULSE);
			if (relay.mode() == RelayMode.LEVEL) parts.add(Part.LEVEL);
		});
		if (manage && entry.departures().isPresent()) parts.addAll(List.of(Part.LEAVES, Part.RETURNS));
		if (!entry.reading().measures().isEmpty()) parts.add(Part.MEASURES);
		return parts;
	}

	static int height(Part part, Entry entry) {
		return switch (part) {
			case NAME -> NAME;
			case MODE, PULSE, LEVEL, LEAVES, RETURNS -> LINE;
			case MEASURES -> entry.reading().measures().size() * MEASURE + 5;
		};
	}

	/** One under the other. @param open the one that is; null for none */
	static List<Row> lay(List<Entry> entries, BlockPos open, boolean manage) {
		List<Row> rows = new ArrayList<>();
		int y = 0;
		for (Entry entry : entries) {
			List<Part> parts = entry.device().pos().equals(open) ? parts(entry, manage) : List.of();
			int height = ROW;
			for (Part part : parts) height += height(part, entry);
			rows.add(new Row(entry, y, height, parts));
			y += height;
		}
		return rows;
	}

	static int height(List<Row> rows) {
		return rows.isEmpty() ? 0 : rows.getLast().y() + rows.getLast().height();
	}

	/** Null if it is not in the list. */
	static Row at(List<Row> rows, BlockPos pos) {
		for (Row row : rows) if (row.pos().equals(pos)) return row;
		return null;
	}

	/** Those of which something shows. */
	static List<Row> seen(List<Row> rows, int from, int height) {
		return rows.stream().filter(row -> row.y() < from + height && row.y() + row.height() > from).toList();
	}

	// ------------------------------------------------------------------------------------------------ what fits

	/** Width for the name, then for the value: all they need if there is room, and never less than half of it for either that needs it. */
	static int[] share(int room, int name, int value) {
		if (name + value <= room) return new int[] {room - value, value};
		int right = Math.min(value, Math.max(room / 2, room - name));
		return new int[] {room - right, right};
	}

	/** That text, or its beginning and an ellipsis. */
	static String cut(String text, int width, ToIntFunction<String> measure) {
		if (measure.applyAsInt(text) <= width) return text;
		int fits = 0, not = text.length();
		while (not - fits > 1) {
			int middle = (fits + not) / 2;
			if (measure.applyAsInt(text.substring(0, middle).stripTrailing() + "…") <= width) fits = middle;
			else not = middle;
		}
		if (fits > 0 && Character.isHighSurrogate(text.charAt(fits - 1))) fits--;
		return text.substring(0, fits).stripTrailing() + "…";
	}

	// ------------------------------------------------------------------------------------------------ how a relay is set

	/** The next length of a pulse, or the one before. */
	static int length(int ticks, boolean longer) {
		if (longer) {
			for (int length : LENGTHS) if (length > ticks) return length;
			return LENGTHS[LENGTHS.length - 1];
		}
		for (int i = LENGTHS.length - 1; i >= 0; i--) if (LENGTHS[i] < ticks) return LENGTHS[i];
		return LENGTHS[0];
	}

	/** 1, 0.5 or 1.85. */
	static String seconds(int ticks, char point) {
		int hundredths = ticks * 5, rest = hundredths % 100;
		return hundredths / 100 + (rest == 0 ? "" : point + (rest % 10 == 0 ? String.valueOf(rest / 10) : rest < 10 ? "0" + rest : String.valueOf(rest)));
	}

	/** Under the mouse, on a bar that goes from 0 to 15. */
	static int level(double x, int from, int width) {
		return Math.clamp(Math.round((x - from) * RelaySignal.FULL / width), 0, RelaySignal.FULL);
	}
}
