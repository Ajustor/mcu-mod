package com.mcumod.phases.stark.jarvis;

/**
 * What a relay is told, whatever its mode: {@link RelaySignal#after} says what comes of it.
 *
 * @param level only for {@link Kind#LEVEL}, 0 to 15
 */
public record RelayCommand(Kind kind, int level) {

	public enum Kind {
		ON, OFF, TOGGLE, LEVEL
	}

	public static final RelayCommand ON = new RelayCommand(Kind.ON, 0), OFF = new RelayCommand(Kind.OFF, 0), TOGGLE = new RelayCommand(Kind.TOGGLE, 0);

	public static RelayCommand level(int level) {
		return new RelayCommand(Kind.LEVEL, Math.clamp(level, 0, RelaySignal.FULL));
	}
}
