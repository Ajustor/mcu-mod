package com.mcumod.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.mcumod.McuMod;
import com.mcumod.client.assistant.Assistant;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

/** {@code config/mcu-client.json}: what each player sets for themselves, from the settings screen. */
public final class ClientSettings {

	/** The name of a voice that is none. */
	public static final String NO_VOICE = "-";
	public static final int MAX_NAME = 24;

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static ClientSettings current;

	/** One of ours ({@code fr_fr}), or empty for that of the game. */
	public String language = "";
	public Assistant assistant = Assistant.JARVIS;
	/** In percent of the volume of the game. */
	public int volume = 80;
	/** How much a closed helmet changes the voices of others, with Simple Voice Chat. In percent, 0 for not at all. */
	public int suitVoices = 100;
	/** Off until the player says otherwise. */
	public boolean listening;
	/** Empty for that of the system. */
	public String microphone = "";
	private Mind mind = new Mind();
	private Map<Assistant, Own> assistants = new EnumMap<>(Assistant.class);
	private Map<String, Nicknames.Entry> nicknames = new LinkedHashMap<>();

	/** The language model that answers what is no order. Its key is kept elsewhere: see {@code MindKey}. */
	public static final class Mind {
		/** Off until the player says otherwise. */
		public boolean on;
		public String address = "", model = "";
	}

	public Mind mind() {
		return mind;
	}

	/** What is set for each assistant apart. */
	public static final class Own {
		/** Empty for its real one. */
		public String name = "";
		/** Listened for instead of the name, when the dictionary does not have it. */
		public String heardAs = "";
		/** Empty: the one that suits it best. */
		public String voice = "";
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("mcu-client.json");
	}

	public static synchronized ClientSettings get() {
		if (current == null) current = load();
		return current;
	}

	public Own own() {
		return own(assistant);
	}

	/** Also of one that is not in their own equipment: a base has its own. */
	public Own own(Assistant who) {
		return assistants.computeIfAbsent(who, a -> new Own());
	}

	/** What the assistant is called. */
	public String name() {
		return name(assistant);
	}

	public String name(Assistant who) {
		return own(who).name.isBlank() ? who.title : own(who).name;
	}

	/** What other players are called here. What is done to them is only written by {@link #save}. */
	public Nicknames nicknames() {
		return new Nicknames(nicknames);
	}

	public void save() {
		Path file = file();
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, written());
		} catch (IOException e) {
			McuMod.LOGGER.warn("{} cannot be written: {}", file, e.toString());
		}
	}

	/** What the file holds. */
	String written() {
		return GSON.toJson(this) + "\n";
	}

	/** Null for nothing. */
	static ClientSettings read(String written) throws JsonParseException {
		ClientSettings read = GSON.fromJson(written, ClientSettings.class);
		return read == null ? null : read.mended();
	}

	private static ClientSettings load() {
		Path file = file();
		if (Files.exists(file)) {
			try {
				ClientSettings read = read(Files.readString(file));
				if (read != null) return read;
			} catch (IOException | JsonParseException e) {
				McuMod.LOGGER.warn("{} cannot be read, default settings used: {}", file, e.toString());
			}
		}
		return new ClientSettings();
	}

	/** A file written by hand may lack anything. */
	private ClientSettings mended() {
		if (language == null) language = "";
		if (assistant == null) assistant = Assistant.JARVIS;
		if (microphone == null) microphone = "";
		if (mind == null) mind = new Mind();
		if (mind.address == null) mind.address = "";
		if (mind.model == null) mind.model = "";
		volume = Math.clamp(volume, 0, 100);
		suitVoices = Math.clamp(suitVoices, 0, 100);
		Map<Assistant, Own> kept = new EnumMap<>(Assistant.class);
		if (assistants != null) assistants.forEach((who, own) -> {
			if (who == null || own == null) return;
			if (own.name == null) own.name = "";
			if (own.heardAs == null) own.heardAs = "";
			if (own.voice == null) own.voice = "";
			kept.put(who, own);
		});
		assistants = kept;
		nicknames = Nicknames.mended(nicknames);
		return this;
	}
}
