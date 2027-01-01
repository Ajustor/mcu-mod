package com.mcumod.assistant;

import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/** Everything an assistant may have to say. Each of them has its own words for it: {@code assistant.mcu.<who>.<line>}. */
public enum Line {

	// Said by the player's own game.
	HELLO, UNKNOWN, WHO, WHO_WHICH, HELP, SILENT, LOW_ENERGY, LOW_ARMOR, LOW_OXYGEN, NOT_AIRTIGHT,
	// Of the pilot, and of the language model.
	PILOT_GO, PILOT_THERE, PILOT_NEAR, PILOT_OFF, PILOT_NONE, PILOT_UNKNOWN, PILOT_ELSEWHERE, PILOT_STUCK, PILOT_LOW, PILOT_LOST, PILOT_PLACES, PILOT_NO_PLACES, MIND_BUSY, MIND_AWAY, MIND_ASK, MIND_LEFT, MIND_LATE,
	// Answers of the server.
	ALREADY, CANNOT, REFUSED, LOCKED, NO_ENERGY, OVERHEATED, COOLING,
	SUIT_COMING, SUIT_LEAVING, SUIT_NONE, SUIT_STATION, SUIT_BY_HAND, SUIT_UNKNOWN, SUIT_FIRST, SUIT_CHARGE, SUIT_PARTIAL, SUIT_LACKS, SUIT_STAND, SUIT_READY, SUIT_READY_RING, SUIT_CLOSES,
	SUIT_NO_MACHINE, SUIT_NOT_THERE, SUIT_NOWHERE, SUIT_NO_PLACE, SUIT_KEPT,
	FLYING, LANDING, ENERGY, ARMOR, ARMOR_NONE, OXYGEN, OXYGEN_NONE, HEALTH, POSITION,
	TARGET, DANGER, TARGET_BLOCK, TARGET_NONE, REMOTE_OUT, REMOTE_ORDER, HELMET_OPEN, HELMET_CLOSED,
	// What a suit does on its own, or why it does not.
	ORDER_ATTACK, ORDER_PROTECT, ORDER_WEAR, ORDER_DRONE, ORDER_HOME, ORDER_BEFORE, ORDER_NOBODY, ORDER_ABSENT, ORDER_NOT_THEM, ORDER_NO_SUIT, ORDER_ALONE, ORDER_WORN, ORDER_BUSY, ORDER_NO_STATION, ORDER_WEAK, ORDER_PARTIAL,
	// A suit that is repaired in its station, or why it is not.
	REPAIR_ON, REPAIR_HOME, REPAIR_WHOLE, REPAIR_NOTHING, REPAIR_METAL, REPAIR_CURRENT, REPAIR_CHARGES, REPAIR_FAR,
	// What a base answers, by one of its speakers. The one with a name is only said to whoever named it.
	BASE_DONE, BASE_FAILED, BASE_WHICH, BASE_HOW_MUCH, BASE_NOWHERE, BASE_NOWHERE_NAMED, BASE_NOT_RELAY, BASE_TELLS, BASE_MORE, BASE_UNSEEN,
	BASE_FINE, BASE_RESERVE, BASE_COUNT, BASE_NO_SENSOR, BASE_NO_SUIT, BASE_SUITS_AWAY, BASE_GUEST, ROUTINE_DONE, ROUTINE_PARTLY, ROUTINE_EMPTY,
	// Of its production line.
	LINE_NONE, LINE_WHICH, LINE_STARTS, LINE_GOES, LINE_HELD, LINE_LACKS, LINE_DONE, LINE_IDLE, LINE_STOPPED,
	// Of its workshop, and of what is in its chests.
	CRAFT_NONE, CRAFT_NO_CHEST, CRAFT_UNKNOWN, CRAFT_BUSY, CRAFT_LACKS, CRAFT_SOME, CRAFT_CONFIRM, CRAFT_LEFT, CRAFT_STARTS, CRAFT_GOES, CRAFT_HELD, CRAFT_FULL, CRAFT_COLD, CRAFT_IDLE, CRAFT_STOPPED, CRAFT_DONE, CRAFT_SHORT, CRAFT_STUCK,
	STOCK_NONE, STOCK_HAS, STOCK_NOTHING,
	// What it says by itself.
	ALERT_PALLADIUM, ALERT_OVERSTRESSED, ALERT_SUIT, ALERT_RESERVE;

	/** A line and what goes in it. */
	public record Said(Line line, List<Component> values) {
		public Said {
			values = List.copyOf(values);
		}
	}

	public Said with(Object... values) {
		return new Said(this, java.util.Arrays.stream(values).map(v -> v instanceof Component c ? c : Component.literal(String.valueOf(v))).toList());
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}
}
