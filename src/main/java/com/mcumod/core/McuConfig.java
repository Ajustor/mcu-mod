package com.mcumod.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mcumod.McuMod;
import com.mcumod.core.progression.HeroPath;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;

/** {@code config/mcu.json}, read once at startup, written if missing. The server's one counts; alone, one's own. */
public final class McuConfig {

	/** Everyone picks their power, or none, when they first join. */
	public static final String CHOICE = "choice";
	/** Everyone starts as an ordinary human. */
	public static final String NONE = "none";
	public static final String RANDOM = "random";

	private static final String STARTING_POWER = "starting_power";
	/** Whether one may begin with any power, also those that are to be found in the world. */
	public static final String ALL_STARTING_POWERS = "all_starting_powers";
	/** Whether the rivals of the heroes come for them. */
	private static final String RIVALS = "rivals";
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("mcu.json");

	private static String startingPower = CHOICE;
	private static boolean allStartingPowers;
	private static boolean rivals = true;

	private McuConfig() {
	}

	/** Once every hero path is registered: their names are values too. */
	public static void load() {
		if (!Files.exists(FILE)) {
			save();
			return;
		}
		try {
			JsonObject json = GSON.fromJson(Files.readString(FILE), JsonObject.class);
			String asked = json != null && json.has(STARTING_POWER) ? json.get(STARTING_POWER).getAsString() : CHOICE;
			allStartingPowers = json != null && json.has(ALL_STARTING_POWERS) && json.get(ALL_STARTING_POWERS).getAsBoolean();
			rivals = json == null || !json.has(RIVALS) || json.get(RIVALS).getAsBoolean();
			if (!setStartingPower(asked)) McuMod.LOGGER.warn("{}: unknown {} \"{}\", one of {} expected", FILE, STARTING_POWER, asked, startingPowers());
		} catch (IOException | JsonParseException | IllegalStateException | UnsupportedOperationException e) {
			// Left as it is: a slip of the pen must not cost its author the whole file.
			McuMod.LOGGER.warn("{} cannot be read, default settings used: {}", FILE, e.toString());
		}
	}

	public static void save() {
		JsonObject json = new JsonObject();
		json.addProperty("_" + STARTING_POWER, String.join(", ", startingPowers()));
		json.addProperty(STARTING_POWER, startingPower);
		json.addProperty(ALL_STARTING_POWERS, allStartingPowers);
		json.addProperty(RIVALS, rivals);
		try {
			Files.createDirectories(FILE.getParent());
			Files.writeString(FILE, GSON.toJson(json) + "\n");
		} catch (IOException e) {
			McuMod.LOGGER.warn("{} cannot be written: {}", FILE, e.toString());
		}
	}

	/** {@link #CHOICE}, {@link #NONE}, {@link #RANDOM}, or the hero path given to everyone. */
	public static String startingPower() {
		return startingPower;
	}

	/** False, and nothing changes, if there is no such value. */
	public static boolean setStartingPower(String value) {
		if (!startingPowers().contains(value)) return false;
		startingPower = value;
		return true;
	}

	/** False: Thor, Loki and the others that the world holds cannot be chosen nor drawn at random. A power named by {@link #startingPower} is given all the same. */
	public static boolean allStartingPowers() {
		return allStartingPowers;
	}

	public static void setAllStartingPowers(boolean all) {
		allStartingPowers = all;
	}

	public static boolean rivals() {
		return rivals;
	}

	public static void setRivals(boolean come) {
		rivals = come;
	}

	public static List<String> startingPowers() {
		List<String> all = new ArrayList<>(List.of(CHOICE, NONE, RANDOM));
		HeroPath.all().forEach(path -> all.add(path.id()));
		return all;
	}
}
