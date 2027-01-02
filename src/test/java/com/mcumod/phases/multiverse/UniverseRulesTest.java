package com.mcumod.phases.multiverse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.List;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class UniverseRulesTest {

	private static final List<Identifier> WORLDS = List.of(Identifier.parse("minecraft:overworld"), Identifier.parse("minecraft:the_nether"), Identifier.parse("mcu:space"), Identifier.parse("other:deep/down"));

	@Test
	void ourWorldsKeepTheirNames() {
		for (Identifier world : WORLDS) {
			assertEquals(0, UniverseRules.of(world));
			assertEquals(world, UniverseRules.base(world));
			assertEquals(world, UniverseRules.in(world, 0));
		}
	}

	@Test
	void eachUniverseHasAllOfThemUnderNamesOfItsOwn() {
		for (Identifier world : WORLDS) for (int n = 1; n < UniverseRules.COUNT; n++) {
			Identifier there = UniverseRules.in(world, n);
			assertEquals(n, UniverseRules.of(there));
			assertEquals(world, UniverseRules.base(there));
		}
	}

	@Test
	void fromOneToAnotherIsTheSameWorld() {
		for (Identifier world : WORLDS) for (int from = 0; from < UniverseRules.COUNT; from++) for (int to = 0; to < UniverseRules.COUNT; to++) {
			assertEquals(UniverseRules.in(world, to), UniverseRules.in(UniverseRules.in(world, from), to));
		}
	}

	@Test
	void whatOnlyLooksLikeOneIsOurs() {
		for (String name : List.of("mcu:universe", "mcu:universe_1", "mcu:universe_9/minecraft/overworld", "other:universe_1/minecraft/overworld", "mcu:universe_1/alone")) {
			assertEquals(0, UniverseRules.of(Identifier.parse(name)), name);
			assertEquals(Identifier.parse(name), UniverseRules.base(Identifier.parse(name)));
		}
	}

	@Test
	void threeInAllAndEachItsSeed() {
		assertEquals(3, UniverseRules.COUNT);
		for (long seed : new long[] {0, 1, -7, Long.MAX_VALUE}) {
			assertEquals(seed, UniverseRules.seed(seed, 0));
			assertNotEquals(seed, UniverseRules.seed(seed, 1));
			assertNotEquals(seed, UniverseRules.seed(seed, 2));
			assertNotEquals(UniverseRules.seed(seed, 1), UniverseRules.seed(seed, 2));
			assertEquals(UniverseRules.seed(seed, 1), UniverseRules.seed(seed, 1));
		}
	}
}
