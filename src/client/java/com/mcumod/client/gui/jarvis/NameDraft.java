package com.mcumod.client.gui.jarvis;

import com.mcumod.phases.stark.jarvis.DeviceNames;
import java.util.Arrays;

/** What is being typed over a name, while the server goes on telling the one it has. No game here, unit-tested. */
final class NameDraft {

	private String known, sent;

	NameDraft(String known) {
		this.known = known;
	}

	/** What is new in a name that is offered instead of another: "gymnase" for "Portail du gymkhana". All of it if there is no telling. */
	static String changed(String name, String instead) {
		String[] was = name.split(" "), now = instead.split(" ");
		int from = 0, to = 0;
		while (from < Math.min(was.length, now.length) && same(was[from], now[from])) from++;
		while (to < Math.min(was.length, now.length) - from && same(was[was.length - 1 - to], now[now.length - 1 - to])) to++;
		String changed = String.join(" ", Arrays.copyOfRange(now, from, now.length - to));
		return changed.isEmpty() ? instead : changed;
	}

	private static boolean same(String one, String other) {
		return DeviceNames.key(one).equals(DeviceNames.key(other));
	}

	void sent(String typed) {
		sent = typed;
	}

	/** What the field has to say from now on: what was typed, unless nobody has changed it or the server has taken it. @param now the name it has */
	String told(String typed, String now) {
		boolean taken = typed.equals(sent) && now.equals(DeviceNames.clean(sent));
		String kept = typed.equals(known) || taken ? now : typed;
		if (taken) sent = null;
		known = now;
		return kept;
	}
}
