package com.mcumod.client.assistant.voice;

/**
 * A voice installed on the computer.
 *
 * @param name   as its engine wants it ("Microsoft Paul", "Thomas", "fr")
 * @param locale its language ("fr-FR", "en_US", "fr")
 */
public record OsVoice(String name, String locale, Gender gender) {

	public enum Gender {
		ANY, FEMALE, MALE
	}

	/**
	 * How an assistant uses a voice.
	 *
	 * @param pitch in percent, more or less than the voice alone
	 * @param rate  likewise
	 * @param gender preferred, when there is a choice
	 * @param pick  which one of those that would do
	 */
	public record Style(int pitch, int rate, Gender gender, int pick) {
	}

	/** "fr_FR", "fr-FR": "fr". */
	public String language() {
		return locale.replace('_', '-').split("-")[0].toLowerCase(java.util.Locale.ROOT);
	}

	/** The one of that language for that style, null if there is none: another language would read it with a thick accent. */
	public static OsVoice pick(java.util.List<OsVoice> voices, String language, Style style) {
		java.util.List<OsVoice> fit = voices.stream().filter(v -> v.language().equals(language)).sorted(java.util.Comparator.comparing(OsVoice::name)).toList();
		java.util.List<OsVoice> best = fit.stream().filter(v -> v.gender() == style.gender()).toList();
		if (!best.isEmpty()) fit = best;
		return fit.isEmpty() ? null : fit.get(Math.floorMod(style.pick(), fit.size()));
	}
}
