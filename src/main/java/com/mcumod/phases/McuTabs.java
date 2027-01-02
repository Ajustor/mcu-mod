package com.mcumod.phases;

import com.mcumod.McuMod;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.InfinityGauntletItem;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The two creative tabs of the mod, and the order of what is in them. A new item goes here, by its id, next to what it is used with:
 * a test fails as long as it is in neither tab nor in {@link #LEFT_OUT}. Only ids, so that the tests read them without the game.
 */
public final class McuTabs {

	public static final ResourceKey<CreativeModeTab> HEROES_TAB = key("heroes"), WORLD_TAB = key("world");

	/** Hero by hero, and the stones last. */
	public static final List<String> HEROES = order(
			// Iron Man: his suits in order of the Marks, what they come out of, the reactors, and what goes into them
			List.of("prototype_rig_chestplate", "prototype_rig_boots"),
			suits("mark1", "mark2", "mark3", "mark4", "mark5", "mark6", "mark7", "mark8", "mark9", "mark10", "mark39", "mark42", "mark43", "mark44", "mark45", "mark46", "mark47", "mark50", "mark85"),
			List.of("mark5_case", "mark7_bracelets", "veronica_beacon", "nano_housing", "mark85_housing"),
			List.of("arc_reactor", "arc_reactor_mark2", "arc_reactor_new_element", "arc_reactor_nanotech", "reactor_store", "reactor_coil", "reactor_trickle"),
			List.of("repulsor_emitter", "energy_condenser", "smart_glasses_helmet"),
			// The suit of Rhodes
			suits("war_machine"),
			// Captain America, and the serums
			suits("captain_america"), List.of("vibranium_shield", "super_soldier_serum", "flawed_serum", "red_skull_pistol", "winter_serum"),
			// Thor
			suits("asgardian"), List.of("mjolnir", "stormbreaker"),
			// Hulk
			List.of("gamma_serum"),
			// The mystic arts
			List.of("mystic_robes_chestplate", "mystic_robes_leggings", "mystic_robes_boots", "cloak_of_levitation_chestplate"),
			List.of("mystic_tome", "sling_ring", "eye_of_agamotto", "eye_of_agamotto_empty", "cagliostro_book"),
			// The agents of S.H.I.E.L.D.
			List.of("shield_suit_chestplate", "shield_suit_leggings", "shield_suit_boots", "shield_badge", "shield_pistol", "icer", "widow_bite", "grapple_gun"),
			List.of("hawkeye_bow", "hawkeye_quiver", "explosive_arrow", "shock_arrow", "net_arrow", "grapple_arrow", "parasite_arrow", "parasite_core"),
			// Black Panther
			suits("black_panther"), List.of("heart_shaped_elixir", "wakandan_spear"),
			// Spider-Man
			suits("spider_man", "iron_spider"), List.of("web_shooters", "spider_jar"),
			// Ant-Man and the Wasp
			suits("ant_man", "wasp"), List.of("pym_particles"),
			// Doctor Octopus
			List.of("octopus_arms", "arm_harness", "mechanical_arm"),
			// The Falcon
			List.of("falcon_wings", "falcon_plans"),
			// Loki
			List.of("loki_helmet", "loki_dagger", "loki_grimoire", "loki_scepter", "loki_scepter_empty"),
			// Wanda
			suits("scarlet_witch"),
			// Captain Marvel
			List.of("light_engine", "cosmic_chestplate", "cosmic_leggings", "cosmic_boots"),
			// The others: Vision and Ultron, Hela, Thanos and his own, the Guardians in space
			List.of("vibranium_body", "neural_link", "ultron_body", "ultron_core", "hela_helmet", "necrosword"),
			suits("thanos"), List.of("thanos_blade", "proxima_spear"),
			suits("space_suit"), List.of("space_mask_helmet", "oxygen_tank"), List.of("ship_plating", "ship_engine", "ship_hold", "units", "quad_blaster", "cassette_player", "dancing_sapling", "orloni_skewer", "nebula_brew"),
			// What the rivals of the heroes leave
			List.of("trophy_crossbones_helmet", "trophy_whiplash_helmet", "trophy_mordo_helmet", "trophy_abomination_helmet", "trophy_killmonger_helmet"),
			// The Infinity Stones, each before what holds it, and the Gauntlet
			List.of("containment_orb", "space_stone", "space_vessel", "mind_stone", "reality_stone", "aether_vessel", "power_stone", "power_orb", "time_stone", "soul_stone", "soul_vessel", "infinity_gauntlet"));

	/** What is built, dug up and brought back. */
	public static final List<String> WORLD = order(
			// Current, what runs on it, and what a base is run with
			List.of("arc_generator", "stark_cable", "arc_motor", "stark_workbench", "particle_accelerator", "production_line", "suit_platform", "suit_ring", "suit_station", "pod_station"),
			List.of("jarvis_server", "jarvis_speaker", "jarvis_relay", "jarvis_sensor", "jarvis_workshop", "regeneration_cradle", "oxygen_compressor", "portal_device", "universe_breacher"),
			List.of("mystic_lectern", "wakandan_stall", "shuri_bench", "dome_generator", "base_dome_generator", "dome_amplifier"),
			// Building blocks: Wakanda, Asgard, Nidavellir, Knowhere, Vormir, asteroids
			List.of("wakandan_clay", "wakandan_stairs", "wakandan_dark_clay", "wakandan_carving", "wakandan_metal", "wakandan_vein", "wakandan_paving", "wakandan_lit_paving",
					"wakandan_thatch", "wakandan_window", "wakandan_lamp", "wakandan_screen"),
			List.of("asgard_gold", "asgard_trim", "asgard_pillar", "rainbow_bridge", "golden_leaves"),
			List.of("dwarven_steel", "dwarven_plate", "dwarven_rib", "dwarven_brick"),
			List.of("celestial_bone", "worn_celestial_bone", "celestial_marrow", "dock_plate", "salvaged_plate", "rusty_salvaged_plate"),
			List.of("vormir_rock", "vormir_sand", "vormir_carved", "asteroid_rock", "asteroid_crust"),
			// Ores, then materials
			List.of("palladium_ore", "deepslate_palladium_ore", "asteroid_palladium_ore", "titanium_ore", "deepslate_titanium_ore", "vibranium_ore", "asteroid_vibranium_ore", "uru_ore"),
			List.of("raw_palladium", "palladium_ingot", "raw_titanium", "titanium_ingot", "gold_titanium_ingot", "raw_vibranium", "vibranium_ingot", "raw_uru", "uru_ingot"),
			List.of("circuit", "advanced_circuit", "stark_circuit", "new_element", "groot_branch", "heart_shaped_herb"),
			// The story and the contracts: what they give, and what their enemies leave
			List.of("tesseract", "fury_pager", "hydra_insignia", "tesseract_cell", "hydra_pistol", "hydra_rifle", "hydra_cannon"),
			List.of("chitauri_metal", "chitauri_rifle", "chitauri_lance", "leviathan_trophy", "sanctum_seal", "stolen_pages"));

	/** In neither tab, and why. */
	public static final Map<String, String> LEFT_OUT = Map.of(
			"armor_gantry", "the old suit-up station: it only gives back the suit left in it by an old world",
			"pym_disc_blue", "only what is seen flying when a disc is thrown",
			"pym_disc_red", "only what is seen flying when a disc is thrown");

	private McuTabs() {
	}

	/** Once every item is there. */
	public static void register() {
		tab(HEROES_TAB, "mark3_helmet", HEROES);
		tab(WORLD_TAB, "tesseract", WORLD);
	}

	private static void tab(ResourceKey<CreativeModeTab> key, String icon, List<String> ids) {
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, key, FabricCreativeModeTab.builder()
				.title(Component.translatable("itemGroup.mcu." + key.identifier().getPath()))
				.icon(() -> new ItemStack(BuiltInRegistries.ITEM.getValue(McuMod.id(icon))))
				.displayItems((parameters, out) -> {
					for (String id : ids) {
						Item item = BuiltInRegistries.ITEM.getOptional(McuMod.id(id)).orElse(null);
						if (item == null) continue; // the Arc Motor, without Create
						out.accept(item);
						if (item == Phase2Items.INFINITY_GAUNTLET) out.accept(InfinityGauntletItem.complete());
					}
				}).build());
	}

	private static ResourceKey<CreativeModeTab> key(String name) {
		return ResourceKey.create(Registries.CREATIVE_MODE_TAB, McuMod.id(name));
	}

	@SafeVarargs
	private static List<String> order(List<String>... groups) {
		return Stream.of(groups).flatMap(List::stream).toList();
	}

	/** The four pieces of each, from the head down as in the tabs of the game. */
	private static List<String> suits(String... ids) {
		return Stream.of(ids).flatMap(id -> Stream.of("_helmet", "_chestplate", "_leggings", "_boots").map(piece -> id + piece)).toList();
	}
}
