package com.mcumod.phases.stark.jarvis;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** How a relay takes what it is told. */
public enum RelayMode implements StringRepresentable {

	/** On or off, until it is told otherwise. */
	LEVER,
	/** On for so many ticks, then off by itself. */
	PULSE,
	/** Any strength from 0 to 15, until it is told otherwise. */
	LEVEL;

	public static final com.mojang.serialization.Codec<RelayMode> CODEC = StringRepresentable.fromEnum(RelayMode::values);
	private static final RelayMode[] ALL = values();

	/** The first for what is not one. */
	public static RelayMode of(int ordinal) {
		return ordinal < 0 || ordinal >= ALL.length ? LEVER : ALL[ordinal];
	}

	@Override
	public String getSerializedName() {
		return name().toLowerCase(Locale.ROOT);
	}
}
