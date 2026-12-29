package com.mcumod.client.input;

/** The name of a key where there is hardly any room for it. */
public final class ShortKey {

	private static final int MOST = 5;

	private ShortKey() {
	}

	/** What tells it from its neighbours stays: "Keypad 1" is "Key 1", not "Keypa" as "Keypad 2" would be. */
	public static String of(String name) {
		if (name.length() <= MOST) return name;
		int cut = name.lastIndexOf(' ');
		String end = name.substring(cut + 1);
		if (cut < 0 || end.length() > 2) return name.substring(0, MOST).strip();
		return name.substring(0, Math.min(cut, MOST - 1 - end.length())).strip() + " " + end;
	}
}
