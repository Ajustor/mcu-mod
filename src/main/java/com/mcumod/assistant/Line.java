package com.mcumod.assistant;

import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/** Everything an assistant may have to say. Each of them has its own words for it: {@code assistant.mcu.<who>.<line>}. */
public enum Line {

	// Said by the player's own game.
	HELLO, UNKNOWN, HELP, SILENT, LOW_ENERGY, LOW_ARMOR, LOW_OXYGEN,
	// Answers of the server.
	ALREADY, CANNOT, REFUSED, LOCKED, NO_ENERGY, OVERHEATED, COOLING,
	SUIT_COMING, SUIT_LEAVING, SUIT_NONE, SUIT_STATION, SUIT_UNKNOWN, SUIT_FIRST, SUIT_CHARGE, SUIT_PARTIAL, SUIT_STAND,
	FLYING, LANDING, ENERGY, ARMOR, ARMOR_NONE, OXYGEN, OXYGEN_NONE, HEALTH, POSITION,
	TARGET, DANGER, TARGET_BLOCK, TARGET_NONE, REMOTE_OUT, REMOTE_ORDER, HELMET_OPEN, HELMET_CLOSED,
	// What a suit does on its own, or why it does not.
	ORDER_ATTACK, ORDER_PROTECT, ORDER_WEAR, ORDER_DRONE, ORDER_HOME, ORDER_BEFORE, ORDER_NOBODY, ORDER_ABSENT, ORDER_NOT_THEM, ORDER_NO_SUIT, ORDER_ALONE, ORDER_WORN, ORDER_BUSY, ORDER_NO_STATION, ORDER_WEAK, ORDER_PARTIAL,
	// A suit that is repaired in its station, or why it is not.
	REPAIR_ON, REPAIR_HOME, REPAIR_WHOLE, REPAIR_NOTHING, REPAIR_METAL, REPAIR_CURRENT, REPAIR_CHARGES, REPAIR_FAR;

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
