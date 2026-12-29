package com.mcumod.client.assistant;

import com.mcumod.client.assistant.voice.OsVoice;
import com.mcumod.client.assistant.voice.OsVoice.Gender;
import java.util.Locale;

/** Who can be in the helmet. What they say is written for each of them ({@code AssistantTexts}); this is how they sound. */
public enum Assistant {

	JARVIS("Jarvis", 0xFF6FC3DF, new OsVoice.Style(-4, -2, Gender.MALE, 0)),
	FRIDAY("Friday", 0xFFE4A15A, new OsVoice.Style(2, 10, Gender.FEMALE, 0)),
	EDITH("Edith", 0xFFD6604D, new OsVoice.Style(-8, -4, Gender.FEMALE, 1)),
	KAREN("Karen", 0xFFC9A3D9, new OsVoice.Style(7, 2, Gender.FEMALE, 1));

	/** Unless the player calls them something else. */
	public final String title;
	public final int color;
	public final OsVoice.Style style;

	Assistant(String title, int color, OsVoice.Style style) {
		this.title = title;
		this.color = color;
		this.style = style;
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** The first of them for an id that is none. */
	public static Assistant byId(String id) {
		for (Assistant one : values()) if (one.id().equals(id)) return one;
		return JARVIS;
	}
}
