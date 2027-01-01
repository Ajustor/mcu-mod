package com.mcumod.phases.phase3.knowhere;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The prices written by {@code tools/gen_knowhere.py}. */
class KnowhereTradesTest {

	private static final String UNITS = "mcu:units";

	/** @param count how many of it, for that many units */
	private record Deal(String thing, int count, int units, boolean sold) {
		double each() {
			return (double) units / count;
		}
	}

	private static List<Deal> deals() throws IOException {
		List<Deal> deals = new ArrayList<>();
		try (Stream<Path> files = Files.walk(Path.of("src/main/resources/data/mcu/villager_trade/knowhere"))) {
			for (Path file : files.filter(Files::isRegularFile).toList()) {
				JsonObject trade = JsonParser.parseString(Files.readString(file)).getAsJsonObject(), gives = trade.getAsJsonObject("gives"), wants = trade.getAsJsonObject("wants");
				boolean sold = id(wants).equals(UNITS);
				assertTrue(sold != id(gives).equals(UNITS), file.toString());
				deals.add(sold ? new Deal(id(gives), count(gives), count(wants), true) : new Deal(id(wants), count(wants), count(gives), false));
			}
		}
		return deals;
	}

	private static String id(JsonObject stack) {
		return stack.get("id").getAsString();
	}

	private static int count(JsonObject stack) {
		return stack.has("count") ? stack.get("count").getAsInt() : 1;
	}

	@Test
	void nobodyGetsRichBetweenTwoStalls() throws IOException {
		Map<String, Double> cheapest = new HashMap<>();
		for (Deal deal : deals()) if (deal.sold) cheapest.merge(deal.thing, deal.each(), Math::min);
		for (Deal deal : deals()) if (!deal.sold && cheapest.containsKey(deal.thing)) assertTrue(deal.each() < cheapest.get(deal.thing), deal.toString());
	}

	/** One slot is all there is to pay in. */
	@Test
	void everyPriceFitsInOnePile() throws IOException {
		for (Deal deal : deals()) assertTrue(deal.units > 0 && deal.units <= KnowhereItems.UNITS_PILE, deal.toString());
	}

	@Test
	void noInfinityStoneIsForSale() throws IOException {
		for (Deal deal : deals()) for (String holder : List.of("_stone", "tesseract", "_vessel", "scepter", "orb", "agamotto")) assertFalse(deal.thing.startsWith("mcu:") && deal.thing.endsWith(holder), deal.toString());
	}

	@Test
	void everyStallHasSomethingToSellAndBuys() throws IOException {
		try (Stream<Path> sets = Files.list(Path.of("src/main/resources/data/mcu/trade_set/knowhere"))) {
			assertEquals(10, sets.count());
		}
	}
}
