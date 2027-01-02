package com.mcumod.recipe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Every recipe the game will read: each electronic thing has its circuit, and all of it can be made starting with nothing. */
class RecipesTest {

	private static final Path GENERATED = Path.of("src/main/generated/data/mcu/recipe"), WRITTEN = Path.of("src/main/resources/data/mcu/recipe");
	private static final String SIMPLE = "mcu:circuit", ADVANCED = "mcu:advanced_circuit", STARK = "mcu:stark_circuit";
	private static final Set<String> CIRCUITS = Set.of(SIMPLE, ADVANCED, STARK);
	private static final List<String> SUIT = List.of("helmet", "chestplate", "leggings", "boots");

	/** Dug up, dropped, or given by the story: no recipe leads to them, and each is somewhere in the loot or among the rewards. */
	private static final Set<String> FOUND = Set.of("mcu:raw_palladium", "mcu:raw_titanium", "mcu:raw_vibranium", "mcu:raw_uru",
			"mcu:heart_shaped_herb", "mcu:chitauri_metal", "mcu:tesseract_cell", "mcu:ultron_core", "mcu:power_orb", "mcu:reality_stone", "mcu:parasite_core");
	/** An ore taken whole, with silk touch. */
	private static final Set<String> ORES = Set.of("mcu:palladium_ore", "mcu:deepslate_palladium_ore", "mcu:asteroid_palladium_ore",
			"mcu:titanium_ore", "mcu:deepslate_titanium_ore", "mcu:vibranium_ore", "mcu:uru_ore");
	/** Out of the Tesseract, and on Vormir: the code gives them, not a table. */
	private static final Set<String> WON = Set.of("mcu:ship_engine", "mcu:space_stone", "mcu:soul_stone");
	/** What a machine makes, out of what it takes and of itself. */
	private static final Map<String, Set<String>> MACHINES = Map.of(
			"mcu:new_element", Set.of("mcu:particle_accelerator", "mcu:arc_generator", "mcu:arc_reactor", "mcu:vibranium_ingot", "minecraft:diamond"),
			"mcu:base_dome_generator", Set.of("mcu:shuri_bench", "mcu:arc_reactor", "mcu:vibranium_ingot", STARK));

	/** @param takes one entry for each slot it fills */
	private record Made(String result, List<String> takes) {

		List<String> circuits() {
			return takes.stream().filter(CIRCUITS::contains).toList();
		}
	}

	private static final Map<String, Made> RECIPES = new TreeMap<>();

	@BeforeAll
	static void read() throws Exception {
		for (Path folder : List.of(GENERATED, WRITTEN)) try (var files = Files.list(folder)) {
			for (Path file : files.toList()) {
				String name = file.getFileName().toString().replace(".json", "");
				Made made = read(name, JsonParser.parseString(Files.readString(file)).getAsJsonObject());
				assertTrue(RECIPES.put(name, made) == null, name + " is there twice");
			}
		}
	}

	private static Made read(String name, JsonObject recipe) {
		List<String> takes = new ArrayList<>();
		String type = recipe.get("type").getAsString();
		switch (type) {
			case "minecraft:crafting_shaped" -> {
				JsonObject key = recipe.getAsJsonObject("key");
				Set<String> used = new HashSet<>();
				for (JsonElement row : recipe.getAsJsonArray("pattern")) for (String cell : row.getAsString().split("")) {
					if (cell.equals(" ")) continue;
					assertTrue(key.has(cell), name + ": nothing says what " + cell + " is");
					used.add(cell);
					takes.add(one(name, key.get(cell)));
				}
				assertEquals(key.keySet(), used, name + ": the game refuses what is named and not used");
			}
			case "minecraft:crafting_shapeless" -> recipe.getAsJsonArray("ingredients").forEach(e -> takes.add(one(name, e)));
			case "minecraft:smithing_transform" -> List.of("template", "base", "addition").forEach(slot -> takes.add(one(name, recipe.get(slot))));
			case "minecraft:smelting", "minecraft:blasting" -> takes.add(one(name, recipe.get("ingredient")));
			default -> fail(name + ": a kind of recipe this test does not know, " + type);
		}
		return new Made(recipe.getAsJsonObject("result").get("id").getAsString(), takes);
	}

	private static String one(String name, JsonElement ingredient) {
		assertTrue(ingredient.isJsonPrimitive() && !ingredient.getAsString().startsWith("#"), name + ": only single items are known here, not " + ingredient);
		return ingredient.getAsString();
	}

	private static List<String> pieces(String... suits) {
		return Stream.of(suits).flatMap(suit -> SUIT.stream().map(piece -> suit + "_" + piece)).toList();
	}

	@SafeVarargs
	private static Set<String> all(List<String>... groups) {
		return Stream.of(groups).flatMap(List::stream).collect(Collectors.toCollection(TreeSet::new));
	}

	/** By level: machines, suits, equipment. */
	private static Map<String, Set<String>> table() {
		return Map.of(
				SIMPLE, all(List.of("arc_generator", "arc_motor", "suit_platform", "suit_station", "oxygen_compressor", "stark_workbench", "jarvis_speaker", "jarvis_relay", "jarvis_sensor", "jarvis_workshop"),
						List.of("prototype_rig_chestplate", "prototype_rig_boots", "mark5_case", "space_mask_helmet"), pieces("mark2", "mark3", "mark4", "mark5", "space_suit"),
						List.of("repulsor_emitter", "smart_glasses_helmet", "fury_pager", "web_shooters", "widow_bite", "icer", "hawkeye_bow", "arc_reactor_mark2", "mechanical_arm")),
				ADVANCED, all(List.of("particle_accelerator", "regeneration_cradle", "shuri_bench", "jarvis_server", "suit_ring", "pod_station", "production_line"),
						pieces("mark6", "mark7", "mark8", "mark9", "mark10", "mark39", "mark42", "mark43", "mark44", "spider_man", "ant_man", "wasp", "black_panther"),
						List.of("mark7_bracelets", "veronica_beacon", "reactor_store", "reactor_coil", "reactor_trickle", "arc_reactor_new_element", "arm_harness", "falcon_wings")),
				STARK, all(List.of("portal_device", "light_engine", "universe_breacher"), pieces("war_machine", "mark45", "mark46", "mark47", "mark50", "mark85", "iron_spider"),
						List.of("nano_housing", "mark85_housing", "neural_link", "ultron_body", "arc_reactor_nanotech")));
	}

	/** Magic, forged, simple, or made in a cave with scraps. */
	private static Set<String> without() {
		return all(pieces("mark1", "asgardian", "captain_america", "scarlet_witch"), List.of("arc_reactor", "stark_cable", "oxygen_tank", "vibranium_shield", "wakandan_spear"),
				List.of("super_soldier_serum", "gamma_serum", "heart_shaped_elixir", "spider_jar", "pym_particles"),
				List.of("mystic_robes_chestplate", "mystic_robes_leggings", "mystic_robes_boots", "sling_ring", "sanctum_seal", "mystic_lectern", "wakandan_stall"));
	}

	@Test
	void eachThingHasItsCircuit() {
		table().forEach((level, names) -> names.forEach(name -> {
			assertTrue(RECIPES.containsKey(name), name + " has no recipe");
			assertEquals(List.of(level), RECIPES.get(name).circuits(), name);
		}));
	}

	@Test
	void nothingElseHasOne() {
		Set<String> known = table().values().stream().flatMap(Set::stream).collect(Collectors.toCollection(TreeSet::new));
		known.addAll(List.of("circuit", "advanced_circuit", "stark_circuit"));
		assertEquals(Set.of(), RECIPES.entrySet().stream().filter(e -> !known.contains(e.getKey()) && !e.getValue().circuits().isEmpty()).map(Map.Entry::getKey).collect(Collectors.toSet()));
	}

	/** Not even in what they are made of. */
	@Test
	void magicAndScrapsHaveNone() {
		for (String name : without()) {
			assertTrue(RECIPES.containsKey(name), name + " has no recipe");
			Set<String> inside = new TreeSet<>(RECIPES.get(name).takes());
			for (boolean more = true; more; ) more = inside.addAll(RECIPES.values().stream().filter(made -> inside.contains(made.result())).flatMap(made -> made.takes().stream()).toList());
			assertTrue(inside.stream().noneMatch(CIRCUITS::contains), name + " is made of " + inside);
		}
	}

	@Test
	void eachCircuitIsMadeOfTheOneBefore() {
		assertEquals(List.of(), RECIPES.get("circuit").circuits());
		assertEquals(List.of(SIMPLE, SIMPLE), RECIPES.get("advanced_circuit").circuits());
		assertEquals(List.of(ADVANCED, ADVANCED), RECIPES.get("stark_circuit").circuits());
	}

	/** From the ground up, one thing after another: whatever would need itself is never reached. */
	@Test
	void everythingCanBeMade() {
		Set<String> have = new HashSet<>(FOUND);
		have.addAll(ORES);
		have.addAll(WON);
		Set<String> left = new TreeSet<>(RECIPES.keySet());
		Map<String, Set<String>> machines = new HashMap<>(MACHINES);
		for (boolean more = true; more; ) {
			more = left.removeIf(name -> RECIPES.get(name).takes().stream().allMatch(item -> given(item) || have.contains(item)) && (have.add(RECIPES.get(name).result()) || true));
			more |= machines.entrySet().removeIf(e -> e.getValue().stream().allMatch(item -> given(item) || have.contains(item)) && (have.add(e.getKey()) || true));
		}
		assertEquals(Set.of(), left);
		assertEquals(Map.of(), machines);
	}

	/** By the game itself, or by Create, without which the one recipe that asks for its parts is not read. */
	private static boolean given(String item) {
		return item.startsWith("minecraft:") || item.startsWith("create:");
	}

	/** The exceptions above are true. */
	@Test
	void whatIsFoundIsSomewhere() throws Exception {
		StringBuilder given = new StringBuilder();
		for (String folder : List.of("src/main/generated/data/mcu/loot_table", "src/main/resources/data/mcu/loot_table", "src/main/resources/data/mcu/mcu/act")) {
			try (var files = Files.walk(Path.of(folder))) {
				for (Path file : files.filter(f -> f.toString().endsWith(".json")).toList()) given.append(folder.endsWith("act") ? rewards(file) : Files.readString(file));
			}
		}
		for (String item : FOUND) assertTrue(given.indexOf('"' + item + '"') >= 0, item + " is found nowhere");
	}

	private static String rewards(Path act) throws Exception {
		JsonArray missions = JsonParser.parseString(Files.readString(act)).getAsJsonObject().getAsJsonArray("missions");
		StringBuilder all = new StringBuilder();
		for (JsonElement mission : missions) if (mission.getAsJsonObject().has("rewards")) all.append(mission.getAsJsonObject().get("rewards"));
		return all.toString();
	}

	/** Two recipes for the same grid: the game would only ever give one of the results. */
	@Test
	void noTwoRecipesAreTheSame() throws Exception {
		Map<String, String> seen = new HashMap<>();
		try (var files = Files.list(GENERATED)) {
			for (Path file : files.toList()) {
				JsonObject recipe = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
				if (!recipe.has("pattern")) continue;
				StringBuilder straight = new StringBuilder(), mirrored = new StringBuilder();
				for (JsonElement row : recipe.getAsJsonArray("pattern")) {
					List<String> cells = Stream.of(row.getAsString().split("")).map(c -> c.equals(" ") ? "-" : recipe.getAsJsonObject("key").get(c).getAsString()).toList();
					straight.append(cells).append('/');
					mirrored.append(cells.reversed()).append('/');
				}
				String other = seen.put(straight.toString(), file.getFileName().toString());
				assertTrue(other == null, file.getFileName() + " and " + other);
				if (!straight.toString().contentEquals(mirrored)) assertTrue(seen.put(mirrored.toString(), file.getFileName().toString()) == null, file.getFileName() + ", mirrored");
			}
		}
	}
}
