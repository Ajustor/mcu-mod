package com.mcumod.client.assistant.voice;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** macOS and Linux: one command for each sentence. */
final class CommandSpeech implements SpeechEngine {

	/** "Thomas              fr_FR    # Bonjour", "Eddy (French (France)) fr_FR    # Bonjour". */
	private static final Pattern MAC_VOICE = Pattern.compile("^(.+?)\\s+([a-z]{2,3}[_-][A-Za-z0-9_-]+)\\s+#.*$");
	private static final int MAC_WORDS = 180, LINUX_WORDS = 165;

	private final String command;
	private final List<OsVoice> voices;

	private CommandSpeech(String command, List<OsVoice> voices) {
		this.command = command;
		this.voices = voices;
	}

	static CommandSpeech mac() throws IOException {
		return new CommandSpeech("say", macVoices(SpeechEngine.run(List.of("say", "-v", "?"), 15)));
	}

	static CommandSpeech linux() {
		for (String command : List.of("espeak-ng", "espeak")) {
			try {
				return new CommandSpeech(command, linuxVoices(SpeechEngine.run(List.of(command, "--voices"), 10)));
			} catch (IOException e) {
				// Not that one.
			}
		}
		return null;
	}

	static List<OsVoice> macVoices(String listing) {
		List<OsVoice> out = new ArrayList<>();
		for (String line : listing.split("\\R")) {
			Matcher m = MAC_VOICE.matcher(line.strip());
			if (m.matches()) out.add(new OsVoice(m.group(1).strip(), m.group(2), OsVoice.Gender.ANY));
		}
		return out;
	}

	/** "Pty Language Age/Gender VoiceName File", then "5  fr-fr  --/M  French_(France)  roa/fr". */
	static List<OsVoice> linuxVoices(String listing) {
		List<OsVoice> out = new ArrayList<>();
		for (String line : listing.split("\\R")) {
			String[] cols = line.strip().split("\\s+");
			if (cols.length < 4 || !cols[0].matches("\\d+")) continue;
			out.add(new OsVoice(cols[1], cols[1], cols[2].endsWith("F") ? OsVoice.Gender.FEMALE : cols[2].endsWith("M") ? OsVoice.Gender.MALE : OsVoice.Gender.ANY));
		}
		return out;
	}

	@Override
	public List<OsVoice> voices() {
		return voices;
	}

	@Override
	public byte[] synthesize(String text, OsVoice voice, OsVoice.Style style) throws IOException {
		boolean mac = command.equals("say");
		String speed = Integer.toString((mac ? MAC_WORDS : LINUX_WORDS) * (100 + style.rate()) / 100);
		// "say" has commands of its own, in double brackets.
		return SpeechEngine.throughFiles(mac ? text.replace("[[", "(").replace("]]", ")") : text, (in, out) -> SpeechEngine.run(mac
				? List.of(command, "-v", voice.name(), "-r", speed, "--file-format=WAVE", "--data-format=LEI16@22050", "-o", out.toString(), "-f", in.toString())
				: List.of(command, "-b", "1", "-v", voice.name(), "-p", Integer.toString(Math.clamp(50 + style.pitch(), 0, 99)), "-s", speed, "-w", out.toString(), "-f", in.toString()), 20));
	}
}
