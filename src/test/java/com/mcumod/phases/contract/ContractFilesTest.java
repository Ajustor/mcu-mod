package com.mcumod.phases.contract;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.story.Mission;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** The contracts that come with the mod. */
class ContractFilesTest {

	private static Map<String, Contract> all() throws IOException {
		Map<String, Contract> all = new TreeMap<>();
		try (var files = Files.list(Path.of("src/main/resources/data/mcu/mcu/contract"))) {
			for (Path file : files.toList()) {
				all.put(file.getFileName().toString().replace(".json", ""), Contract.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(file))).getOrThrow());
			}
		}
		return all;
	}

	@Test
	void eachIsWorthItsRankAndGivenByItsSide() throws IOException {
		all().forEach((name, one) -> {
			assertEquals(ContractRules.experience(one.rank()), one.experience(), name);
			assertEquals(one.side(), ContractRules.side(one.giver()), name);
			assertFalse(one.rewards().isEmpty(), name);
		});
	}

	/** Two at least, or a day would be like the one before. */
	@Test
	void eachSideHasSomeOfEachRank() throws IOException {
		Map<String, Contract> all = all();
		for (Side side : new Side[]{Side.SHIELD, Side.HYDRA}) for (int rank = 0; rank < ContractRules.RANKS; rank++) {
			int wanted = rank;
			assertTrue(all.values().stream().filter(one -> one.side() == side && one.rank() == wanted).count() >= 2, side + " " + rank);
		}
	}

	@Test
	void eachSideHasTwoOfEachKindAndAPositionToHoldIsNeverSimple() throws IOException {
		Map<String, Contract> all = all();
		for (Side side : new Side[]{Side.SHIELD, Side.HYDRA}) for (Contract.Kind kind : Contract.Kind.values()) {
			assertTrue(all.values().stream().filter(one -> one.side() == side && one.kind() == kind).count() >= 2, side + " " + kind);
			assertTrue(all.values().stream().filter(one -> one.side() == side && one.kind() == kind).map(Contract::rank).distinct().count() >= 2, side + " " + kind);
		}
		all.forEach((name, one) -> assertTrue(one.kind() != Contract.Kind.DEFENCE || one.rank() > 0, name));
	}

	/** On the side of HYDRA each of them has work of his own, and the priority ones come from the top. */
	@Test
	void whoGivesWhat() throws IOException {
		all().forEach((name, one) -> assertEquals(one.side() == Side.SHIELD ? "nick_fury" : one.rank() == 2 ? "red_skull" : switch (one.kind()) {
			case RETRIEVE, SABOTAGE -> "strucker";
			case EXTRACTION, TARGET -> "zemo";
			case DEFENCE -> "red_skull";
		}, one.giver(), name));
	}

	/** The place each kind needs, enemies of the other side, and somebody in each of its waves. */
	@Test
	void eachCanBePlayed() throws IOException {
		all().forEach((name, one) -> {
			boolean shield = one.side() == Side.SHIELD;
			assertEquals(switch (one.kind()) {
				case TARGET, RETRIEVE, DEFENCE -> Contract.WILD;
				case SABOTAGE -> shield ? "mcu:hydra_outpost" : "mcu:shield_outpost";
				case EXTRACTION -> shield ? "mcu:hydra_laboratory" : "mcu:shield_outpost";
			}, one.where(), name);
			for (Contract.Party party : one.met()) assertTrue(shield ? party.who().startsWith("mcu:hydra_") : List.of("mcu:shield_agent", "mcu:shield_senior_agent").contains(party.who()), name + " " + party.who());
			int[] waves = switch (one.kind()) {
				case TARGET -> new int[]{0};
				case RETRIEVE, EXTRACTION -> new int[]{0, 1, 2};
				case SABOTAGE -> new int[]{0, 1};
				case DEFENCE -> new int[]{1, 2, 3};
			};
			assertEquals(java.util.Arrays.stream(waves).boxed().collect(java.util.stream.Collectors.toSet()), one.met().stream().map(Contract.Party::wave).collect(java.util.stream.Collectors.toSet()), name);
			for (Contract.Party party : one.met()) assertTrue(party.count() > 0, name);
		});
	}

	/** Whoever leads the last wave against HYDRA shows it, and is the only one who does. */
	@Test
	void aSeniorAgentLeadsTheLastWave() throws IOException {
		all().forEach((name, one) -> assertEquals(one.kind() == Contract.Kind.DEFENCE && one.side() == Side.HYDRA ? 1 : 0,
				one.met().stream().filter(party -> party.who().equals("mcu:shield_senior_agent") && party.wave() == 3 && party.health() > 1).count(), name));
	}

	@Test
	void whatEachStageAsksForIsWrittenInBothLanguages() throws IOException {
		Map<Contract.Kind, String[]> stages = Map.of(Contract.Kind.TARGET, new String[]{"go", "there"}, Contract.Kind.RETRIEVE, new String[]{"go", "there", "bring", "again", "taken", "rival.go", "rival.there", "rival.bring", "rival.again", "rival.taken"},
				Contract.Kind.SABOTAGE, new String[]{"go", "there", "hold"}, Contract.Kind.EXTRACTION, new String[]{"go", "there", "bring", "back"}, Contract.Kind.DEFENCE, new String[]{"go", "there", "wave", "rest", "rival.go", "rival.there"});
		for (String language : new String[]{"en_us", "fr_fr"}) {
			JsonObject texts = JsonParser.parseString(Files.readString(Path.of("src/main/generated/assets/mcu/lang/" + language + ".json"))).getAsJsonObject();
			stages.forEach((kind, all) -> {
				for (String stage : all) assertTrue(texts.has("contract.mcu.task." + kind.id() + "." + stage), language + " " + kind + " " + stage);
			});
			for (String name : new String[]{"entity.mcu.contract_crate", "entity.mcu.field_beacon", "entity.mcu.captive_agent", "entity.mcu.captive_officer", "alert.mcu.squad.shield", "alert.mcu.squad.hydra.text"}) assertTrue(texts.has(name), name);
		}
	}

	@Test
	void rewardsExistAndAreNeverAStone() throws IOException {
		for (var entry : all().entrySet()) for (Mission.Reward reward : entry.getValue().rewards()) {
			String item = reward.item();
			assertFalse(item.contains("stone") || item.contains("tesseract") && !item.equals("mcu:tesseract_cell") || item.contains("scepter") || item.contains("gauntlet") || item.contains("orb")
					|| item.contains("aether") || item.contains("agamotto"), entry.getKey() + " " + item);
			if (!item.startsWith("mcu:")) continue;
			String file = "assets/mcu/items/" + item.substring(4) + ".json";
			assertTrue(Files.exists(Path.of("src/main/generated", file)) || Files.exists(Path.of("src/main/resources", file)), entry.getKey() + " " + item);
		}
	}

	@Test
	void eachHasATitleAndABriefInBothLanguages() throws IOException {
		for (String language : new String[]{"en_us", "fr_fr"}) {
			JsonObject texts = JsonParser.parseString(Files.readString(Path.of("src/main/generated/assets/mcu/lang/" + language + ".json"))).getAsJsonObject();
			for (Contract one : all().values()) {
				boolean disputed = one.kind() == Contract.Kind.RETRIEVE || one.kind() == Contract.Kind.DEFENCE;
				assertEquals(disputed, texts.has(Contract.rivalKey(one)) && texts.has("hud.mcu.contract_called." + one.kind().id()), language + " " + Contract.rivalKey(one));
			}
			for (String name : all().keySet()) {
				assertTrue(texts.has(Contract.key("mcu:" + name)) && texts.has(Contract.key("mcu:" + name) + ".brief"), language + " " + name);
			}
		}
	}

	@Test
	void aContractForNobodyOrOfNoKindIsRefused() {
		assertTrue(Contract.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"side\":\"free\",\"giver\":\"nick_fury\",\"kind\":\"target\"}")).isError());
		assertTrue(Contract.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"side\":\"shield\",\"giver\":\"nick_fury\",\"kind\":\"picnic\"}")).isError());
	}
}
