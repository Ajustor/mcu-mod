package com.mcumod.client.assistant.voice;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What is written, ready to be read aloud. No Minecraft here. */
final class SpeechText {

	private static final Pattern MARK = Pattern.compile("\\bMark ([IVX]{1,5})\\b");
	private static final List<String> ROMAN = List.of("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X");

	private SpeechText() {
	}

	/** "Mark VII" is not read letter by letter. */
	static String clean(String text) {
		String plain = text.replaceAll("§.", "").replaceAll("[\\p{Cntrl}\\s]+", " ").strip();
		return MARK.matcher(plain).replaceAll(m -> ROMAN.contains(m.group(1)) ? "Mark " + (ROMAN.indexOf(m.group(1)) + 1) : Matcher.quoteReplacement(m.group()));
	}

	/** Names of creatures come from players: nothing in them may become a tag. */
	private static String escape(String text) {
		StringBuilder out = new StringBuilder(text.length() + 16);
		text.codePoints().forEach(c -> {
			switch (c) {
				case '&' -> out.append("&amp;");
				case '<' -> out.append("&lt;");
				case '>' -> out.append("&gt;");
				case '"' -> out.append("&quot;");
				case '\'' -> out.append("&apos;");
				default -> {
					if (c >= 0x20) out.appendCodePoint(c);
				}
			}
		});
		return out.toString();
	}

	private static String percent(int value) {
		return (value < 0 ? "-" : "+") + Math.abs(value) + "%";
	}

	static String ssml(String text, OsVoice voice, OsVoice.Style style) {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?><speak version=\"1.0\" xmlns=\"http://www.w3.org/2001/10/synthesis\" xml:lang=\"" + escape(voice.locale()) + "\"><voice name=\""
				+ escape(voice.name()) + "\"><prosody pitch=\"" + percent(style.pitch()) + "\" rate=\"" + percent(style.rate()) + "\">" + escape(text) + "</prosody></voice></speak>";
	}
}
