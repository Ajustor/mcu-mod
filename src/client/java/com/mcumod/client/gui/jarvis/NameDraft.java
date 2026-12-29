package com.mcumod.client.gui.jarvis;

import com.mcumod.phases.stark.jarvis.DeviceNames;

/** What is being typed over a name, while the server goes on telling the one it has. No game here, unit-tested. */
final class NameDraft {

	private String known, sent;

	NameDraft(String known) {
		this.known = known;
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
