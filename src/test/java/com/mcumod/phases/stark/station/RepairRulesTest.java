package com.mcumod.phases.stark.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.station.RepairRules.Share;
import com.mcumod.phases.stark.station.RepairRules.State;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** What repairing a suit costs, and what the battery leaves for it. */
class RepairRulesTest {

	/** Most points a piece of a Mark 43 can wear, by piece: a multiple of what the game gives each. */
	private static final int[] MARK_43 = {13 * 50, 15 * 50, 16 * 50, 11 * 50};
	private static final long PALLADIUM = 40;

	@Test
	void aThirdOfTheMetalAndAtLeastOne() {
		assertEquals(1, RepairRules.ingots(0));
		assertEquals(1, RepairRules.ingots(3));
		assertEquals(1, RepairRules.ingots(4));
		assertEquals(2, RepairRules.ingots(5));
		assertEquals(2, RepairRules.ingots(6));
		assertEquals(3, RepairRules.ingots(8));
	}

	@Test
	void neverMoreMetalThanThatWhateverItsDurability() {
		for (int ingots = 1; ingots <= 3; ingots++) for (int most = 60; most <= 1200; most++) {
			long all = (long) RepairRules.metal(ingots, most) * most;
			assertTrue(all <= (long) ingots * RepairRules.INGOT && all > (ingots - 0.02) * RepairRules.INGOT, ingots + " for " + most + ": " + all);
		}
	}

	/** Each suit that a station takes, as the recipes are now. */
	@Test
	void theBillOfEverySuit() throws Exception {
		Map<String, Integer> bills = Map.of("mark7", 2, "mark8", 2, "mark9", 2, "mark10", 2, "mark39", 1, "mark43", 1, "mark45", 1, "mark46", 1, "mark47", 1);
		for (Map.Entry<String, Integer> bill : bills.entrySet()) {
			for (String piece : new String[]{"helmet", "chestplate", "leggings", "boots"}) assertEquals(bill.getValue(), RepairRules.ingots(ingots(bill.getKey() + "_" + piece)), bill.getKey() + " " + piece);
		}
		assertEquals(2, RepairRules.ingots(ingots("mark42_chestplate")));
		assertEquals(1, RepairRules.ingots(ingots("mark42_boots")));
	}

	private static int ingots(String recipe) throws Exception {
		JsonObject json = JsonParser.parseString(Files.readString(Path.of("src/main/generated/data/mcu/recipe/" + recipe + ".json"))).getAsJsonObject();
		int ingots = 0;
		for (JsonElement row : json.getAsJsonArray("pattern")) for (String cell : row.getAsString().split("")) {
			if (!cell.equals(" ") && json.getAsJsonObject("key").get(cell).getAsString().endsWith("_ingot")) ingots++;
		}
		return ingots;
	}

	/** Ticks to repair a whole suit that was about to break, out of what a generator brings each tick. */
	private static int ticks(long each, long room) {
		long stored = 0, banked = 0;
		int ticks = 0;
		for (int most : MARK_43) for (int wear = most; wear > 0; ticks++) {
			stored += each;
			Share share = RepairRules.share(stored, room, false, wear * RepairRules.current(most) - banked);
			assertTrue(share.battery() >= 0 && share.repair() >= 0 && share.battery() + share.repair() <= stored);
			stored -= share.battery() + share.repair();
			room -= share.battery();
			banked += share.repair();
			while (wear > 0 && banked >= RepairRules.current(most)) {
				banked -= RepairRules.current(most);
				wear--;
			}
		}
		return ticks;
	}

	@Test
	void aMinuteOrTwoOnPalladium() {
		int alone = ticks(PALLADIUM, 0), shared = ticks(PALLADIUM, StarkPower.SUIT_CAPACITY / 2);
		assertTrue(alone >= 20 * 59 && alone <= 20 * 65, "alone: " + alone);
		assertTrue(shared > alone && shared <= 20 * 125, "with the battery: " + shared);
		int better = ticks(1920, StarkPower.SUIT_CAPACITY / 2);
		assertTrue(better >= 20 * 58 && better <= alone, "a better one: " + better);
	}

	@Test
	void theBatteryFirstWhenItIsLow() {
		assertEquals(new Share(40, 0), RepairRules.share(40, 180_000, true, 5000));
		assertEquals(new Share(StarkPower.STATION_RATE, 0), RepairRules.share(20_000, 180_000, true, 5000));
	}

	@Test
	void halfEachOtherwise() {
		assertEquals(new Share(20, 20), RepairRules.share(40, 100_000, false, 5000));
		assertEquals(new Share(0, 40), RepairRules.share(40, 0, false, 5000));
		assertEquals(new Share(5, 35), RepairRules.share(40, 5, false, 5000));
		assertEquals(new Share(StarkPower.STATION_RATE, RepairRules.RATE), RepairRules.share(20_000, 100_000, false, 5000));
		assertEquals(new Share(33, 7), RepairRules.share(40, 100_000, false, 7));
		assertEquals(new Share(0, 0), RepairRules.share(0, 100_000, false, 5000));
	}

	/** A station without a chest charges as it always did. */
	@Test
	void nothingIsTakenForARepairThatCannotGoOn() {
		for (long stored : new long[]{0, 1, 40, 399, 400, 20_000}) assertEquals(new Share(Math.min(stored, StarkPower.STATION_RATE), 0), RepairRules.share(stored, 100_000, false, 0));
	}

	@Test
	void saysWhatIsMissing() {
		assertEquals(State.NOTHING, RepairRules.state(false, true, true, false));
		assertEquals(State.NO_METAL, RepairRules.state(true, false, false, true));
		assertEquals(State.NO_CURRENT, RepairRules.state(true, true, false, true));
		assertEquals(State.CHARGES, RepairRules.state(true, true, true, true));
		assertEquals(State.REPAIRING, RepairRules.state(true, true, true, false));
	}

	@Test
	void theLightStaysOnItsPiece() {
		for (SuitPiece piece : SuitPiece.values()) {
			RepairLight light = RepairLight.of(piece);
			for (int time = 0; time <= RepairLight.PERIOD; time++) assertTrue(light.height(time) >= light.low() - 1e-9 && light.height(time) <= light.high() + 1e-9);
			assertEquals(light.height(0), light.height(RepairLight.PERIOD), 1e-9);
			assertEquals(light.deep(), light.front(0), 1e-9);
		}
	}
}
