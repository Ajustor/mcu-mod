package com.mcumod.client.gui.jarvis;

import com.mcumod.client.assistant.PlayerNames.Online;
import com.mcumod.client.config.Nicknames.Nicknamed;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Which players are in the list of names, in which order and how high. Nothing is drawn here, unit-tested. */
final class NameRows {

	static final int ROW = DeviceRows.ROW, OPEN = NameField.HEIGHT + 4;

	/** @param here they are playing; y: from the top of the list */
	record Row(UUID id, String name, boolean here, int y, int height) {
		boolean isOpen() {
			return height > ROW;
		}
	}

	private NameRows() {
	}

	/**
	 * Those who play, then those who were given a nickname and are away, each by name.
	 *
	 * @param open the one that is open, null for none: it stays even if they leave, or have no nickname any more
	 * @param top  what is above the first
	 */
	static List<Row> lay(List<Online> here, List<Nicknamed> known, Online open, int top) {
		Comparator<Online> byName = Comparator.comparing(Online::name, String.CASE_INSENSITIVE_ORDER).thenComparing(Online::name);
		List<Online> away = new ArrayList<>(known.stream().map(one -> new Online(one.id(), one.name())).toList());
		if (open != null && away.stream().noneMatch(one -> one.id().equals(open.id()))) away.add(open);
		away.removeIf(one -> here.stream().anyMatch(other -> other.id().equals(one.id())));
		List<Row> rows = new ArrayList<>();
		int y = top;
		for (boolean there : new boolean[] {true, false}) for (Online one : (there ? here : away).stream().sorted(byName).toList()) {
			int height = open != null && one.id().equals(open.id()) ? ROW + OPEN : ROW;
			rows.add(new Row(one.id(), one.name(), there, y, height));
			y += height;
		}
		return rows;
	}

	static int height(List<Row> rows, int top) {
		return rows.isEmpty() ? top : rows.getLast().y + rows.getLast().height;
	}

	/** Null if they are not in it. */
	static Row at(List<Row> rows, UUID id) {
		for (Row row : rows) if (row.id.equals(id)) return row;
		return null;
	}
}
